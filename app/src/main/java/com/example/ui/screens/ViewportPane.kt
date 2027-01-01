package com.example.ui.screens

import android.content.ClipDescription
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BorderAll
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Square
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.apk.ApkInspector
import com.example.data.db.ApkRecordEntity
import com.example.ui.components.ApkIconThumbnail
import com.example.ui.components.MonoBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.launchInstalledPackage
import com.example.ui.components.openAppInfoSettings
import com.example.ui.theme.BezelBody
import com.example.ui.theme.BezelRim
import com.example.ui.theme.BoundsLineColor
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.GridLineColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SafeAreaFill
import com.example.ui.viewmodel.DevicePreset
import com.example.ui.viewmodel.EmulatorViewportState
import com.example.ui.viewmodel.ImportState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViewportPane(
    viewportState: EmulatorViewportState,
    activeApk: ApkRecordEntity?,
    importState: ImportState,
    onSelectPreset: (DevicePreset) -> Unit,
    onToggleOrientation: () -> Unit,
    onTogglePreviewTheme: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleLayoutBounds: () -> Unit,
    onToggleSafeArea: () -> Unit,
    onHardwareKey: (String) -> Unit,
    onImportApkClick: () -> Unit,
    onBrowseAppsClick: () -> Unit,
    onApkDropped: (Uri) -> Unit,
    onDragHoverChange: (Boolean) -> Unit,
    onNotify: (String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Real Android Drag-and-Drop receiver for .apk files dropped from Desktop / Files / Split-screen
    val dropTarget = remember(onApkDropped, onDragHoverChange) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                onDragHoverChange(true)
            }

            override fun onExited(event: DragAndDropEvent) {
                onDragHoverChange(false)
            }

            override fun onEnded(event: DragAndDropEvent) {
                onDragHoverChange(false)
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                onDragHoverChange(false)
                val dragEvent = event.toAndroidDragEvent()
                val clipData = dragEvent.clipData ?: return false
                for (i in 0 until clipData.itemCount) {
                    val uri = clipData.getItemAt(i).uri
                    if (uri != null) {
                        onApkDropped(uri)
                        return true
                    }
                }
                return false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .dragAndDropTarget(
                shouldStartDragAndDrop = { event ->
                    val desc = event.toAndroidDragEvent().clipDescription
                    desc?.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST) == true ||
                        desc?.hasMimeType("application/vnd.android.package-archive") == true ||
                        desc?.hasMimeType("*/*") == true ||
                        true
                },
                target = dropTarget
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Device preset bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DevicePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = viewportState.preset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        modifier = Modifier.testTag("preset_${preset.name.lowercase()}")
                    )
                }
            }

            // Hardware overlay & action toolbar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(12.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleOrientation,
                        modifier = Modifier.testTag("btn_rotate_device")
                    ) {
                        Icon(
                            Icons.Rounded.ScreenRotation,
                            contentDescription = stringResource(R.string.cd_rotate_device),
                            tint = if (viewportState.isLandscape) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onTogglePreviewTheme,
                        modifier = Modifier.testTag("btn_toggle_preview_theme")
                    ) {
                        Icon(
                            if (viewportState.previewDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleGrid,
                        modifier = Modifier.testTag("btn_toggle_grid")
                    ) {
                        Icon(
                            Icons.Rounded.Grid4x4,
                            contentDescription = stringResource(R.string.cd_toggle_grid),
                            tint = if (viewportState.showGrid) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleLayoutBounds,
                        modifier = Modifier.testTag("btn_toggle_bounds")
                    ) {
                        Icon(
                            Icons.Rounded.BorderAll,
                            contentDescription = stringResource(R.string.cd_toggle_bounds),
                            tint = if (viewportState.showLayoutBounds) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleSafeArea,
                        modifier = Modifier.testTag("btn_toggle_safe_area")
                    ) {
                        Icon(
                            Icons.Rounded.Layers,
                            contentDescription = stringResource(R.string.cd_toggle_safe_area),
                            tint = if (viewportState.showSafeArea) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    MonoBadge(
                        text = "${viewportState.effectiveWidthDp}×${viewportState.effectiveHeightDp}dp",
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    MonoBadge(text = viewportState.preset.apiLabel)
                    Spacer(Modifier.width(6.dp))
                    MonoBadge(text = viewportState.preset.densityLabel)
                }
            }

            // Center Stage: Realistic Device Frame Emulator Bezel
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceContainer,
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .border(
                        1.dp,
                        if (viewportState.isDragHovering) EmeraldAccent
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(16.dp)
                    )
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                val aspect = viewportState.effectiveAspectRatio
                val containerWidth = maxWidth
                val frameModifier = if (maxWidth / maxHeight > aspect) {
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(aspect)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspect)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        DeviceFrameBezel(
                            viewportState = viewportState,
                            activeApk = activeApk,
                            importState = importState,
                            onImportApkClick = onImportApkClick,
                            onBrowseAppsClick = onBrowseAppsClick,
                            onClearError = onClearError,
                            onLaunchInstalled = { pkg ->
                                if (!launchInstalledPackage(context, pkg)) {
                                    onNotify("Could not launch $pkg")
                                }
                            },
                            onOpenAppInfo = { pkg -> openAppInfoSettings(context, pkg) },
                            onCopyAdbInstall = { file ->
                                val cmd = "adb install -r -t \"$file\""
                                copyToClipboard(context, "adb install", cmd)
                                onNotify("Copied: $cmd")
                            },
                            modifier = frameModifier
                        )
                    }

                    // Side hardware button rail (desktop-style emulator controls)
                    if (containerWidth > 260.dp) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { onHardwareKey("KEYCODE_POWER") },
                                    modifier = Modifier.testTag("hw_power")
                                ) {
                                    Icon(
                                        Icons.Rounded.PowerSettingsNew,
                                        contentDescription = "Send Power key event",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onHardwareKey("KEYCODE_VOLUME_UP") },
                                    modifier = Modifier.testTag("hw_vol_up")
                                ) {
                                    Icon(
                                        Icons.Rounded.VolumeUp,
                                        contentDescription = stringResource(R.string.cd_volume_up),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onHardwareKey("KEYCODE_VOLUME_DOWN") },
                                    modifier = Modifier.testTag("hw_vol_down")
                                ) {
                                    Icon(
                                        Icons.Rounded.VolumeDown,
                                        contentDescription = stringResource(R.string.cd_volume_down),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onHardwareKey("KEYCODE_BACK") },
                                    modifier = Modifier.testTag("hw_back")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_nav_back),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onHardwareKey("KEYCODE_HOME") },
                                    modifier = Modifier.testTag("hw_home")
                                ) {
                                    Icon(
                                        Icons.Rounded.Home,
                                        contentDescription = stringResource(R.string.cd_nav_home),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onHardwareKey("KEYCODE_APP_SWITCH") },
                                    modifier = Modifier.testTag("hw_recents")
                                ) {
                                    Icon(
                                        Icons.Rounded.Square,
                                        contentDescription = stringResource(R.string.cd_nav_recents),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Animated drag-and-drop highlight overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = viewportState.isDragHovering,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xCC0B0F14), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                            drawRoundRect(
                                color = EmeraldAccent,
                                style = Stroke(
                                    width = 4f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))
                                )
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = EmeraldAccent,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_drop_active),
                                style = MaterialTheme.typography.titleLarge,
                                color = EmeraldAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceFrameBezel(
    viewportState: EmulatorViewportState,
    activeApk: ApkRecordEntity?,
    importState: ImportState,
    onImportApkClick: () -> Unit,
    onBrowseAppsClick: () -> Unit,
    onClearError: () -> Unit,
    onLaunchInstalled: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onCopyAdbInstall: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val outerCorner = RoundedCornerShape((viewportState.preset.cornerDp + 6).dp)
    val screenCorner = RoundedCornerShape(viewportState.preset.cornerDp.dp)
    val screenBg = if (viewportState.previewDarkTheme) Color(0xFF0E141B) else Color(0xFFF6F8FB)
    val screenFg = if (viewportState.previewDarkTheme) Color(0xFFE6EDF3) else Color(0xFF0F172A)
    val screenMuted = if (viewportState.previewDarkTheme) Color(0xFF8B949E) else Color(0xFF475569)
    val cardBg = if (viewportState.previewDarkTheme) Color(0xFF17202B) else Color(0xFFFFFFFF)
    val cardBorder = if (viewportState.previewDarkTheme) Color(0xFF283444) else Color(0xFFCBD5E1)
    val currentClock = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    Box(
        modifier = modifier
            .clip(outerCorner)
            .background(BezelBody)
            .border(2.dp, BezelRim, outerCorner)
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(screenCorner)
                .background(screenBg)
                .border(1.dp, if (viewportState.previewDarkTheme) Color(0xFF1F2A37) else Color(0xFFCBD5E1), screenCorner)
        ) {
            // Safe area overlay (status bar + gesture bar zones)
            if (viewportState.showSafeArea) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(SafeAreaFill)
                        .align(Alignment.TopCenter)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(SafeAreaFill)
                        .align(Alignment.BottomCenter)
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Simulated Device Status Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = currentClock,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = screenFg
                    )
                    // Camera punch-hole cutout
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = viewportState.simulatedNetwork,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            color = screenMuted
                        )
                        Icon(
                            Icons.Rounded.SignalCellularAlt,
                            contentDescription = null,
                            tint = screenFg,
                            modifier = Modifier.size(12.dp)
                        )
                        Icon(
                            Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = screenFg,
                            modifier = Modifier.size(12.dp)
                        )
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = EmeraldAccent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                // Device Screen Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (importState) {
                        is ImportState.Parsing -> {
                            Spacer(Modifier.height(24.dp))
                            CircularProgressIndicator(
                                color = EmeraldAccent,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = importState.label,
                                color = screenFg,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        is ImportState.Error -> {
                            Surface(
                                color = Color(0xFF3B1214),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFFF85149), RoundedCornerShape(12.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "APK Parse Error",
                                        color = Color(0xFFFF7B72),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = importState.message,
                                        color = Color(0xFFE6EDF3),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    OutlinedButton(onClick = onClearError) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }

                        ImportState.Idle -> {
                            if (activeApk == null) {
                                EmptyViewportContent(
                                    screenFg = screenFg,
                                    screenMuted = screenMuted,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    onImportApkClick = onImportApkClick,
                                    onBrowseAppsClick = onBrowseAppsClick
                                )
                            } else {
                                LoadedApkViewportContent(
                                    apk = activeApk,
                                    viewportState = viewportState,
                                    screenFg = screenFg,
                                    screenMuted = screenMuted,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    onImportApkClick = onImportApkClick,
                                    onLaunchInstalled = onLaunchInstalled,
                                    onOpenAppInfo = onOpenAppInfo,
                                    onCopyAdbInstall = onCopyAdbInstall
                                )
                            }
                        }
                    }
                }

                // Gesture navigation pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(screenMuted.copy(alpha = 0.55f))
                    )
                }
            }

            // 8dp Baseline Grid Overlay
            if (viewportState.showGrid) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 16.dp.toPx()
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(GridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(GridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                }
            }

            // Layout Bounds Debug Overlay
            if (viewportState.showLayoutBounds) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    drawRect(
                        color = BoundsLineColor,
                        style = Stroke(width = 2f)
                    )
                    drawRect(
                        color = BoundsLineColor,
                        topLeft = Offset(0f, size.height * 0.22f),
                        size = size.copy(height = size.height * 0.42f),
                        style = Stroke(width = 1.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyViewportContent(
    screenFg: Color,
    screenMuted: Color,
    cardBg: Color,
    cardBorder: Color,
    onImportApkClick: () -> Unit,
    onBrowseAppsClick: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_viewport_hero_1798631520066)
    } else {
        null
    }

    AsyncImage(
        model = R.drawable.img_viewport_hero_1798631520066,
        contentDescription = stringResource(R.string.cd_viewport_hero),
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
    )

    Text(
        text = "Drop an APK or ISO",
        style = MaterialTheme.typography.headlineSmall,
        color = screenFg,
        textAlign = TextAlign.Center
    )
    Text(
        text = stringResource(R.string.action_drop_apk_hint),
        style = MaterialTheme.typography.bodySmall,
        color = screenMuted,
        textAlign = TextAlign.Center
    )

    Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 280.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onImportApkClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldAccent,
                contentColor = Color(0xFF042116)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("viewport_import_apk_btn")
        ) {
            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Import APK / ISO")
        }
        OutlinedButton(
            onClick = onBrowseAppsClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("viewport_browse_apps_btn")
        ) {
            Text("Open VM Manager", color = screenFg)
        }
    }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                Icons.Rounded.Info,
                contentDescription = null,
                tint = Color(0xFF58A6FF),
                modifier = Modifier.size(16.dp).padding(top = 2.dp)
            )
            Text(
                text = stringResource(R.string.sandbox_notice_body),
                style = MaterialTheme.typography.labelSmall,
                color = screenMuted
            )
        }
    }
}

