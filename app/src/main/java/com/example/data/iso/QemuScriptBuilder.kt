package com.example.data.iso

import com.example.data.db.IsoImageEntity
import com.example.data.db.VmProfileEntity

/**
 * Generates real, runnable Termux (Android) and desktop QEMU/KVM/WHPX/HVF launch scripts
 * configured with the user's VM profile and imported ISO image.
 */
object QemuScriptBuilder {

    /**
     * Generates a complete, self-contained Termux bash script that:
     * 1. Requests storage access (`termux-setup-storage`) if needed
     * 2. Updates Termux and installs every required QEMU + UEFI package
     * 3. Locates the imported ISO file automatically inside Android storage
     * 4. Resolves the installed OVMF/EDK2 UEFI firmware path dynamically
     * 5. Creates the virtual qcow2 disk if missing
     * 6. Launches QEMU with safe TCG multi-threaded emulation (`-cpu max`) over VNC (:0) or Termux-X11
     */
    fun buildTermuxScript(
        vm: VmProfileEntity,
        iso: IsoImageEntity?,
        useX11: Boolean = false
    ): String {
        val isoFile = iso?.fileName ?: vm.attachedIsoName ?: "Win11_x64.iso"
        val slug = safeSlug(vm.name)
        val diskFile = "${slug}.qcow2"
        val isArm = vm.architecture == "arm64-v8a"
        val qemuBin = if (isArm) "qemu-system-aarch64" else "qemu-system-x86_64"
        val qemuPkg = if (isArm) {
            if (useX11) "qemu-system-aarch64" else "qemu-system-aarch64-headless"
        } else {
            if (useX11) "qemu-system-x86-64" else "qemu-system-x86-64-headless"
        }
        val machine = if (isArm) "virt" else "q35"
        val cpuModel = if (isArm) "cortex-a72" else "max"
        val firmwareGlob = if (isArm) "edk2-aarch64-code.fd" else "edk2-x86_64-code.fd"
        val ramMb = (vm.ramGb * 1024).coerceAtLeast(1024)
        val isWin11 = vm.osFamily.contains("Windows 11", ignoreCase = true)

        val lines = mutableListOf<String>()
        lines += "#!/data/data/com.termux/files/usr/bin/bash"
        lines += "# DroidDock Termux VM Script: ${vm.name} (${vm.osFamily})"
        lines += "# ISO: $isoFile | ${vm.cpuCores} vCPU | ${vm.ramGb} GB RAM | ${vm.diskGb} GB qcow2"
        if (isWin11) {
            lines += "# NOTE: Termux does not ship swtpm (TPM 2.0) natively."
            lines += "# Standard Win11 ISOs may require Shift+F10 -> regedit bypass or a no-TPM ISO."
        }
        lines += "set -e"
        lines += ""
        lines += "echo \"==> [1/6] Setting up Termux storage access...\""
        lines += "if [ ! -d \"\$HOME/storage/shared\" ]; then"
        lines += "  termux-setup-storage || true"
        lines += "  sleep 2"
        lines += "fi"
        lines += ""
        lines += "echo \"==> [2/6] Updating packages and installing QEMU dependencies...\""
        lines += "pkg update -y && pkg upgrade -y"
        if (useX11) {
            lines += "pkg install -y x11-repo"
            lines += "pkg install -y qemu-utils $qemuPkg termux-x11-nightly findutils wget coreutils"
        } else {
            lines += "pkg install -y qemu-utils $qemuPkg findutils wget coreutils"
        }
        lines += "# Install UEFI firmware (package name varies across Termux mirrors)"
        lines += "pkg install -y edk2-ovmf || pkg install -y ovmf || true"
        lines += ""
        lines += "echo \"==> [3/6] Preparing VM workspace...\""
        lines += "WORKDIR=\"\$HOME/droiddock_vms/$slug\""
        lines += "mkdir -p \"\$WORKDIR\" && cd \"\$WORKDIR\""
        lines += ""
        lines += "ISO_NAME=\"$isoFile\""
        lines += "ISO_PATH=\"\""
        lines += "for candidate in \\"
        lines += "  \"\$WORKDIR/\$ISO_NAME\" \\"
        lines += "  \"\$HOME/storage/downloads/\$ISO_NAME\" \\"
        lines += "  \"\$HOME/storage/shared/Download/\$ISO_NAME\" \\"
        lines += "  \"\$HOME/storage/shared/\$ISO_NAME\"; do"
        lines += "  if [ -f \"\$candidate\" ]; then ISO_PATH=\"\$candidate\"; break; fi"
        lines += "done"
        lines += "if [ -z \"\$ISO_PATH\" ]; then"
        lines += "  ISO_PATH=\$(find \"\$HOME/storage/shared\" -maxdepth 3 -iname \"\$ISO_NAME\" 2>/dev/null | head -n 1 || true)"
        lines += "fi"
        lines += "if [ -z \"\$ISO_PATH\" ] || [ ! -f \"\$ISO_PATH\" ]; then"
        lines += "  echo \"[ERROR] Could not find '\$ISO_NAME' in shared storage.\""
        lines += "  echo \"Copy '\$ISO_NAME' into /sdcard/Download/ or \$WORKDIR and re-run.\""
        lines += "  exit 1"
        lines += "fi"
        lines += "echo \"Found ISO: \$ISO_PATH\""
        lines += ""
        lines += "echo \"==> [4/6] Locating UEFI firmware...\""
        lines += "OVMF_CODE=\$(find \"\$PREFIX/share\" -type f \\( -name \"$firmwareGlob\" -o -name \"OVMF_CODE*.fd\" \\) 2>/dev/null | head -n 1 || true)"
        lines += "if [ -n \"\$OVMF_CODE\" ]; then"
        lines += "  echo \"UEFI firmware: \$OVMF_CODE\""
        lines += "else"
        lines += "  echo \"[WARN] UEFI firmware not found; falling back to legacy BIOS boot.\""
        lines += "fi"
        lines += ""
        lines += "echo \"==> [5/6] Creating virtual hard disk (${vm.diskGb}G qcow2)...\""
        lines += "DISK=\"\$WORKDIR/$diskFile\""
        lines += "[ -f \"\$DISK\" ] || qemu-img create -f qcow2 \"\$DISK\" ${vm.diskGb}G"
        lines += ""
        lines += "echo \"==> [6/6] Launching $qemuBin...\""
        if (useX11) {
            lines += "export DISPLAY=:0"
            lines += "echo \"Open Termux:X11 app to view the VM display.\""
        } else {
            lines += "echo \"VNC server listening on 127.0.0.1:5900\""
            lines += "echo \"Open AVNC or bVNC and connect to: 127.0.0.1:5900\""
        }

        val args = mutableListOf(
            qemuBin,
            "-machine $machine",
            "-cpu $cpuModel",
            "-smp ${vm.cpuCores}",
            "-m $ramMb",
            "-accel tcg,thread=multi",
            "-drive file=\"\$DISK\",format=qcow2,if=${if (isArm) "virtio" else "ide"}",
            "-cdrom \"\$ISO_PATH\"",
            "-boot order=dc,menu=on",
            "-net nic,model=${if (isArm) "virtio-net-pci" else "e1000"}",
            "-net user",
            "-usb -device usb-tablet",
            "-vga ${if (isArm) "ramfb" else "std"}"
        )
        if (useX11) {
            args += "-display gtk"
        } else {
            args += "-vnc 127.0.0.1:0"
        }

        lines += "if [ -n \"\$OVMF_CODE\" ]; then"
        lines += "  ${args.joinToString(" \\\n    ")} \\"
        lines += "    -drive if=pflash,format=raw,readonly=on,file=\"\$OVMF_CODE\""
        lines += "else"
        lines += "  ${args.joinToString(" \\\n    ")}"
        lines += "fi"
        return lines.joinToString("\n")
    }

