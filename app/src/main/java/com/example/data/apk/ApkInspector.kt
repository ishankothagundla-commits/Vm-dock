package com.example.data.apk

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.db.ApkRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

data class InstalledLauncherApp(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val targetSdk: Int,
    val iconPath: String?
)

object ApkInspector {
    private const val TAG = "DroidDock.ApkParser"
    private const val MAX_SAMPLE_ENTRIES = 120
    private const val MAX_ARCHIVE_BYTES = 250L * 1024L * 1024L // 250 MB safety cap

    suspend fun inspectFromUri(context: Context, uri: Uri): Result<ApkRecordEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = resolveFileName(context, uri)
                Log.i(TAG, "Importing APK stream: $displayName ($uri)")

                val cacheDir = File(context.cacheDir, "imported_apks").apply { mkdirs() }
                val tempApk = File(cacheDir, "inspect_${System.currentTimeMillis()}.apk")

                try {
                    val copiedBytes = copyUriToFile(context, uri, tempApk)
                    if (copiedBytes <= 0L) {
                        throw IllegalArgumentException("Selected file is empty or unreadable.")
                    }
                    Log.d(TAG, "Copied $copiedBytes bytes into isolated inspection cache.")

                    val record = inspectLocalFile(
                        context = context,
                        file = tempApk,
                        originalFileName = displayName,
                        sourceType = "ARCHIVE"
                    )
                    Log.i(
                        TAG,
                        "Parsed ${record.packageName} v${record.versionName} " +
                            "(${record.dexCount} dex, ${record.entryCount} entries, " +
                            "${record.permissions.size} permissions)"
                    )
                    record
                } finally {
                    // Always remove temp archive after metadata inspection (no dynamic execution).
                    if (tempApk.exists()) {
                        tempApk.delete()
                    }
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to inspect APK from $uri: ${err.message}")
            }
        }

    suspend fun inspectInstalledPackage(
        context: Context,
        packageName: String
    ): Result<ApkRecordEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val pm = context.packageManager
            val info = getPackageInfoCompat(pm, packageName)
            val appInfo = info.applicationInfo
                ?: throw IllegalStateException("Application metadata unavailable for $packageName")
            val sourceApk = File(appInfo.sourceDir)
            val displayName = "${packageName}.apk"
            Log.i(TAG, "Inspecting installed package: $packageName (${sourceApk.length()} bytes)")
            inspectLocalFile(
                context = context,
                file = sourceApk,
                originalFileName = displayName,
                sourceType = "INSTALLED",
                overridePackageInfo = info
            )
        }.onFailure { err ->
            Log.e(TAG, "Failed to inspect installed package $packageName: ${err.message}")
        }
    }

    suspend fun scanLauncherApps(context: Context): List<InstalledLauncherApp> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            val iconDir = File(context.filesDir, "apk_icons").apply { mkdirs() }
            val seen = mutableSetOf<String>()
            val apps = mutableListOf<InstalledLauncherApp>()

            for (ri in resolved) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!seen.add(pkg)) continue
                runCatching {
                    val pkgInfo = getPackageInfoCompat(pm, pkg)
                    val label = ri.loadLabel(pm).toString().ifBlank { pkg }
                    val versionName = pkgInfo.versionName ?: "1.0"
                    val versionCode = versionCodeCompat(pkgInfo)
                    val targetSdk = pkgInfo.applicationInfo?.targetSdkVersion ?: 0
                    val iconFile = File(iconDir, "${safeFileName(pkg)}.png")
                    if (!iconFile.exists()) {
                        saveDrawableAsPng(ri.loadIcon(pm), iconFile)
                    }
                    apps.add(
                        InstalledLauncherApp(
                            packageName = pkg,
                            label = label,
                            versionName = versionName,
                            versionCode = versionCode,
                            targetSdk = targetSdk,
                            iconPath = if (iconFile.exists()) iconFile.absolutePath else null
                        )
                    )
                }
            }

            apps.sortedWith(
                compareByDescending<InstalledLauncherApp> { it.packageName == context.packageName }
                    .thenBy { it.label.lowercase() }
            )
        }

    private fun inspectLocalFile(
        context: Context,
        file: File,
        originalFileName: String,
        sourceType: String,
        overridePackageInfo: PackageInfo? = null
    ): ApkRecordEntity {
        val pm = context.packageManager
        val archiveInfo = overridePackageInfo ?: getArchivePackageInfoCompat(pm, file.absolutePath)
            ?: throw IllegalArgumentException(
                "File is not a valid Android APK archive or manifest could not be parsed."
            )

        val appInfo = archiveInfo.applicationInfo?.apply {
            if (overridePackageInfo == null) {
                sourceDir = file.absolutePath
                publicSourceDir = file.absolutePath
            }
        }

        val packageName = archiveInfo.packageName ?: originalFileName.substringBeforeLast(".")
        val label = runCatching {
            appInfo?.let { pm.getApplicationLabel(it).toString() }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName

        val versionName = archiveInfo.versionName ?: "unknown"
        val versionCode = versionCodeCompat(archiveInfo)
        val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            appInfo?.minSdkVersion ?: 0
        } else {
            0
        }
        val targetSdk = appInfo?.targetSdkVersion ?: 0

        val permissions = archiveInfo.requestedPermissions?.distinct()?.sorted().orEmpty()
        val activities = archiveInfo.activities?.mapNotNull { it.name }?.distinct().orEmpty()
        val services = archiveInfo.services?.mapNotNull { it.name }?.distinct().orEmpty()
        val receivers = archiveInfo.receivers?.mapNotNull { it.name }?.distinct().orEmpty()
        val providers = archiveInfo.providers?.mapNotNull { it.name }?.distinct().orEmpty()

        val iconFile = File(File(context.filesDir, "apk_icons").apply { mkdirs() }, "${safeFileName(packageName)}.png")
        runCatching {
            appInfo?.loadIcon(pm)?.let { drawable ->
                saveDrawableAsPng(drawable, iconFile)
            }
        }

        var dexCount = 0
        var entryCount = 0
        val soAbis = linkedSetOf<String>()
        val sampleEntries = mutableListOf<String>()
        var hasManifest = false

        ZipFile(file).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val name = entry.name
                entryCount++
                if (name == "AndroidManifest.xml") hasManifest = true
                if (name.matches(Regex("^classes\\d*\\.dex$"))) dexCount++
                if (name.startsWith("lib/") && name.endsWith(".so")) {
                    val parts = name.split("/")
                    if (parts.size >= 3) soAbis.add(parts[1])
                }
                if (sampleEntries.size < MAX_SAMPLE_ENTRIES) {
                    sampleEntries.add("$name (${formatBytes(entry.size.coerceAtLeast(0L))})")
                }
            }
        }

        if (!hasManifest) {
            Log.w(TAG, "Archive $originalFileName is missing binary AndroidManifest.xml")
        }

        val sha256 = computeSha256(file)
        val signerSummary = extractSignerSummary(archiveInfo)
        val installedOnDevice = isPackageInstalled(pm, packageName)

        return ApkRecordEntity(
            packageName = packageName,
            appLabel = label,
            versionName = versionName,
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            fileName = originalFileName,
            fileSizeBytes = file.length(),
            sha256 = sha256,
            dexCount = dexCount,
            entryCount = entryCount,
            soAbisCsv = soAbis.sorted().joinToString("|"),
            permissionsCsv = permissions.joinToString("|"),
            activitiesCsv = activities.take(60).joinToString("|"),
            servicesCsv = services.take(40).joinToString("|"),
            receiversCsv = receivers.take(40).joinToString("|"),
            providersCsv = providers.take(40).joinToString("|"),
            sampleEntriesCsv = sampleEntries.joinToString("|"),
            signerSummary = signerSummary,
            sourceType = sourceType,
            isInstalled = installedOnDevice,
            iconPath = if (iconFile.exists()) iconFile.absolutePath else null,
            lastOpenedAt = System.currentTimeMillis()
        )
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast("/")?.takeIf { it.isNotBlank() }
            ?: "imported.apk"
    }

    private fun copyUriToFile(context: Context, uri: Uri, destination: File): Long {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open input stream for dropped file.")
        var total = 0L
        input.use { src ->
            FileOutputStream(destination).use { dst ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = src.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_ARCHIVE_BYTES) {
                        throw IllegalArgumentException("APK exceeds 250 MB inspection limit.")
                    }
                    dst.write(buffer, 0, read)
                }
            }
        }
        return total
    }

    private fun getArchivePackageInfoCompat(pm: PackageManager, path: String): PackageInfo? {
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(path, flags)
        }
    }

    private fun getPackageInfoCompat(pm: PackageManager, packageName: String): PackageInfo {
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, flags)
        }
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
        }.isSuccess
    }

    private fun versionCodeCompat(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun extractSignerSummary(info: PackageInfo): String {
        return runCatching {
            val bytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                    ?: info.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return "Unsigned / Not exposed"

            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            "SHA-256 " + digest.take(8).joinToString(":") { "%02X".format(it) }
        }.getOrElse { "Unavailable" }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun saveDrawableAsPng(drawable: Drawable, outFile: File) {
        runCatching {
            val size = 128
            val bitmap = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                Bitmap.createScaledBitmap(drawable.bitmap, size, size, true)
            } else {
                Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bmp ->
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, size, size)
                    drawable.draw(canvas)
                }
            }
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, stream)
            }
        }
    }

    private fun safeFileName(value: String): String =
        value.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        return "%.2f MB".format(mb)
    }
}
