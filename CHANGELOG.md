# Changelog

All notable changes to **Magium (Android, Linux & Windows)** by **SNchipset** are documented here.

---

## [v2.0.0] — Major Feature, Translation, UI & Cross-Platform Release

### Highlights & New Features
- **Eye Protection / Blue-Light Filter**:
  - Dedicated **Eye Protection** section in Settings with 4 curated presets (*Warm Amber*, *Sepia Parchment*, *Deep Night*, *Soft Sunset*), a smooth **Filter Strength** slider (`10%–75%`), and a quick toggle inside the `Aa` Quick Reader sheet.
  - Applied cleanly across the entire app as a non-intercepting warm tint overlay.
- **Press-and-Hold Magnifying Pill**:
  - Hardware-accelerated pill lens (`android.widget.Magnifier`) triggered when holding your finger on any story paragraph, making fine text effortless to inspect.
  - Dedicated **Magnifying Pill** section in Settings to toggle it on/off, adjust **Zoom Level** (`1.25×–3.0×`), pick **Pill Size** (*Compact*, *Medium*, *Large*), and tune **Hold Delay** (`250ms–1000ms`).
- **20 Languages (Including Indian Languages) & Faster Smart Translation**:
  - Expanded from 5 to **20 languages**: English, Français, العربية, Español, Deutsch, हिन्दी (Hindi), தமிழ் (Tamil), తెలుగు (Telugu), বাংলা (Bengali), मराठी (Marathi), اردو (Urdu), Português, Русский, Türkçe, Bahasa Indonesia, Italiano, 日本語, 한국어, 简体中文, and Polski.
  - **Native Game Files Preserved**: English (`en`) and French (`fr`) load straight from the original bundled game files with zero machine translation.
  - **Name Protection & Accurate Pronouns**: Character & lore names (`"Rose"`, `"Flower"`, `"Barry"`, `"Daren"`, `"Kate"`, `"Eiden"`, `"Hadrik"`, `"Arraka"`, `"Melindra"`, `"Leila"`, `"Illuna"`, `"Cutthroat Dave"`, etc.) are protected with gender-matched stand-in tokens during translation so grammatical pronouns and verb conjugations remain accurate across languages, then cleanly restored surrounded in quotation marks (`"Rose"`).
  - **Much Faster Translation Loading**: Parallel chunk translation batches + persistent on-device cache + **predictive next-scene background prefetching** via JNI while you read the current page.
  - **Arabic Left-to-Right (LTR) Layout**: Arabic now stays strictly Left-to-Right on screen (`LayoutDirection.Ltr`, `supportsRtl="false"`), keeping controls, buttons, and layout consistent.
- **8 Real Font Families**:
  - Added 7 bundled open-source TTF fonts alongside Default: *Book Serif* (Charter), *Classic Serif* (Bitstream Vera Serif), *Humanist Sans* (Inter/Cantarell), *Modern Sans* (Adwaita Sans), *Condensed Sans* (Barlow Condensed), *Rounded Clean* (Comfortaa), and *Typewriter Mono* (DejaVu Sans Mono).
- **Refined Custom Dock & Animations**:
  - Rebuilt the floating collapsible dock with fluid spring-physics expansion/collapse out of a rotating arcane astrolabe orb.
  - Replaced generic Material icons with **5 bespoke custom-drawn Canvas arcane glyph icons** (*Open Grimoire*, *Stat Prism*, *Laurel Crest*, *Rune Scroll*, and *Astrolabe Gear*).
- **More Reading Customization & Polish**:
  - Added **Paragraph Spacing** slider, **Choice Card Style** selector (*Pillar*, *Rounded Card*, *Minimal*), **Reading Width** (*Narrow / Comfortable / Wide*), **Text Justification**, **Editorial Drop Caps**, **Haptic Feedback**, and **Keep Screen On** toggles.
  - Removed the `i` stat lore popup button from the **Stats** screen for a cleaner, faster stat allocation workflow.
- **Unrestricted Book 1 → Book 2 → Book 3 Flow**:
  - Removed all inter-book warning notes, credits popups, and the old 25-achievement restriction gates between Book 1 → Book 2 and Book 2 → Book 3. Finishing Book 1 or Book 2 flows directly into the next book's opening chapter.
- **Battery Usage Optimization**:
  - Debounced all typography & filter sliders so JNI/disk saves only commit when you release your finger (eliminating dozens of writes per second while dragging).
  - Added a **Battery Saver Mode** toggle in Settings that disables decorative animations and pauses predictive background translation prefetching.
  - Reuses HTTP keep-alive connections for translations.
- **In-App GitHub Updater**:
  - Checks `https://api.github.com/repos/SNchipset-R/Magium-Android/releases/latest` automatically (or manually from **Settings → Updates**).
  - Displays release changelog notes, a live download progress bar, and launches the system APK installer directly via `FileProvider`.
- **Upgraded App Icon**:
  - Designed a sharper, high-contrast Magium vortex icon framed by a burnished gold astrolabe ring on deep obsidian black, adapted cleanly for Android adaptive icons, Linux PNG, and Windows `.ico`.
- **New Native Linux & Windows Desktop Builds**:
  - Added `magium-desktop` (native Rust + `egui`/`eframe` desktop app sharing the exact same `magium-core` engine) with themes, eye-protection warm tint, font sizing, 50 save slots, undo, stats, achievements, and unrestricted Book 1–3 progression.
  - Automated GitHub Actions release builds for **Linux (`Magium-v2.0.0-linux-x86_64`)** and **Windows (`Magium-v2.0.0-windows-x86_64.exe`)**.

---

## [v1.2.0] — Editorial UI & Save Importer Update
- Redesigned choice cards with vertical accent pillars and diamond runes.
- Added collapsible floating Bubble Dock and serif *Magium* header with Book/Chapter subtitle.
- Added Legacy INI / Old Magium save importer and No-Root Book 2 / Book 3 Quick Start.
- Added *By SNchipset* credit in Menu and published initial GitHub release.

## [v1.1.0] — Themes, Localization & Quality of Life
- Expanded to 10 curated reading themes and fixed font size / line spacing settings.
- Added initial 5 languages (EN, FR, AR, ES, DE) with on-device translation caching.
- Added 1-Tap Undo, Quick Save/Load, Journey History Log, and `Aa` Quick Reader sheet.

## [v1.0.0] — Initial Native Android Rebuild
- Rebuilt Magium Books 1–3 in pure Rust (`magium-core`) + Jetpack Compose Material 3.
- Full 16 KB page-size alignment for Android 15/16+ (`arm64-v8a`, `armeabi-v7a`, `x86_64`).