    fun getTermuxPackages(vm: VmProfileEntity, useX11: Boolean): List<Pair<String, String>> {
        val isArm = vm.architecture == "arm64-v8a"
        val qemuPkg = if (isArm) {
            if (useX11) "qemu-system-aarch64" else "qemu-system-aarch64-headless"
        } else {
            if (useX11) "qemu-system-x86-64" else "qemu-system-x86-64-headless"
        }
        val list = mutableListOf(
            "qemu-utils" to "Creates & manages qcow2 virtual disks",
            qemuPkg to "Full ${vm.architecture} emulator engine",
            "edk2-ovmf / ovmf" to "UEFI boot firmware for modern OS ISOs",
            "findutils" to "Locates ISO & UEFI firmware paths automatically",
            "wget / coreutils" to "File & workspace utilities"
        )
        if (useX11) {
            list += "x11-repo" to "Enables Termux graphical X11 repository"
            list += "termux-x11-nightly" to "Native Android X11 display bridge"
        }
        return list
    }

    fun buildLinuxKvmScript(vm: VmProfileEntity, iso: IsoImageEntity?): String {
        val isoFile = iso?.fileName ?: vm.attachedIsoName ?: "Win11_x64.iso"
        val diskFile = "${safeSlug(vm.name)}.qcow2"
        val qemuBin = if (vm.architecture == "arm64-v8a") "qemu-system-aarch64" else "qemu-system-x86_64"
        val lines = mutableListOf<String>()
        lines += "#!/usr/bin/env bash"
        lines += "# DroidDock VM Profile: ${vm.name} (${vm.osFamily})"
        lines += "# Requires: qemu-system, ovmf${if (vm.tpmEnabled) ", swtpm" else ""}"
        lines += "set -e"
        lines += ""
        lines += "[ -f \"$diskFile\" ] || qemu-img create -f qcow2 \"$diskFile\" ${vm.diskGb}G"
        lines += ""
        if (vm.tpmEnabled) {
            lines += "mkdir -p ./tpm_${safeSlug(vm.name)}"
            lines += "swtpm socket --tpmstate dir=./tpm_${safeSlug(vm.name)} \\"
            lines += "  --ctrl type=unixio,path=./tpm_${safeSlug(vm.name)}/swtpm-sock \\"
            lines += "  --tpm2 --daemon"
            lines += ""
        }
        val accelFlag = if (vm.acceleration == "TCG") "-accel tcg -cpu max" else "-enable-kvm -cpu host"
        val netFlag = when (vm.networkMode) {
            "Bridged" -> "-nic bridge,br=virbr0,model=virtio-net-pci"
            "Host-Only" -> "-nic user,restrict=on,model=virtio-net-pci"
            else -> "-nic user,model=virtio-net-pci"
        }
        val machine = if (vm.architecture == "arm64-v8a") "virt" else "q35"
        val args = mutableListOf(
            qemuBin,
            accelFlag,
            "-machine $machine",
            "-smp ${vm.cpuCores}",
            "-m ${vm.ramGb}G",
            "-drive file=\"$diskFile\",if=virtio,format=qcow2",
            "-cdrom \"$isoFile\"",
            "-boot order=dc,menu=on",
            netFlag,
            "-vga virtio",
            "-display gtk,gl=on",
            "-usb -device usb-tablet"
        )
        if (vm.bootMode.contains("UEFI", ignoreCase = true)) {
            val ovmf = if (vm.secureBootEnabled) {
                "/usr/share/OVMF/OVMF_CODE_4M.secboot.fd"
            } else {
                "/usr/share/OVMF/OVMF_CODE_4M.fd"
            }
            args += "-drive if=pflash,format=raw,readonly=on,file=$ovmf"
        }
        if (vm.tpmEnabled) {
            args += "-chardev socket,id=chrtpm,path=./tpm_${safeSlug(vm.name)}/swtpm-sock"
            args += "-tpmdev emulator,id=tpm0,chardev=chrtpm"
            args += "-device tpm-tis,tpmdev=tpm0"
        }
        lines += args.joinToString(" \\\n  ")
        return lines.joinToString("\n")
    }

