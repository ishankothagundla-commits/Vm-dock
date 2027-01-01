package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "apk_records")
data class ApkRecordEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val fileName: String,
    val fileSizeBytes: Long,
    val sha256: String,
    val dexCount: Int,
    val entryCount: Int,
    val soAbisCsv: String,
    val permissionsCsv: String,
    val activitiesCsv: String,
    val servicesCsv: String,
    val receiversCsv: String,
    val providersCsv: String,
    val sampleEntriesCsv: String,
    val signerSummary: String,
    val sourceType: String, // "ARCHIVE" or "INSTALLED"
    val isInstalled: Boolean,
    val iconPath: String?,
    val lastOpenedAt: Long = System.currentTimeMillis()
) {
    val soAbis: List<String>
        get() = soAbisCsv.split("|").filter { it.isNotBlank() }

    val permissions: List<String>
        get() = permissionsCsv.split("|").filter { it.isNotBlank() }

    val activities: List<String>
        get() = activitiesCsv.split("|").filter { it.isNotBlank() }

    val services: List<String>
        get() = servicesCsv.split("|").filter { it.isNotBlank() }

    val receivers: List<String>
        get() = receiversCsv.split("|").filter { it.isNotBlank() }

    val providers: List<String>
        get() = providersCsv.split("|").filter { it.isNotBlank() }

    val sampleEntries: List<String>
        get() = sampleEntriesCsv.split("|").filter { it.isNotBlank() }
}

@Entity(tableName = "saved_filters")
data class SavedFilterEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val label: String,
    val query: String,
    val minLevel: String,
    val isRegex: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "iso_images")
data class IsoImageEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val volumeId: String,
    val systemId: String,
    val publisher: String,
    val applicationId: String,
    val fileSizeBytes: Long,
    val sectorCount: Long,
    val blockSizeBytes: Int,
    val hasIso9660: Boolean,
    val hasUdf: Boolean,
    val hasElToritoBoot: Boolean,
    val bootSystemId: String,
    val detectedOs: String,
    val detectedArch: String,
    val recommendedBootMode: String,
    val headerSha256: String,
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vm_profiles")
data class VmProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val osFamily: String, // "Windows 11", "Linux", "Android x86", "Custom ISO"
    val architecture: String, // "x86_64", "arm64-v8a"
    val cpuCores: Int,
    val ramGb: Int,
    val diskGb: Int,
    val bootMode: String, // "UEFI + TPM 2.0", "UEFI", "Legacy BIOS"
    val networkMode: String, // "NAT", "Bridged", "Host-Only"
    val displayRes: String, // "1920x1080", "1280x800", "2560x1440"
    val acceleration: String, // "KVM", "WHPX", "HVF", "TCG"
    val attachedIsoId: String?,
    val attachedIsoName: String?,
    val tpmEnabled: Boolean,
    val secureBootEnabled: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)
