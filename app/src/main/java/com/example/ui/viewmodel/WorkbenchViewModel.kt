package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.apk.ApkInspector
import com.example.data.apk.InstalledLauncherApp
import com.example.data.db.ApkRecordEntity
import com.example.data.db.DroidDockDatabase
import com.example.data.db.IsoImageEntity
import com.example.data.db.SavedFilterEntity
import com.example.data.db.VmProfileEntity
import com.example.data.db.WorkbenchRepository
import com.example.data.iso.IsoInspector
import com.example.data.logcat.LogEntry
import com.example.data.logcat.LogLevel
import com.example.data.logcat.LogcatEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WorkbenchTab(val label: String) {
    VIEWPORT("Viewport"),
    VMS("VMs"),
    APKS("APKs"),
    LOGCAT("Logcat"),
    INSPECT("Inspect")
}

enum class DockTab(val label: String) {
    LOGCAT("Logcat"),
    VMS("VMs"),
    INSPECT("Inspect"),
    APKS("APKs"),
    ADB("ADB")
}

enum class DevicePreset(
    val title: String,
    val widthDp: Int,
    val heightDp: Int,
    val densityLabel: String,
    val apiLabel: String,
    val cornerDp: Int,
    val aspectRatio: Float
) {
    PIXEL_9_PRO("Pixel 9 Pro", 412, 915, "420 dpi (xxhdpi)", "API 35", 32, 9f / 20f),
    COMPACT_PHONE("Compact Phone", 360, 780, "480 dpi (xxhdpi)", "API 34", 26, 9f / 19.5f),
    FOLDABLE_INNER("Foldable Inner", 673, 841, "380 dpi (xhdpi)", "API 35", 22, 4f / 5f),
    TABLET_10("Tablet 10\"", 1024, 720, "240 dpi (hdpi)", "API 35", 18, 16f / 11f)
}

sealed interface ImportState {
    data object Idle : ImportState
    data class Parsing(val label: String) : ImportState
    data class Error(val message: String) : ImportState
}

data class EmulatorViewportState(
    val preset: DevicePreset = DevicePreset.PIXEL_9_PRO,
    val isLandscape: Boolean = false,
    val previewDarkTheme: Boolean = true,
    val showGrid: Boolean = false,
    val showLayoutBounds: Boolean = false,
    val showSafeArea: Boolean = true,
    val simulatedBattery: Int = 92,
    val simulatedNetwork: String = "5G",
    val lastKeyEvent: String? = null,
    val isDragHovering: Boolean = false
) {
    val effectiveWidthDp: Int
        get() = if (isLandscape) preset.heightDp else preset.widthDp

    val effectiveHeightDp: Int
        get() = if (isLandscape) preset.widthDp else preset.heightDp

    val effectiveAspectRatio: Float
        get() = if (isLandscape) 1f / preset.aspectRatio else preset.aspectRatio
}

data class LogcatFilterState(
    val query: String = "",
    val minLevel: LogLevel = LogLevel.VERBOSE,
    val isRegex: Boolean = false,
    val isPaused: Boolean = false,
    val autoScroll: Boolean = true,
    val wrapLines: Boolean = true
)

class WorkbenchViewModel(application: Application) : AndroidViewModel(application) {
    private val tag = "DroidDock.Workbench"

    private val database = DroidDockDatabase.getInstance(application)
    private val repository = WorkbenchRepository(
        apkRecordDao = database.apkRecordDao(),
        savedFilterDao = database.savedFilterDao(),
        isoImageDao = database.isoImageDao(),
        vmProfileDao = database.vmProfileDao()
    )

    private val _selectedTab = MutableStateFlow(WorkbenchTab.VMS)
    val selectedTab: StateFlow<WorkbenchTab> = _selectedTab.asStateFlow()

    private val _selectedDockTab = MutableStateFlow(DockTab.VMS)
    val selectedDockTab: StateFlow<DockTab> = _selectedDockTab.asStateFlow()

    private val _isDarkWorkbench = MutableStateFlow(true)
    val isDarkWorkbench: StateFlow<Boolean> = _isDarkWorkbench.asStateFlow()

