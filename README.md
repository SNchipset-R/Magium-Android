# Magium for Android — By SNchipset

A modern native Android rebuild of the beloved interactive fiction RPG **Magium** (Books 1, 2, and 3), powered by a fast **Rust** story engine (`magium-core`) and a sleek **Jetpack Compose** Material 3 UI designed for modern Android devices (Android 15/16+, 16 KB page-size aligned, edge-to-edge, predictive back, and adaptive big-screen layouts).

> **In Memory of Cristian Mihailescu**  
> Magium was originally written and created by Cristian Mihailescu. Following his passing in August 2024, this project builds on the community preservation repository [`thuiop/magium-dev`](https://github.com/thuiop/magium-dev) (MIT License) to keep Magium playable and beautifully presented on modern Android devices.

---

## Features

- **Complete Books 1, 2 & 3** — Every chapter, stat check, branching variable, checkpoint, achievement, and Easter egg (including Book 1 Ch. 6 *Eiden vs. Dragon* overdrive & Book 3 Aura/Magic unlocks).
- **Refined Editorial UI**
  - Clean serif **Magium** header with Book & Chapter subtitle and hairline chapter progress bar.
  - Redesigned illuminated choice cards with vertical accent pillars and diamond runes.
  - **Collapsible Floating Bubble Dock** — keeps navigation tucked into a single unobtrusive orb until tapped, maximizing reading space.
- **10 Curated Themes** — *Obsidian Grimoire*, *Arcane Vortex*, *Varathia Parchment*, *Classic Daylight*, *Emerald Spire*, *Crimson Dragon*, *Royal Sapphire*, *Catppuccin Latte*, *Catppuccin Mocha*, and *Midnight OLED*.
- **5 Languages + Full RTL Arabic** — English, العربية (RTL), Español, Français, and Deutsch, with automatic on-device cached story translation for AR/ES/DE.
- **Reader & Gameplay Tools**
  - **1-Tap Undo Last Choice** (rewinds up to 10 decisions cleanly).
  - **Quick Save / Quick Load**, **Journey History Log**, and **`Aa` Quick Reader Sheet** directly from the story screen.
  - **50 Save Slots** + **File Backup/Import (`.txt`)** + **100% `magium-dev` LZ-String Base64 compatibility** + Legacy INI save importer + **No-Root Book 2 / Book 3 Quick Start**.
  - **Stat Device** with `−`/`+` allocation controls and tappable **Stat Lore** descriptions.
  - **Achievements** with Search and *All / Unlocked / Locked* filters.
- **Modern Android Architecture**
  - Pure Rust engine (`magium-core`) + multi-ABI JNI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) linked with `-Wl,-z,max-page-size=16384` for Android 15/16+ 16 KB page-size devices.

---

## Building from Source

### Prerequisites
- Rust toolchain with Android targets (`aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`)
- Android NDK r27c+ & Android SDK Platform 35
- JDK 17 or 21 & Gradle 8.11+

### 1. Clone Story Data
```bash
git clone https://github.com/thuiop/magium-dev.git upstream-magium-dev
```

### 2. Run Rust Unit Tests & Build Native Libraries
```bash
cargo test -p magium-core

NDK="$ANDROID_HOME/ndk/27.2.12479018/toolchains/llvm/prebuilt/linux-x86_64/bin"

CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK/aarch64-linux-android24-clang" \
RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384" \
cargo build -p magium-android --release --target aarch64-linux-android

CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER="$NDK/armv7a-linux-androideabi24-clang" \
cargo build -p magium-android --release --target armv7-linux-androideabi

CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$NDK/x86_64-linux-android24-clang" \
RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384" \
cargo build -p magium-android --release --target x86_64-linux-android
```

Copy the built `libmagium_android.so` files into `android-app/app/src/main/jniLibs/<abi>/`.

### 3. Build Android APK
```bash
cd android-app
gradle assembleRelease
```

---

## Credits & License
- **Original Game & Story**: Cristian Mihailescu
- **Open-Source Preservation & Data**: [`thuiop/magium-dev`](https://github.com/thuiop/magium-dev) (MIT License)
- **Android Rebuild & UI Design**: **SNchipset**
