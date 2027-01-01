package com.example.data.iso

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.db.IsoImageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Streaming ISO-9660 / UDF / El Torito boot-descriptor parser.
 * Reads only the leading volume descriptor sectors (~512 KB) so multi-GB
 * Windows 11 / Linux ISO files can be inspected without copying or OOM.
 */
object IsoInspector {
    private const val TAG = "DroidDock.IsoParser"
    private const val SECTOR_SIZE = 2048
    private const val PVD_OFFSET = 16 * SECTOR_SIZE // Sector 16 = 32768 bytes
    private const val READ_BUFFER_BYTES = 256 * 1024 // Read first 256 KB (128 sectors)

    suspend fun inspectFromUri(context: Context, uri: Uri): Result<IsoImageEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (displayName, reportedSize) = resolveFileMeta(context, uri)
                Log.i(TAG, "Inspecting ISO stream: $displayName (reported=${reportedSize}B)")

                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open input stream for ISO image.")

                val header = input.use { stream -> readLeadingBytes(stream, READ_BUFFER_BYTES) }
                if (header.size < PVD_OFFSET + 2048) {
                    throw IllegalArgumentException(
                        "File is too small (${header.size} bytes) to contain an ISO-9660 volume descriptor."
                    )
                }

                // Compute real SHA-256 fingerprint of the leading boot/descriptor region
                val headerSha256 = sha256Hex(header)

                // Walk ISO-9660 / El Torito / UDF volume descriptors starting at sector 16
                var volumeId = ""
                var systemId = ""
                var publisher = ""
                var applicationId = ""
                var hasIso9660 = false
                var hasElTorito = false
                var hasUdf = false
                var volumeSpaceBlocks = 0L
                var logicalBlockSize = SECTOR_SIZE
                var bootSystemId = ""

                var offset = PVD_OFFSET
                while (offset + SECTOR_SIZE <= header.size) {
                    val typeCode = header[offset].toInt() and 0xFF
                    val ident = String(header, offset + 1, 5, StandardCharsets.US_ASCII)

                    when (ident) {
                        "CD001" -> {
                            hasIso9660 = true
                            when (typeCode) {
                                0 -> { // Boot Record (El Torito)
                                    val bSys = readAscii(header, offset + 7, 32)
                                    if (bSys.contains("EL TORITO", ignoreCase = true)) {
                                        hasElTorito = true
                                        bootSystemId = bSys
                                    }
                                }
                                1 -> { // Primary Volume Descriptor
                                    systemId = readAscii(header, offset + 8, 32)
                                    volumeId = readAscii(header, offset + 40, 32)
                                    volumeSpaceBlocks = readUInt32LE(header, offset + 80)
                                    logicalBlockSize = readUInt16LE(header, offset + 128).takeIf { it > 0 } ?: SECTOR_SIZE
                                    publisher = readAscii(header, offset + 318, 128)
                                    applicationId = readAscii(header, offset + 574, 128)
                                }
                                255 -> { // Volume Descriptor Set Terminator
                                    // Continue scanning briefly for UDF NSR02/NSR03 descriptors
                                }
                            }
                        }
                        "BEA01", "TEA01" -> {
                            // Extended Volume Descriptor Area (UDF indicator)
                        }
                        "NSR02", "NSR03" -> {
                            hasUdf = true
                        }
                    }
                    offset += SECTOR_SIZE
                }

                // Also detect Windows 11 / OS hints from Volume ID & filename
                val guessedOs = detectOsLabel(volumeId, displayName, hasUdf)
                val guessedArch = detectArchitecture(volumeId, displayName)
                val bootMode = when {
                    guessedOs.contains("Windows 11", ignoreCase = true) -> "UEFI + TPM 2.0"
                    hasElTorito && hasUdf -> "UEFI / BIOS Hybrid"
                    hasElTorito -> "El Torito Bootable"
                    hasUdf -> "UDF Data / Optical"
                    hasIso9660 -> "ISO-9660 Non-Boot"
                    else -> "Raw Disk Image"
                }

                val computedSize = if (reportedSize > 0L) {
                    reportedSize
                } else {
                    volumeSpaceBlocks * logicalBlockSize.toLong()
                }

                val finalVolumeId = volumeId.ifBlank {
                    displayName.substringBeforeLast(".").uppercase().take(32)
                }