    fun buildWindowsPowerShellScript(vm: VmProfileEntity, iso: IsoImageEntity?): String {
        val isoFile = iso?.fileName ?: vm.attachedIsoName ?: "Win11_x64.iso"
        val diskFile = "${safeSlug(vm.name)}.qcow2"
        val lines = mutableListOf<String>()
        lines += "# DroidDock VM Profile: ${vm.name} (Windows WHPX)"
        lines += "if (!(Test-Path \"$diskFile\")) {"
        lines += "  qemu-img create -f qcow2 \"$diskFile\" ${vm.diskGb}G"
        lines += "}"
        lines += "qemu-system-x86_64 `"
        lines += "  -accel whpx -machine q35 `"
        lines += "  -smp ${vm.cpuCores} -m ${vm.ramGb}G `"
        lines += "  -drive file=\"$diskFile\",if=ide,format=qcow2 `"
        lines += "  -cdrom \"$isoFile\" `"
        lines += "  -boot order=dc,menu=on `"
        lines += "  -netdev user,id=n1 -device e1000,netdev=n1 `"
        lines += "  -device usb-tablet -vga std"
        return lines.joinToString("\n")
    }

    fun buildMacOsScript(vm: VmProfileEntity, iso: IsoImageEntity?): String {
        val isoFile = iso?.fileName ?: vm.attachedIsoName ?: "Win11_x64.iso"
        val diskFile = "${safeSlug(vm.name)}.qcow2"
        val qemuBin = if (vm.architecture == "arm64-v8a") "qemu-system-aarch64" else "qemu-system-x86_64"
        val accel = if (vm.architecture == "arm64-v8a") "hvf" else "tcg"
        val machine = if (vm.architecture == "arm64-v8a") "virt" else "q35"
        return buildString {
            appendLine("#!/usr/bin/env bash")
            appendLine("# DroidDock VM Profile: ${vm.name} (macOS)")
            appendLine("[ -f \"$diskFile\" ] || qemu-img create -f qcow2 \"$diskFile\" ${vm.diskGb}G")
            appendLine("$qemuBin -accel $accel -machine $machine \\")
            appendLine("  -smp ${vm.cpuCores} -m ${vm.ramGb}G \\")
            appendLine("  -drive file=\"$diskFile\",if=virtio,format=qcow2 \\")
            appendLine("  -cdrom \"$isoFile\" -boot order=dc,menu=on \\")
            appendLine("  -nic user,model=virtio-net-pci \\")
            append("  -device ramfb -usb -device usb-tablet")
        }
    }