@Composable
private fun LoadedApkViewportContent(
    apk: ApkRecordEntity,
    viewportState: EmulatorViewportState,
    screenFg: Color,
    screenMuted: Color,
    cardBg: Color,
    cardBorder: Color,
    onImportApkClick: () -> Unit,
    onLaunchInstalled: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onCopyAdbInstall: (String) -> Unit
) {
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ApkIconThumbnail(iconPath = apk.iconPath, size = 48.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = apk.appLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = screenFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = apk.packageName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = screenMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MonoBadge(
                        text = "v${apk.versionName} (${apk.versionCode})",
                        contentColor = EmeraldAccent,
                        containerColor = Color(0xFF143C2E),
                        borderColor = EmeraldAccent.copy(alpha = 0.4f)
                    )
                    MonoBadge(text = if (apk.isInstalled) "INSTALLED" else "ARCHIVE")
                }
            }
        }
    }

    // Quick real telemetry metric row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ViewportStatTile("SDK", "${apk.minSdk}→${apk.targetSdk}", cardBg, cardBorder, screenFg, screenMuted, Modifier.weight(1f))
        ViewportStatTile("SIZE", ApkInspector.formatBytes(apk.fileSizeBytes), cardBg, cardBorder, screenFg, screenMuted, Modifier.weight(1f))
        ViewportStatTile("DEX", "${apk.dexCount}", cardBg, cardBorder, screenFg, screenMuted, Modifier.weight(1f))
    }

    // Primary real actions
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (apk.isInstalled) {
            Button(
                onClick = { onLaunchInstalled(apk.packageName) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldAccent,
                    contentColor = Color(0xFF042116)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("viewport_launch_installed_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_launch_app))
            }
        } else {
            Button(
                onClick = { onCopyAdbInstall(apk.fileName) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldAccent,
                    contentColor = Color(0xFF042116)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("viewport_copy_adb_btn")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_copy_adb_install))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (apk.isInstalled) {
                OutlinedButton(
                    onClick = { onOpenAppInfo(apk.packageName) },
                    modifier = Modifier.weight(1f).testTag("viewport_app_info_btn")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(15.dp), tint = screenFg)
                    Spacer(Modifier.width(4.dp))
                    Text("App Info", color = screenFg, maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onImportApkClick,
                modifier = Modifier.weight(1f).testTag("viewport_replace_apk_btn")
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp), tint = screenFg)
                Spacer(Modifier.width(4.dp))
                Text("Load APK", color = screenFg, maxLines = 1)
            }
        }
    }

    // Native ABIs & Permission summary
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "BINARY & MANIFEST SNAPSHOT",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = screenMuted
            )
            Text(
                text = "ABIs: ${apk.soAbis.ifEmpty { listOf("Pure DEX / No .so") }.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = screenFg
            )
            Text(
                text = "${apk.activities.size} activities • ${apk.services.size} services • ${apk.permissions.size} permissions",
                style = MaterialTheme.typography.bodySmall,
                color = screenMuted
            )
            Text(
                text = "Signer: ${apk.signerSummary}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = Color(0xFF58A6FF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    viewportState.lastKeyEvent?.let { key ->
        MonoBadge(
            text = "Last key event: $key",
            containerColor = Color(0xFF122C4A),
            contentColor = Color(0xFF58A6FF),
            borderColor = Color(0xFF58A6FF).copy(alpha = 0.4f)
        )
    }
}

@Composable
private fun ViewportStatTile(
    label: String,
    value: String,
    cardBg: Color,
    cardBorder: Color,
    screenFg: Color,
    screenMuted: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, cardBorder, RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                color = screenMuted
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = screenFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