    private val _viewportState = MutableStateFlow(EmulatorViewportState())
    val viewportState: StateFlow<EmulatorViewportState> = _viewportState.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    private val _activeApk = MutableStateFlow<ApkRecordEntity?>(null)
    val activeApk: StateFlow<ApkRecordEntity?> = _activeApk.asStateFlow()

    private val _activeIso = MutableStateFlow<IsoImageEntity?>(null)
    val activeIso: StateFlow<IsoImageEntity?> = _activeIso.asStateFlow()

    private val _selectedVmId = MutableStateFlow<Int?>(null)
    val selectedVmId: StateFlow<Int?> = _selectedVmId.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledLauncherApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledLauncherApp>> = _installedApps.asStateFlow()

    private val _isScanningApps = MutableStateFlow(false)
    val isScanningApps: StateFlow<Boolean> = _isScanningApps.asStateFlow()

    private val _rawLogs = MutableStateFlow<List<LogEntry>>(emptyList())
    private val _logFilter = MutableStateFlow(LogcatFilterState())
    val logFilter: StateFlow<LogcatFilterState> = _logFilter.asStateFlow()

    private val _selectedLogEntry = MutableStateFlow<LogEntry?>(null)
    val selectedLogEntry: StateFlow<LogEntry?> = _selectedLogEntry.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var logStreamJob: Job? = null
    private val maxLogs = 1200

