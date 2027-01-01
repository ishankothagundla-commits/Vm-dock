package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.MonoBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.DockTab
import com.example.ui.viewmodel.WorkbenchTab
import com.example.ui.viewmodel.WorkbenchViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkbenchScreen(
    viewModel: WorkbenchViewModel,
    modifier: Modifier = Modifier
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedDockTab by viewModel.selectedDockTab.collectAsStateWithLifecycle()
    val isDarkWorkbench by viewModel.isDarkWorkbench.collectAsStateWithLifecycle()
    val viewportState by viewModel.viewportState.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val activeApk by viewModel.activeApk.collectAsStateWithLifecycle()
    val activeIso by viewModel.activeIso.collectAsStateWithLifecycle()
    val selectedVmId by viewModel.selectedVmId.collectAsStateWithLifecycle()
    val isoImages by viewModel.isoImages.collectAsStateWithLifecycle()
    val vmProfiles by viewModel.vmProfiles.collectAsStateWithLifecycle()
    val apkHistory by viewModel.apkHistory.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isScanningApps by viewModel.isScanningApps.collectAsStateWithLifecycle()
    val filteredLogs by viewModel.filteredLogs.collectAsStateWithLifecycle()
    val logCounts by viewModel.logCounts.collectAsStateWithLifecycle()
    val logFilter by viewModel.logFilter.collectAsStateWithLifecycle()
    val savedFilters by viewModel.savedFilters.collectAsStateWithLifecycle()
    val selectedLogEntry by viewModel.selectedLogEntry.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    // Zero-permission SAF document pickers for .apk and .iso images
    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importDroppedUri(uri)
        }
    }

    val isoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importIsoUri(uri)
        }
    }

    val openApkPicker: () -> Unit = {
        apkPickerLauncher.launch(
            arrayOf("application/vnd.android.package-archive", "application/x-iso9660-image", "application/octet-stream", "*/*")
        )
    }

    val openIsoPicker: () -> Unit = {
        isoPickerLauncher.launch(
            arrayOf("application/x-iso9660-image", "application/octet-stream", "*/*")
        )
    }

    val adbCommands = remember(activeApk) { viewModel.buildAdbCommands(activeApk) }

    // Return to VMs when pressing Back from secondary mobile tabs
    BackHandler(enabled = selectedTab != WorkbenchTab.VMS) {
        viewModel.selectTab(WorkbenchTab.VMS)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isDesktopLayout = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            when {
                                activeIso != null && (selectedTab == WorkbenchTab.VMS || selectedDockTab == DockTab.VMS) -> {
                                    MonoBadge(
                                        text = activeIso!!.detectedOs,
                                        contentColor = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                activeApk != null -> {
                                    MonoBadge(
                                        text = activeApk!!.appLabel,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                                else -> MonoBadge(text = "APK + ISO VM")
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = openIsoPicker,
                            modifier = Modifier.testTag("topbar_import_iso_btn")
                        ) {
                            Icon(
                                Icons.Rounded.DiscFull,
                                contentDescription = "Import ISO image",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(
                            onClick = openApkPicker,
                            modifier = Modifier.testTag("topbar_import_apk_btn")
                        ) {
                            Icon(
                                Icons.Rounded.FileUpload,
                                contentDescription = stringResource(R.string.action_import_apk),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = viewModel::toggleWorkbenchTheme,
                            modifier = Modifier.testTag("topbar_theme_toggle_btn")
                        ) {
                            Icon(
                                if (isDarkWorkbench) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(R.string.cd_toggle_theme),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isDesktopLayout) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        WorkbenchTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            val icon = when (tab) {
                                WorkbenchTab.VIEWPORT -> if (selected) Icons.Rounded.PhoneAndroid else Icons.Outlined.PhoneAndroid
                                WorkbenchTab.VMS -> if (selected) Icons.Rounded.Computer else Icons.Outlined.Computer
                                WorkbenchTab.APKS -> if (selected) Icons.Rounded.Apps else Icons.Outlined.Apps
                                WorkbenchTab.LOGCAT -> if (selected) Icons.Rounded.BugReport else Icons.Outlined.BugReport
                                WorkbenchTab.INSPECT -> if (selected) Icons.Rounded.Code else Icons.Outlined.Code
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label, fontFamily = JetBrainsMonoFontFamily) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (isDesktopLayout) {
                // Canonical Desktop/Tablet IDE Layout: NavigationRail + Device Viewport + Docked Dev Panel
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        DockTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                DockTab.LOGCAT -> Icons.Rounded.BugReport
                                DockTab.VMS -> Icons.Rounded.Computer
                                DockTab.INSPECT -> Icons.Rounded.Code
                                DockTab.APKS -> Icons.Rounded.Apps
                                DockTab.ADB -> Icons.Rounded.Terminal
                            }
                            NavigationRailItem(
                                selected = selectedDockTab == tab,
                                onClick = { viewModel.selectDockTab(tab) },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (selectedDockTab != DockTab.VMS) {
                        // Center: Emulator Viewport (accepts both dropped .apk and .iso files!)
                        ViewportPane(
                            viewportState = viewportState,
                            activeApk = activeApk,
                            importState = importState,
                            onSelectPreset = viewModel::selectPreset,
                            onToggleOrientation = viewModel::toggleOrientation,
                            onTogglePreviewTheme = viewModel::togglePreviewTheme,
                            onToggleGrid = viewModel::toggleGrid,
                            onToggleLayoutBounds = viewModel::toggleLayoutBounds,
                            onToggleSafeArea = viewModel::toggleSafeArea,
                            onHardwareKey = viewModel::dispatchHardwareKey,
                            onImportApkClick = openApkPicker,
                            onBrowseAppsClick = { viewModel.selectDockTab(DockTab.VMS) },
                            onApkDropped = viewModel::importDroppedUri,
                            onDragHoverChange = viewModel::setDragHovering,
                            onNotify = viewModel::notifyMessage,
                            onClearError = viewModel::clearImportError,
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        )

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    // Right (or full width when VMs is active): Developer Tool Dock
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(0.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = selectedDockTab.label.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(4.dp))
                                if (selectedDockTab == DockTab.LOGCAT) {
                                    MonoBadge(text = "${filteredLogs.size} lines")
                                } else if (selectedDockTab == DockTab.VMS) {
                                    MonoBadge(text = "${vmProfiles.size} VMs • ${isoImages.size} ISOs")
                                }
                            }
                        }

                        Crossfade(
                            targetState = selectedDockTab,
                            animationSpec = spring(),
                            label = "dock_crossfade",
                            modifier = Modifier.weight(1f)
                        ) { tab ->
                            when (tab) {
                                DockTab.LOGCAT -> LogcatPane(
                                    logs = filteredLogs,
                                    logCounts = logCounts,
                                    filterState = logFilter,
                                    savedFilters = savedFilters,
                                    selectedEntry = selectedLogEntry,
                                    isDarkTheme = isDarkWorkbench,
                                    onQueryChange = viewModel::updateLogQuery,
                                    onMinLevelChange = viewModel::updateLogMinLevel,
                                    onToggleRegex = viewModel::toggleLogRegex,
                                    onTogglePause = viewModel::toggleLogPause,
                                    onToggleAutoScroll = viewModel::toggleAutoScroll,
                                    onToggleWrapLines = viewModel::toggleWrapLines,
                                    onClearLogs = viewModel::clearLogs,
                                    onEmitTestLog = viewModel::emitTestLog,
                                    onSaveFilter = viewModel::saveCurrentFilter,
                                    onApplySavedFilter = viewModel::applySavedFilter,
                                    onDeleteSavedFilter = viewModel::deleteSavedFilter,
                                    onSelectEntry = viewModel::selectLogEntry,
                                    onNotify = viewModel::notifyMessage
                                )

                                DockTab.VMS -> VmManagerPane(
                                    isoImages = isoImages,
                                    vmProfiles = vmProfiles,
                                    selectedVmId = selectedVmId,
                                    activeIso = activeIso,
                                    onImportIsoClick = openIsoPicker,
                                    onIsoDropped = viewModel::importIsoUri,
                                    onSelectVm = viewModel::selectVm,
                                    onSaveVm = viewModel::saveVmProfile,
                                    onDeleteVm = viewModel::deleteVmProfile,
                                    onDeleteIso = viewModel::deleteIsoImage,
                                    onNotify = viewModel::notifyMessage
                                )

                                DockTab.INSPECT -> InspectorPane(
                                    apk = activeApk,
                                    adbCommands = adbCommands,
                                    initialAdbMode = false,
                                    onImportApkClick = openApkPicker,
                                    onNotify = viewModel::notifyMessage
                                )

                                DockTab.APKS -> ApkLibraryPane(
                                    apkHistory = apkHistory,
                                    installedApps = installedApps,
                                    activePackage = activeApk?.packageName,
                                    isScanningApps = isScanningApps,
                                    onImportApkClick = openApkPicker,
                                    onApkDropped = viewModel::importDroppedUri,
                                    onSelectRecord = viewModel::selectApkRecord,
                                    onDeleteRecord = viewModel::deleteApkRecord,
                                    onInspectInstalled = viewModel::inspectInstalledApp,
                                    onRefreshInstalled = viewModel::refreshInstalledApps
                                )

                                DockTab.ADB -> InspectorPane(
                                    apk = activeApk,
                                    adbCommands = adbCommands,
                                    initialAdbMode = true,
                                    onImportApkClick = openApkPicker,
                                    onNotify = viewModel::notifyMessage
                                )
                            }
                        }
                    }
                }
            } else {
                // Compact Handheld Layout with crisp spring Crossfade
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = spring(),
                    label = "mobile_tab_crossfade",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) { tab ->
                    when (tab) {
                        WorkbenchTab.VIEWPORT -> ViewportPane(
                            viewportState = viewportState,
                            activeApk = activeApk,
                            importState = importState,
                            onSelectPreset = viewModel::selectPreset,
                            onToggleOrientation = viewModel::toggleOrientation,
                            onTogglePreviewTheme = viewModel::togglePreviewTheme,
                            onToggleGrid = viewModel::toggleGrid,
                            onToggleLayoutBounds = viewModel::toggleLayoutBounds,
                            onToggleSafeArea = viewModel::toggleSafeArea,
                            onHardwareKey = viewModel::dispatchHardwareKey,
                            onImportApkClick = openApkPicker,
                            onBrowseAppsClick = { viewModel.selectTab(WorkbenchTab.VMS) },
                            onApkDropped = viewModel::importDroppedUri,
                            onDragHoverChange = viewModel::setDragHovering,
                            onNotify = viewModel::notifyMessage,
                            onClearError = viewModel::clearImportError
                        )

                        WorkbenchTab.VMS -> VmManagerPane(
                            isoImages = isoImages,
                            vmProfiles = vmProfiles,
                            selectedVmId = selectedVmId,
                            activeIso = activeIso,
                            onImportIsoClick = openIsoPicker,
                            onIsoDropped = viewModel::importIsoUri,
                            onSelectVm = viewModel::selectVm,
                            onSaveVm = viewModel::saveVmProfile,
                            onDeleteVm = viewModel::deleteVmProfile,
                            onDeleteIso = viewModel::deleteIsoImage,
                            onNotify = viewModel::notifyMessage
                        )

                        WorkbenchTab.APKS -> ApkLibraryPane(
                            apkHistory = apkHistory,
                            installedApps = installedApps,
                            activePackage = activeApk?.packageName,
                            isScanningApps = isScanningApps,
                            onImportApkClick = openApkPicker,
                            onApkDropped = viewModel::importDroppedUri,
                            onSelectRecord = viewModel::selectApkRecord,
                            onDeleteRecord = viewModel::deleteApkRecord,
                            onInspectInstalled = viewModel::inspectInstalledApp,
                            onRefreshInstalled = viewModel::refreshInstalledApps
                        )

                        WorkbenchTab.LOGCAT -> LogcatPane(
                            logs = filteredLogs,
                            logCounts = logCounts,
                            filterState = logFilter,
                            savedFilters = savedFilters,
                            selectedEntry = selectedLogEntry,
                            isDarkTheme = isDarkWorkbench,
                            onQueryChange = viewModel::updateLogQuery,
                            onMinLevelChange = viewModel::updateLogMinLevel,
                            onToggleRegex = viewModel::toggleLogRegex,
                            onTogglePause = viewModel::toggleLogPause,
                            onToggleAutoScroll = viewModel::toggleAutoScroll,
                            onToggleWrapLines = viewModel::toggleWrapLines,
                            onClearLogs = viewModel::clearLogs,
                            onEmitTestLog = viewModel::emitTestLog,
                            onSaveFilter = viewModel::saveCurrentFilter,
                            onApplySavedFilter = viewModel::applySavedFilter,
                            onDeleteSavedFilter = viewModel::deleteSavedFilter,
                            onSelectEntry = viewModel::selectLogEntry,
                            onNotify = viewModel::notifyMessage
                        )

                        WorkbenchTab.INSPECT -> InspectorPane(
                            apk = activeApk,
                            adbCommands = adbCommands,
                            initialAdbMode = false,
                            onImportApkClick = openApkPicker,
                            onNotify = viewModel::notifyMessage
                        )
                    }
                }
            }
        }
    }
}