                val entity = IsoImageEntity(
                    id = "${displayName}_${headerSha256.take(12)}",
                    fileName = displayName,
                    volumeId = finalVolumeId,
                    systemId = systemId.ifBlank { if (hasUdf) "UDF Optical" else "Unknown" },
                    publisher = publisher.ifBlank { "Not specified" },
                    applicationId = applicationId.ifBlank { "Not specified" },
                    fileSizeBytes = computedSize,
                    sectorCount = if (volumeSpaceBlocks > 0L) volumeSpaceBlocks else computedSize / SECTOR_SIZE,
                    blockSizeBytes = logicalBlockSize,
                    hasIso9660 = hasIso9660,
                    hasUdf = hasUdf,
                    hasElToritoBoot = hasElTorito,
                    bootSystemId = bootSystemId.ifBlank { if (hasUdf) "UDF Bootable" else "None detected" },
                    detectedOs = guessedOs,
                    detectedArch = guessedArch,
                    recommendedBootMode = bootMode,
                    headerSha256 = headerSha256,
                    lastOpenedAt = System.currentTimeMillis()
                )

                Log.i(
                    TAG,
                    "Parsed ISO '$finalVolumeId' | OS=$guessedOs | ISO9660=$hasIso9660 UDF=$hasUdf ElTorito=$hasElTorito | Size=$computedSize"
                )
                entity
            }.onFailure { err ->
                Log.e(TAG, "Failed to parse ISO from $uri: ${err.message}")
            }
        }

    private fun resolveFileMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = ""
        var size = -1L
        if (uri.scheme == "content") {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    if (!cursor.isNull(0)) name = cursor.getString(0) ?: ""
                    if (!cursor.isNull(1)) size = cursor.getLong(1)
                }
            }
        }
        val safeName = name.ifBlank {
            uri.lastPathSegment?.substringAfterLast("/")?.takeIf { it.isNotBlank() } ?: "image.iso"
        }
        return safeName to size
    }

    private fun readLeadingBytes(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(out, total, maxBytes - total)
            if (read <= 0) break
            total += read
        }
        return if (total == maxBytes) out else out.copyOf(total)
    }

    private fun readAscii(bytes: ByteArray, offset: Int, length: Int): String {
        if (offset + length > bytes.size) return ""
        return String(bytes, offset, length, StandardCharsets.US_ASCII)
            .replace('\u0000', ' ')
            .trim()
    }

    private fun readUInt16LE(bytes: ByteArray, offset: Int): Int {
        if (offset + 2 > bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readUInt32LE(bytes: ByteArray, offset: Int): Long {
        if (offset + 4 > bytes.size) return 0L
        return (bytes[offset].toLong() and 0xFFL) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFFL) shl 24)
    }

    private fun sha256Hex(data: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(data)
            .joinToString("") { "%02x".format(it) }
    }

    private fun detectOsLabel(volumeId: String, fileName: String, hasUdf: Boolean): String {
        val combined = "$volumeId $fileName".lowercase()
        return when {
            combined.contains("win11") || combined.contains("windows 11") || combined.contains("windows11") ->
                "Windows 11"
            combined.contains("win10") || combined.contains("windows 10") || combined.contains("cccoma") ->
                "Windows 10/11"
            combined.contains("windows") || combined.contains("win_") || combined.contains("winserver") ->
                "Windows"
            combined.contains("ubuntu") -> "Ubuntu Linux"
            combined.contains("debian") -> "Debian Linux"
            combined.contains("fedora") -> "Fedora Linux"
            combined.contains("arch") -> "Arch Linux"
            combined.contains("android") || combined.contains("bliss") -> "Android-x86"
            hasUdf -> "UEFI / UDF OS Image"
            else -> "Custom ISO Image"
        }
    }

    private fun detectArchitecture(volumeId: String, fileName: String): String {
        val combined = "$volumeId $fileName".lowercase()
        return when {
            combined.contains("arm64") || combined.contains("aarch64") -> "arm64-v8a"
            combined.contains("x64") || combined.contains("amd64") || combined.contains("x86_64") -> "x86_64"
            combined.contains("x86") || combined.contains("i386") -> "x86"
            else -> "x86_64"
        }
    }
}
