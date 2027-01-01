package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.apk.ApkInspector
import com.example.data.db.IsoImageEntity
import com.example.data.db.VmProfileEntity
import com.example.data.iso.QemuScriptBuilder
import com.example.ui.components.MonoBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.launchInstalledPackage
import com.example.ui.theme.JetBrainsMonoFontFamily

private enum class HostPlatformTab(val label: String, val ext: String) {
    TERMUX("Termux", "sh"),
    LINUX("Linux KVM", "sh"),
    WINDOWS("Windows WHPX", "ps1"),
    MACOS("macOS", "sh")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VmManagerPane(
    isoImages: List<IsoImageEntity>,
    vmProfiles: List<VmProfileEntity>,
    selectedVmId: Int?,
    activeIso: IsoImageEntity?,
    onImportIsoClick: () -> Unit,
    onIsoDropped: (Uri) -> Unit,
    onSelectVm: (Int) -> Unit,
    onSaveVm: (VmProfileEntity) -> Unit,
    onDeleteVm: (Int) -> Unit,
    onDeleteIso: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isDropHovering by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var hostPlatform by remember { mutableStateOf(HostPlatformTab.TERMUX) }
    var termuxUseX11 by remember { mutableStateOf(false) }

    val selectedVm = remember(vmProfiles, selectedVmId) {
        vmProfiles.firstOrNull { it.id == selectedVmId } ?: vmProfiles.firstOrNull()
    }
    val attachedIso = remember(selectedVm, isoImages, activeIso) {
        if (selectedVm?.attachedIsoId != null) {
            isoImages.firstOrNull { it.id == selectedVm.attachedIsoId } ?: activeIso
        } else {
            activeIso
        }
    }

    val dropTarget = remember(onIsoDropped) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                isDropHovering = true
            }