    val apkHistory: StateFlow<List<ApkRecordEntity>> = repository.apkRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedFilters: StateFlow<List<SavedFilterEntity>> = repository.savedFilters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isoImages: StateFlow<List<IsoImageEntity>> = repository.isoImages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vmProfiles: StateFlow<List<VmProfileEntity>> = repository.vmProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredLogs: StateFlow<List<LogEntry>> = combine(_rawLogs, _logFilter) { logs, filter ->
        val trimmedQuery = filter.query.trim()
        val compiledRegex = if (filter.isRegex && trimmedQuery.isNotEmpty()) {
            runCatching { Regex(trimmedQuery, RegexOption.IGNORE_CASE) }.getOrNull()
        } else {
            null
        }
        logs.filter { entry ->
            val levelOk = entry.level.priority >= filter.minLevel.priority
            if (!levelOk) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true
            if (filter.isRegex) {
                if (compiledRegex != null) {
                    compiledRegex.containsMatchIn(entry.tag) ||
                        compiledRegex.containsMatchIn(entry.message)
                } else {
                    true
                }
            } else {
                entry.tag.contains(trimmedQuery, ignoreCase = true) ||
                    entry.message.contains(trimmedQuery, ignoreCase = true) ||
                    entry.pid.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logCounts: StateFlow<Map<LogLevel, Int>> = _rawLogs
        .combine(_logFilter) { logs, _ ->
            val counts = mutableMapOf<LogLevel, Int>()
            LogLevel.entries.forEach { counts[it] = 0 }
            logs.forEach { entry ->
                counts[entry.level] = (counts[entry.level] ?: 0) + 1
            }
            counts
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        Log.i(tag, "DroidDock workbench initialized (${DevicePreset.PIXEL_9_PRO.title})")
        startLogcatStream()
        refreshInstalledApps()
        viewModelScope.launch {
            apkHistory.collect { list ->
                if (_activeApk.value == null && list.isNotEmpty()) {
                    _activeApk.value = list.first()
                }
            }
        }
        viewModelScope.launch {
            isoImages.collect { list ->
                if (_activeIso.value == null && list.isNotEmpty()) {
                    _activeIso.value = list.first()
                }
            }
        }
        viewModelScope.launch {
            vmProfiles.collect { list ->
                if (_selectedVmId.value == null && list.isNotEmpty()) {
                    _selectedVmId.value = list.first().id
                }
            }
        }
    }

    fun selectTab(tab: WorkbenchTab) {
        _selectedTab.value = tab
    }

    fun selectDockTab(tab: DockTab) {
        _selectedDockTab.value = tab
    }

    fun toggleWorkbenchTheme() {
        _isDarkWorkbench.update { !it }
        Log.d(tag, "Workbench theme set to ${if (_isDarkWorkbench.value) "Dark" else "Light"}")
    }

    fun setDragHovering(hovering: Boolean) {
        _viewportState.update { it.copy(isDragHovering = hovering) }
    }

    fun selectPreset(preset: DevicePreset) {
        _viewportState.update { it.copy(preset = preset) }
        Log.i("DroidDock.Device", "Switched viewport preset -> ${preset.title} (${preset.widthDp}x${preset.heightDp}dp)")
    }

    fun toggleOrientation() {
        _viewportState.update { it.copy(isLandscape = !it.isLandscape) }
        val state = _viewportState.value
        Log.i(
            "DroidDock.Device",
            "Rotated viewport -> ${if (state.isLandscape) "Landscape" else "Portrait"} " +
                "(${state.effectiveWidthDp}x${state.effectiveHeightDp}dp)"
        )
    }

    fun togglePreviewTheme() {
        _viewportState.update { it.copy(previewDarkTheme = !it.previewDarkTheme) }
        Log.d("DroidDock.Device", "Preview UI mode -> ${if (_viewportState.value.previewDarkTheme) "Night" else "Day"}")
    }

    fun toggleGrid() {
        _viewportState.update { it.copy(showGrid = !it.showGrid) }
        Log.d("DroidDock.Overlay", "8dp layout grid -> ${_viewportState.value.showGrid}")
    }

    fun toggleLayoutBounds() {
        _viewportState.update { it.copy(showLayoutBounds = !it.showLayoutBounds) }
        Log.d("DroidDock.Overlay", "Layout bounds overlay -> ${_viewportState.value.showLayoutBounds}")
    }

    fun toggleSafeArea() {
        _viewportState.update { it.copy(showSafeArea = !it.showSafeArea) }
        Log.d("DroidDock.Overlay", "Safe-area insets overlay -> ${_viewportState.value.showSafeArea}")
    }

    fun dispatchHardwareKey(keyName: String) {
        _viewportState.update { it.copy(lastKeyEvent = keyName) }
        Log.i("DroidDock.Input", "adb shell input keyevent $keyName")
        _toastMessage.value = "Sent $keyName key event (logged to Logcat)"
    }

    /**
     * Auto-routes dropped/opened URIs: `.iso` goes to IsoInspector + VM Manager,
     * everything else is inspected as an Android `.apk` archive.
     */
    fun importDroppedUri(uri: Uri) {
        val name = resolveDisplayName(uri).lowercase()
        if (name.endsWith(".iso") || name.endsWith(".img")) {
            importIsoUri(uri)
        } else {
            importApkUri(uri)
        }
    }

    fun importApkUri(uri: Uri) {
        viewModelScope.launch {
            _importState.value = ImportState.Parsing("Parsing APK archive...")
            _viewportState.update { it.copy(isDragHovering = false) }
            val result = ApkInspector.inspectFromUri(getApplication(), uri)
            result.onSuccess { record ->
                repository.saveApkRecord(record)
                _activeApk.value = record
                _importState.value = ImportState.Idle
                _selectedDockTab.value = DockTab.INSPECT
                _toastMessage.value = "Loaded ${record.appLabel} (${record.packageName})"
            }.onFailure { err ->
                _importState.value = ImportState.Error(err.message ?: "Unable to parse APK file.")
                _toastMessage.value = err.message ?: "APK import failed"
            }
        }
    }

    fun importIsoUri(uri: Uri) {
        viewModelScope.launch {
            _importState.value = ImportState.Parsing("Reading ISO-9660 / UDF descriptors...")
            _viewportState.update { it.copy(isDragHovering = false) }
            val result = IsoInspector.inspectFromUri(getApplication(), uri)
            result.onSuccess { iso ->
                repository.saveIsoImage(iso)
                _activeIso.value = iso
                _importState.value = ImportState.Idle
                // Auto-create a ready VM profile when a new ISO is imported
                val isWin11 = iso.detectedOs.contains("Windows 11", ignoreCase = true) ||
                    iso.detectedOs.contains("Windows", ignoreCase = true)
                val newProfile = VmProfileEntity(
                    name = "${iso.detectedOs} VM",
                    osFamily = iso.detectedOs,
                    architecture = iso.detectedArch,
                    cpuCores = if (isWin11) 4 else 2,
                    ramGb = if (isWin11) 8 else 4,
                    diskGb = if (isWin11) 80 else 40,
                    bootMode = iso.recommendedBootMode,
                    networkMode = "NAT",
                    displayRes = "1920x1080",
                    acceleration = "KVM",
                    attachedIsoId = iso.id,
                    attachedIsoName = iso.fileName,
                    tpmEnabled = isWin11,
                    secureBootEnabled = isWin11
                )
                val id = repository.saveVmProfile(newProfile).toInt()
                _selectedVmId.value = id
                _selectedTab.value = WorkbenchTab.VMS
                _selectedDockTab.value = DockTab.VMS
                // Auto-copy ready-to-paste Termux QEMU script to clipboard
                val savedVm = newProfile.copy(id = id)
                val termuxScript = com.example.data.iso.QemuScriptBuilder.buildTermuxScript(savedVm, iso, useX11 = false)
                val cm = getApplication<Application>().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("DroidDock Termux Script", termuxScript))
                Log.i("DroidDock.VM", "Created VM profile '${newProfile.name}' attached to ${iso.fileName} (Termux script copied)")
                _toastMessage.value = "Loaded ${iso.volumeId} — Termux script copied to clipboard!"
            }.onFailure { err ->
                _importState.value = ImportState.Error(err.message ?: "Unable to parse ISO image.")
                _toastMessage.value = err.message ?: "ISO import failed"
            }
        }
    }

    fun selectVm(vmId: Int) {
        _selectedVmId.value = vmId
        val vm = vmProfiles.value.firstOrNull { it.id == vmId }
        if (vm?.attachedIsoId != null) {
            _activeIso.value = isoImages.value.firstOrNull { it.id == vm.attachedIsoId }
        }
    }

    fun saveVmProfile(profile: VmProfileEntity) {
        viewModelScope.launch {
            val savedId = repository.saveVmProfile(profile.copy(updatedAt = System.currentTimeMillis())).toInt()
            if (_selectedVmId.value == null || profile.id == 0) {
                _selectedVmId.value = savedId
            }
            Log.i(
                "DroidDock.VM",
                "Saved VM '${profile.name}' | ${profile.cpuCores} vCPU | ${profile.ramGb}GB RAM | ${profile.diskGb}GB | ${profile.bootMode}"
            )
            _toastMessage.value = "Saved VM profile \"${profile.name}\""
        }
    }

    fun deleteVmProfile(id: Int) {
        viewModelScope.launch {
            repository.deleteVmProfile(id)
            if (_selectedVmId.value == id) {
                _selectedVmId.value = vmProfiles.value.firstOrNull { it.id != id }?.id
            }
            Log.i("DroidDock.VM", "Deleted VM profile #$id")
        }
    }

    fun deleteIsoImage(id: String) {
        viewModelScope.launch {
            repository.deleteIsoImage(id)
            if (_activeIso.value?.id == id) {
                _activeIso.value = isoImages.value.firstOrNull { it.id != id }
            }
            Log.i("DroidDock.IsoParser", "Removed ISO record: $id")
        }
    }

    fun inspectInstalledApp(packageName: String) {
        viewModelScope.launch {
            _importState.value = ImportState.Parsing("Inspecting $packageName...")
            val result = ApkInspector.inspectInstalledPackage(getApplication(), packageName)
            result.onSuccess { record ->
                repository.saveApkRecord(record)
                _activeApk.value = record
                _importState.value = ImportState.Idle
                _selectedTab.value = WorkbenchTab.VIEWPORT
                _selectedDockTab.value = DockTab.INSPECT
                _toastMessage.value = "Inspecting ${record.appLabel}"
            }.onFailure { err ->
                _importState.value = ImportState.Error(err.message ?: "Unable to inspect package.")
                _toastMessage.value = err.message ?: "Inspection failed"
            }
        }
    }

    fun selectApkRecord(record: ApkRecordEntity) {
        _activeApk.value = record
        Log.d(tag, "Selected workspace APK: ${record.packageName}")
        _selectedTab.value = WorkbenchTab.VIEWPORT
    }

    fun deleteApkRecord(packageName: String) {
        viewModelScope.launch {
            repository.deleteApkRecord(packageName)
            if (_activeApk.value?.packageName == packageName) {
                _activeApk.value = apkHistory.value.firstOrNull { it.packageName != packageName }
            }
            Log.i(tag, "Removed APK record: $packageName")
        }
    }

    fun clearImportError() {
        _importState.value = ImportState.Idle
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _isScanningApps.value = true
            val scanned = ApkInspector.scanLauncherApps(getApplication())
            _installedApps.value = scanned
            _isScanningApps.value = false
            Log.d("DroidDock.Scanner", "Discovered ${scanned.size} launchable packages on device")
        }
    }

    // Logcat controls
    fun updateLogQuery(query: String) {
        _logFilter.update { it.copy(query = query) }
    }

    fun updateLogMinLevel(level: LogLevel) {
        _logFilter.update { it.copy(minLevel = level) }
    }

    fun toggleLogRegex() {
        _logFilter.update { it.copy(isRegex = !it.isRegex) }
    }

    fun toggleLogPause() {
        _logFilter.update { it.copy(isPaused = !it.isPaused) }
    }

    fun toggleAutoScroll() {
        _logFilter.update { it.copy(autoScroll = !it.autoScroll) }
    }

    fun toggleWrapLines() {
        _logFilter.update { it.copy(wrapLines = !it.wrapLines) }
    }

    fun selectLogEntry(entry: LogEntry?) {
        _selectedLogEntry.value = entry
    }

    fun clearLogs() {
        _rawLogs.value = emptyList()
        viewModelScope.launch {
            LogcatEngine.clearBuffer()
            Log.i("DroidDock.Logcat", "Logcat buffer cleared by user")
        }
    }

    fun emitTestLog(level: LogLevel, tagText: String, messageText: String) {
        LogcatEngine.emitTestLog(level, tagText, messageText)
    }

    fun saveCurrentFilter(label: String) {
        val current = _logFilter.value
        val name = label.trim().ifBlank { current.query.ifBlank { "${current.minLevel.label}+" } }
        viewModelScope.launch {
            repository.saveFilter(
                SavedFilterEntity(
                    label = name,
                    query = current.query,
                    minLevel = current.minLevel.code,
                    isRegex = current.isRegex
                )
            )
            _toastMessage.value = "Saved filter \"$name\""
        }
    }

    fun applySavedFilter(filter: SavedFilterEntity) {
        _logFilter.update {
            it.copy(
                query = filter.query,
                minLevel = LogLevel.fromCode(filter.minLevel),
                isRegex = filter.isRegex
            )
        }
    }

    fun deleteSavedFilter(id: Int) {
        viewModelScope.launch {
            repository.deleteFilter(id)
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun notifyMessage(message: String) {
        _toastMessage.value = message
    }

    private fun startLogcatStream() {
        logStreamJob?.cancel()
        logStreamJob = viewModelScope.launch {
            LogcatEngine.streamProcessLogs().collect { entry ->
                if (_logFilter.value.isPaused) return@collect
                _rawLogs.update { existing ->
                    if (existing.size >= maxLogs) {
                        existing.drop(existing.size - maxLogs + 1) + entry
                    } else {
                        existing + entry
                    }
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        val ctx = getApplication<Application>()
        if (uri.scheme == "content") {
            runCatching {
                ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst() && !cursor.isNull(0)) {
                            return cursor.getString(0) ?: ""
                        }
                    }
            }
        }
        return uri.lastPathSegment?.substringAfterLast("/") ?: ""
    }

    fun buildAdbCommands(apk: ApkRecordEntity?): List<Pair<String, String>> {
        val file = apk?.fileName ?: "app-debug.apk"
        val pkg = apk?.packageName ?: "com.example.app"
        val activity = apk?.activities?.firstOrNull() ?: ".MainActivity"
        return listOf(
            "Install / Replace APK" to "adb install -r -t \"$file\"",
            "Launch Main Activity" to "adb shell am start -n $pkg/$activity",
            "Stream App Logcat" to "adb logcat --pid=\$(adb shell pidof -s $pkg)",
            "Filter Errors & Warnings" to "adb logcat *:W",
            "Clear Logcat Buffer" to "adb logcat -c",
            "Inspect Package Dumpsys" to "adb shell dumpsys package $pkg",
            "Pull Installed APK" to "adb shell pm path $pkg",
            "Reset App Permissions" to "adb shell pm reset-permissions $pkg",
            "Capture Screenshot" to "adb exec-out screencap -p > screen.png"
        )
    }

    override fun onCleared() {
        logStreamJob?.cancel()
        super.onCleared()
    }
}
