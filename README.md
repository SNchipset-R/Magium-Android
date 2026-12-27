# Magium — Android, Linux & Windows Edition (By SNchipset)

A modern native rebuild of the beloved interactive fiction RPG **Magium** (Books 1, 2, and 3), powered by a fast **Rust** story engine (`magium-core`) with a **Jetpack Compose** Material 3 UI for Android (Android 15/16+, 16 KB page-size aligned) and a native **`egui` / `eframe`** desktop app for **Linux** and **Windows**.

> **In Memory of Cristian Mihailescu**  
> Magium was originally written and created by Cristian Mihailescu. Following his passing in August 2024, this project builds on the community preservation repository [`thuiop/magium-dev`](https://github.com/thuiop/magium-dev) (MIT License) to keep Magium playable and beautifully presented across modern devices.

---

## Downloads

Grab the latest builds directly from **[GitHub Releases](https://github.com/SNchipset-R/Magium-Android/releases/latest)**:
- **Android**: `Magium-v2.3.0-android-universal.apk` (`arm64-v8a`, `armeabi-v7a`, `x86_64`)
- **Linux (x86_64)**: `Magium-v2.3.0-linux-x86_64` (`chmod +x` and run)
- **Windows (x86_64)**: `Magium-v2.3.0-windows-x86_64.exe`

---

## Key Features (v2.0.0)

- **Complete Books 1, 2 & 3 — Zero Restrictions**: Every chapter, stat check, checkpoint, achievement, and Easter egg included, with inter-book warning popups and old 25-achievement Book 2/3 gates completely removed.
- **20 Languages & Fast Smart Translation**:
  - Native original game files used directly for **English** and **Français**.
  - 18 additional languages including **Hindi, Tamil, Telugu, Bengali, Marathi, Urdu**, Arabic (kept strictly **Left-to-Right** on screen), Spanish, German, Portuguese, Russian, Turkish, Indonesian, Italian, Japanese, Korean, Simplified Chinese, and Polish.
  - **Character & Lore Name Protection**: Names like `"Rose"`, `"Flower"`, `"Barry"`, `"Daren"`, `"Kate"`, `"Eiden"`, etc. stay untranslated, quoted in `""`, and preserve accurate gender pronouns/verbs in translated languages.
  - Parallel batch translation + on-device disk caching + predictive next-scene background prefetching.
- **Eye Protection Filter**: Warm blue-light screen filter with 4 presets (*Warm Amber*, *Sepia Parchment*, *Deep Night*, *Soft Sunset*), strength slider, and quick toggle in `Aa`.
- **Press-and-Hold Magnifying Pill**: Hardware-accelerated magnifier lens on story text with customizable zoom (`1.25×–3.0×`), pill size, and hold delay.
- **10 Themes & 8 Real Fonts**: *Obsidian Grimoire*, *Arcane Vortex*, *Varathia Parchment*, *Classic Daylight*, *Emerald Spire*, *Crimson Dragon*, *Royal Sapphire*, *Catppuccin Latte*, *Catppuccin Mocha*, and *Midnight OLED* paired with 8 bundled font families.
- **Spring-Animated Custom Dock**: Collapsible floating arcane orb expanding with spring physics into 5 bespoke custom-drawn Canvas glyph icons.
- **Battery Optimization**: Debounced settings sliders (commit only on release), HTTP keep-alive reuse, and a dedicated **Battery Saver Mode** toggle.
- **In-App GitHub Updater**: Checks GitHub Releases automatically, displays changelogs, downloads updates with progress, and installs directly.
- **Cross-Platform Desktop Support**: Native Linux and Windows executables powered by the same `magium-core` Rust crate.

See [CHANGELOG.md](CHANGELOG.md) for the full release history.

---

## Building from Source

### Prerequisites
- Rust toolchain (`rustup`)
- For Android: targets `aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`, Android NDK r27c+, Android SDK Platform 35, JDK 17/21, Gradle 8.11+
- For Linux/Windows desktop: standard Rust host toolchain (`cargo build --release`)

### 1. Clone Story Data
```bash
git clone https://github.com/thuiop/magium-dev.git upstream-magium-dev
```

### 2. Build Native Desktop App (Linux / Windows)
```bash
cargo build --manifest-path magium-desktop/Cargo.toml --release
```

### 3. Run Unit Tests & Build Android Native Libraries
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

### 4. Build Android APK
```bash
cd android-app
gradle assembleRelease
```

---

## Credits & License
- **Original Game & Story**: Cristian Mihailescu
- **Open-Source Preservation & Data**: [`thuiop/magium-dev`](https://github.com/thuiop/magium-dev) (MIT License)
- **Android & Desktop Rebuild / UI Design**: **SNchipset**
