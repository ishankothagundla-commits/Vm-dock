# DroidDock

**DroidDock** is a native Android developer workbench (Kotlin + Jetpack Compose + Material 3) for inspecting Android `.apk` archives, parsing OS `.iso` boot descriptors (including Windows 11 and Linux images), managing persistent Virtual Machine profiles, generating ready-to-paste **Termux QEMU** scripts, and streaming live Android **Logcat** output.

## Downloads (v1.0)

> **On Mobile (GitHub App / Browser):** Open your repository → scroll down below the file list (or switch to the **Code** tab) → tap **Releases** → **`DroidDock v1.0`** → tap **Assets** → **`DroidDock-v1.0.apk`**.
> *(If `v1.0` is not listed yet, tap the **Actions** tab → **Build & Publish Release Asset** to check or run the build.)*

| Platform | Asset | Where to download |
| --- | --- | --- |
| **Android** (7.0+) | `DroidDock-v1.0.apk` | **Releases** → **`v1.0`** → **Assets** → **`DroidDock-v1.0.apk`** |
| **Apple / iPhone** | Not available | DroidDock is a native Android app (Kotlin/Jetpack Compose, Termux, APK tools, Logcat). iOS requires a separate Xcode/macOS project; use **UTM** on iPhone/iPad. |

The **`DroidDock-v1.0.apk`** release asset is built and attached automatically by `.github/workflows/build-android.yml` on push to `main` / `master` or any `v*` tag. (You can also download the APK manually from AI Studio's settings menu and attach it under **Releases → Edit → Assets**.)

## Key Features

### 1. Virtual Machine & ISO Manager (`VMs`)
- **Opens directly into the full-screen VM workspace** with no mobile phone bezel blocking the view.
- **Drag-and-Drop & File Picker ISO Import** using Android Storage Access Framework (zero broad storage permissions required).
- **Streaming ISO-9660 / UDF / El Torito Parser** (`IsoInspector.kt`) reads only the leading descriptor sectors (~256 KB) so multi-GB Windows 11 or Linux `.iso` files are parsed instantaneously without loading gigabytes into RAM.
- Extracts Volume ID, System ID, Publisher, Application ID, file size, sector count, block size, ISO-9660/UDF/El Torito boot flags, detected OS & architecture, recommended boot mode, and a SHA-256 fingerprint of the boot header.
- **Persistent VM Profiles** (Room database): configure VM name, OS preset (`Windows 11`, `Linux`, `Android-x86`, `Custom ISO`), architecture (`x86_64`, `arm64-v8a`), vCPU cores, RAM, `qcow2` disk size, boot mode, TPM 2.0, Secure Boot, and attached ISO image.
- **Boot Readiness Checklist**: checks ISO descriptor validity, El Torito/UDF bootability, and Windows 11 minimum requirements (RAM >= 4 GB, vCPU >= 2, Disk >= 64 GB).
- **Self-Contained Termux QEMU Script Generator** (`QemuScriptBuilder.kt`):
  - Automatically copied to the clipboard when an ISO is imported.
  - One-tap **Copy & Open Termux** button (launches `com.termux` if installed).
  - Installs all required Termux packages automatically: `qemu-utils`, `qemu-system-x86-64-headless` (or `aarch64`), `edk2-ovmf` / `ovmf`, `findutils`, `wget`, `coreutils`, plus `x11-repo` & `termux-x11-nightly` when **X11** mode is toggled on.
  - Automatically locates the imported `.iso` in Android shared storage (`~/storage/downloads/`, `~/storage/shared/Download/`, etc.) and dynamically resolves the installed UEFI firmware path (`$PREFIX/share/...`).
  - Supports **VNC** (`127.0.0.1:5900` via AVNC/bVNC) and **Termux:X11** display modes.
  - Also generates desktop QEMU launch scripts for **Linux KVM**, **Windows WHPX**, and **macOS**.

### 2. Real-Time Logcat Viewer (`Logcat`)
- Streams this app process's live Android `logcat -v threadtime` output in a `JetBrains Mono` terminal view.
- Severity filter chips (`V`, `D`, `I`, `W`, `E`) with live entry counts, keyword & **regex** search, saved filter presets (Room), pause/resume, auto-scroll lock, line wrap toggle, clear buffer, share/export logs, entry detail bottom sheet, and a real `Log.v/d/i/w/e` test log emitter.

### 3. APK Inspector & Library (`APKs` / `Inspect`)
- Drag-and-drop or pick `.apk` archives via SAF to inspect with `PackageManager.getPackageArchiveInfo()` and `ZipFile`.
- Extracts real app icon thumbnails, package name, version info, `minSdk` / `targetSdk`, DEX count, native `.so` ABIs, signer SHA-256 fingerprint, full archive SHA-256, declared permissions, activities, services, receivers, providers, and ZIP entries.
- Scans launchable apps installed on the device via `<queries>` (no `QUERY_ALL_PACKAGES` permission).
- Copies one-tap `adb` commands for installing APKs and streaming full-device logs on desktop.

### 4. Adaptive Device Viewport (`Viewport`)
- Interactive device bezel preview with presets (`Pixel 9 Pro`, `Compact Phone`, `Foldable Inner`, `Tablet 10"`), orientation rotation, dark/light preview toggle, 8dp baseline grid overlay, layout bounds overlay, safe-area inset guides, and hardware key buttons that emit real Logcat events.

## Running a Windows 11 ISO in Termux

1. Open **DroidDock** → **VMs** → tap **Import ISO** (or drag and drop your `.iso`).
2. Review the parsed boot headers and VM profile (adjust vCPU/RAM/disk if desired).
3. Tap **Copy & Open Termux** (or **Copy Script**).
4. Paste into **Termux** and press **Enter**.
5. Once QEMU launches in **VNC** mode, open **AVNC** or **bVNC** on Android and connect to `127.0.0.1:5900`.

> **Note on Windows 11 & Android Limitations**: Unprivileged Android apps cannot access hardware virtualization (`/dev/kvm`) or boot x86_64 Windows 11 kernels directly inside the app sandbox. Termux runs QEMU using multi-threaded TCG software emulation (`-accel tcg,thread=multi -cpu max`). Default Termux repositories do not include `swtpm` (TPM 2.0), so standard Windows 11 ISOs may require a no-TPM ISO or the `Shift+F10` → `regedit` bypass during Windows Setup.

## Tech Stack
- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3 (Edge-to-Edge, adaptive `NavigationBar` / `NavigationRail`)
- **Typography**: Locally bundled `Space Grotesk`, `Inter`, and `JetBrains Mono`
- **Persistence**: Room (SQLite via KSP) — stores APK history, ISO metadata, VM profiles, and saved Logcat filters
- **Images**: Coil Compose
- **Build System**: Gradle (Kotlin DSL), `minSdk = 24`, `targetSdk = 37`

## Project Structure
- `app/src/main/java/com/example/MainActivity.kt` — Activity entry point & `ACTION_VIEW` intent router (`.apk` & `.iso`)
- `app/src/main/java/com/example/data/db/` — Room entities, DAOs, database (`v2`), and `WorkbenchRepository`
- `app/src/main/java/com/example/data/apk/ApkInspector.kt` — Real APK parser & launcher app scanner
- `app/src/main/java/com/example/data/iso/IsoInspector.kt` — Streaming ISO-9660/UDF/El Torito parser
- `app/src/main/java/com/example/data/iso/QemuScriptBuilder.kt` — Termux & desktop QEMU script generator
- `app/src/main/java/com/example/data/logcat/LogcatEngine.kt` — Live `logcat` process streamer & parser
- `app/src/main/java/com/example/ui/viewmodel/WorkbenchViewModel.kt` — Shared MVVM state & actions
- `app/src/main/java/com/example/ui/screens/` — `WorkbenchScreen`, `VmManagerPane`, `ViewportPane`, `LogcatPane`, `ApkLibraryPane`, `InspectorPane`
- `app/src/main/java/com/example/ui/theme/` — Material 3 dark/light developer palettes & bundled typography

## Building from Source
1. Open the project in Android Studio or build via Gradle:
   ```bash
   ./gradlew :app:assembleDebug
   ```
2. Install on a device or emulator:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

## Installing the APK from Termux
After downloading `app-debug.apk` to your device's **Download** folder:

### Option A — Standard Android Installer (No Root / No ADB)
```bash
termux-setup-storage
termux-open ~/storage/downloads/app-debug.apk
```

### Option B — Direct Install via Termux Wireless ADB
```bash
pkg install -y android-tools
adb pair localhost:<PAIR_PORT> <PAIR_CODE>
adb connect localhost:<CONNECT_PORT>
adb install -r ~/storage/downloads/app-debug.apk
```