    fun buildReadinessChecks(vm: VmProfileEntity, iso: IsoImageEntity?): List<Triple<String, Boolean, String>> {
        val checks = mutableListOf<Triple<String, Boolean, String>>()
        checks += Triple(
            "ISO Attached",
            iso != null || !vm.attachedIsoName.isNullOrBlank(),
            iso?.fileName ?: vm.attachedIsoName ?: "Attach a .iso image"
        )
        if (iso != null) {
            checks += Triple(
                "ISO-9660 / UDF Volume",
                iso.hasIso9660 || iso.hasUdf,
                buildString {
                    if (iso.hasIso9660) append("ISO-9660")
                    if (iso.hasIso9660 && iso.hasUdf) append(" + ")
                    if (iso.hasUdf) append("UDF")
                    if (!iso.hasIso9660 && !iso.hasUdf) append("No standard descriptor found")
                }
            )
            checks += Triple(
                "Bootable El Torito / UDF",
                iso.hasElToritoBoot || iso.hasUdf,
                iso.bootSystemId
            )
        }
        val isWin11 = vm.osFamily.contains("Windows 11", ignoreCase = true)
        if (isWin11) {
            checks += Triple(
                "RAM >= 4 GB (Win11 Req)",
                vm.ramGb >= 4,
                "${vm.ramGb} GB allocated"
            )
            checks += Triple(
                "vCPU >= 2 Cores (Win11 Req)",
                vm.cpuCores >= 2,
                "${vm.cpuCores} cores allocated"
            )
            checks += Triple(
                "Disk >= 64 GB (Win11 Req)",
                vm.diskGb >= 64,
                "${vm.diskGb} GB qcow2"
            )
            checks += Triple(
                "Termux TPM 2.0 Note",
                !vm.tpmEnabled,
                if (vm.tpmEnabled) "swtpm not in default Termux repos — use bypass/no-TPM ISO" else "Bypass / no-TPM ready"
            )
        }
        return checks
    }

    private fun safeSlug(value: String): String {
        return value.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "vm_disk" }
    }
}