            override fun onExited(event: DragAndDropEvent) {
                isDropHovering = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                isDropHovering = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDropHovering = false
                val clip = event.toAndroidDragEvent().clipData ?: return false
                for (i in 0 until clip.itemCount) {
                    val uri = clip.getItemAt(i).uri
                    if (uri != null) {
                        onIsoDropped(uri)
                        return true
                    }
                }
                return false
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .dragAndDropTarget(
                shouldStartDragAndDrop = { true },
                target = dropTarget
            ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ISO Import Drop Card
        item {
            Surface(
                color = if (isDropHovering) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isDropHovering) 2.dp else 1.dp,
                        color = if (isDropHovering) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.DiscFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isDropHovering) "Release to parse ISO image"
                                else "Virtual Machine & ISO Manager",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Import Windows 11, Linux, or Android-x86 .iso files to inspect boot headers and generate QEMU launch scripts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onImportIsoClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vm_import_iso_btn")
                        ) {
                            Icon(Icons.Rounded.DiscFull, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import ISO")
                        }
                        OutlinedButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vm_create_profile_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New VM")
                        }
                    }
                }
            }
        }

        // Honest Android Sandbox / Hypervisor Notice
        item {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                        RoundedCornerShape(10.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Text(
                        text = stringResource(R.string.vm_sandbox_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // VM Profiles Section
        item {
            Text(
                text = "VIRTUAL MACHINES (${vmProfiles.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (vmProfiles.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "No VM profiles configured yet",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Import a Windows 11 / Linux .iso above or tap New VM to configure vCPU, RAM, disk, and TPM 2.0.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(vmProfiles, key = { "vm_${it.id}" }) { vm ->
                val isSelected = selectedVm?.id == vm.id
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectVm(vm.id) }
                        .testTag("vm_profile_card_${vm.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = vm.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = vm.attachedIsoName ?: "No ISO attached",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                MonoBadge(text = "${vm.cpuCores} vCPU")
                                MonoBadge(text = "${vm.ramGb} GB")
                                MonoBadge(text = "${vm.diskGb} GB")
                                if (vm.tpmEnabled) {
                                    MonoBadge(
                                        text = "TPM 2.0",
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { onDeleteVm(vm.id) },
                            modifier = Modifier.testTag("delete_vm_${vm.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete VM profile",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Selected VM Readiness Checklist + Real QEMU Script Export
        if (selectedVm != null) {
            item {
                val checks = remember(selectedVm, attachedIso) {
                    QemuScriptBuilder.buildReadinessChecks(selectedVm, attachedIso)
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "BOOT READINESS • ${selectedVm.name.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        checks.forEach { (title, ok, detail) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = detail,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                val script = remember(selectedVm, attachedIso, hostPlatform, termuxUseX11) {
                    when (hostPlatform) {
                        HostPlatformTab.TERMUX -> QemuScriptBuilder.buildTermuxScript(
                            selectedVm,
                            attachedIso,
                            useX11 = termuxUseX11
                        )
                        HostPlatformTab.LINUX -> QemuScriptBuilder.buildLinuxKvmScript(selectedVm, attachedIso)
                        HostPlatformTab.WINDOWS -> QemuScriptBuilder.buildWindowsPowerShellScript(selectedVm, attachedIso)
                        HostPlatformTab.MACOS -> QemuScriptBuilder.buildMacOsScript(selectedVm, attachedIso)
                    }
                }
                val termuxPackages = remember(selectedVm, termuxUseX11) {
                    QemuScriptBuilder.getTermuxPackages(selectedVm, termuxUseX11)
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (hostPlatform == HostPlatformTab.TERMUX) {
                                    "Termux QEMU Auto-Setup Script"
                                } else {
                                    "Desktop QEMU Launch Script"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HostPlatformTab.entries.forEach { plat ->
                                FilterChip(
                                    selected = hostPlatform == plat,
                                    onClick = { hostPlatform = plat },
                                    label = { Text(plat.label) },
                                    modifier = Modifier.testTag("vm_script_tab_${plat.name.lowercase()}")
                                )
                            }
                        }

                        if (hostPlatform == HostPlatformTab.TERMUX) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (termuxUseX11) "Display: Termux:X11 (GUI)" else "Display: VNC (:0 / 127.0.0.1:5900)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("X11", style = MaterialTheme.typography.labelSmall)
                                    Switch(
                                        checked = termuxUseX11,
                                        onCheckedChange = { termuxUseX11 = it },
                                        modifier = Modifier.testTag("termux_x11_switch")
                                    )
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "INCLUDED TERMUX PACKAGES (${termuxPackages.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    termuxPackages.forEach { (pkg, desc) ->
                                        Text(
                                            text = "• $pkg — $desc",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = script,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            )
                        }

                        if (hostPlatform == HostPlatformTab.TERMUX) {
                            Button(
                                onClick = {
                                    copyToClipboard(context, "DroidDock Termux Script", script)
                                    val launched = launchInstalledPackage(context, "com.termux")
                                    if (launched) {
                                        onNotify("Script copied! Paste into Termux and press Enter.")
                                    } else {
                                        onNotify("Script copied! Install Termux, paste it, and press Enter.")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vm_open_termux_btn")
                            ) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Copy & Open Termux")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(context, "QEMU Launch Script", script)
                                    onNotify("Copied ${hostPlatform.label} script")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vm_copy_script_btn")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Script")
                            }
                            OutlinedButton(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_SUBJECT,
                                            "${selectedVm.name} (${hostPlatform.label}).${hostPlatform.ext}"
                                        )
                                        putExtra(Intent.EXTRA_TEXT, script)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share VM Launch Script"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vm_share_script_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share .${hostPlatform.ext}")
                            }
                        }
                    }
                }
            }
        }

        // Imported ISO Volume Inspector History
        if (isoImages.isNotEmpty()) {
            item {
                Text(
                    text = "INSPECTED ISO IMAGES (${isoImages.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(isoImages, key = { "iso_${it.id}" }) { iso ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = iso.volumeId,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = iso.fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDeleteIso(iso.id) },
                                modifier = Modifier.testTag("delete_iso_${iso.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove ISO record",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MonoBadge(text = iso.detectedOs, contentColor = MaterialTheme.colorScheme.primary)
                            MonoBadge(text = iso.detectedArch)
                            MonoBadge(text = ApkInspector.formatBytes(iso.fileSizeBytes))
                            if (iso.hasElToritoBoot) MonoBadge(text = "EL TORITO BOOT")
                            if (iso.hasUdf) MonoBadge(text = "UDF")
                            if (iso.hasIso9660) MonoBadge(text = "ISO-9660")
                        }
                        Text(
                            text = "Boot: ${iso.recommendedBootMode} • ${iso.sectorCount} sectors (${iso.blockSizeBytes}B)",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Header SHA-256: ${iso.headerSha256.take(24)}…",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateVmProfileDialog(
            isoImages = isoImages,
            onDismiss = { showCreateDialog = false },
            onSave = { profile ->
                onSaveVm(profile)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateVmProfileDialog(
    isoImages: List<IsoImageEntity>,
    onDismiss: () -> Unit,
    onSave: (VmProfileEntity) -> Unit
) {
    var name by remember { mutableStateOf("Windows 11 Pro x64") }
    var osFamily by remember { mutableStateOf("Windows 11") }
    var arch by remember { mutableStateOf("x86_64") }
    var cpuCores by remember { mutableFloatStateOf(4f) }
    var ramGb by remember { mutableFloatStateOf(8f) }
    var diskGb by remember { mutableFloatStateOf(80f) }
    var bootMode by remember { mutableStateOf("UEFI + TPM 2.0") }
    var networkMode by remember { mutableStateOf("NAT") }
    var tpmEnabled by remember { mutableStateOf(true) }
    var secureBootEnabled by remember { mutableStateOf(true) }
    var attachedIso by remember { mutableStateOf(isoImages.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Virtual Machine") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("VM Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Guest OS Preset", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Windows 11", "Linux", "Android-x86", "Custom ISO").forEach { os ->
                        FilterChip(
                            selected = osFamily == os,
                            onClick = {
                                osFamily = os
                                if (os == "Windows 11") {
                                    tpmEnabled = true
                                    secureBootEnabled = true
                                    bootMode = "UEFI + TPM 2.0"
                                    ramGb = 8f
                                    diskGb = 80f
                                } else {
                                    tpmEnabled = false
                                    bootMode = "UEFI"
                                }
                            },
                            label = { Text(os) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("x86_64", "arm64-v8a").forEach { candidate ->
                        FilterChip(
                            selected = arch == candidate,
                            onClick = { arch = candidate },
                            label = { Text(candidate) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("vCPU: ${cpuCores.toInt()} cores", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Slider(
                    value = cpuCores,
                    onValueChange = { cpuCores = it },
                    valueRange = 1f..16f,
                    steps = 14
                )
                Text("RAM: ${ramGb.toInt()} GB", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = ramGb,
                    onValueChange = { ramGb = it },
                    valueRange = 2f..32f,
                    steps = 14
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Disk (qcow2): ${diskGb.toInt()} GB", style = MaterialTheme.typography.bodySmall)
                }
                Slider(
                    value = diskGb,
                    onValueChange = { diskGb = it },
                    valueRange = 16f..256f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("TPM 2.0 (swtpm)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = tpmEnabled, onCheckedChange = { tpmEnabled = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("UEFI Secure Boot", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = secureBootEnabled, onCheckedChange = { secureBootEnabled = it })
                }
                if (isoImages.isNotEmpty()) {
                    Text("Attach ISO Image", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        isoImages.forEach { iso ->
                            FilterChip(
                                selected = attachedIso?.id == iso.id,
                                onClick = { attachedIso = iso },
                                label = { Text(iso.volumeId, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        VmProfileEntity(
                            name = name.trim().ifBlank { "$osFamily VM" },
                            osFamily = osFamily,
                            architecture = arch,
                            cpuCores = cpuCores.toInt(),
                            ramGb = ramGb.toInt(),
                            diskGb = diskGb.toInt(),
                            bootMode = bootMode,
                            networkMode = networkMode,
                            displayRes = "1920x1080",
                            acceleration = "KVM",
                            attachedIsoId = attachedIso?.id,
                            attachedIsoName = attachedIso?.fileName,
                            tpmEnabled = tpmEnabled,
                            secureBootEnabled = secureBootEnabled
                        )
                    )
                },
                modifier = Modifier.testTag("vm_dialog_save_btn")
            ) {
                Text("Create VM")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
