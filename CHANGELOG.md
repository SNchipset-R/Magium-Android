# Changelog

All notable changes to **Magium (Android, Linux & Windows)** by **SNchipset** are documented here.

---

## [v2.3.1] — Major Battery Drain Fix & Deep Power Optimization
- **Hardware 60Hz Power-Efficient Reading Mode (ON by default)**: Caps refresh rate to 60Hz on 120Hz phones (like POCO X6 AMOLED), cutting display & GPU power draw by ~35–45% while reading (toggleable in **Settings → Battery & Reader Experience**).
- **Zero-Recomposition Isolated Magnifier & 85% Fewer GPU Readbacks**: Moved the Always-On Draggable Magnifier into its own isolated composable (zero `LazyColumn` / paragraph recompositions while dragging!), throttled GPU `PixelCopy` updates (~30fps drag / ~20fps scroll + final crisp frame), and auto-dismissed the hardware Magnifier immediately on `ON_PAUSE`.
- **True Lazy TTS Binding & Idle Unbind**: Stopped binding Android's `TextToSpeech` / Google Speech Services daemon on app launch — TTS now binds strictly on demand when you tap Play or open Voice Settings, and unbinds automatically on `ON_STOP` when not actively speaking.
- **Debounced Disk Cache & Lighter Radio Usage**: Debounced translation cache writes to at most once every 15s (+ clean flush on `ON_STOP`), reduced predictive prefetch to 1 delayed scene (1.4s delay) instead of 3-scene bursts, and throttled silent GitHub update checks to once every 12 hours.
- **Eliminated Full-Screen GPU Overdraw & Double-Tree Transitions**: Replaced the full-screen root gradient shader pass with a solid background (true `#000000` OLED savings in Midnight OLED), removed `AnimatedContent` dual-`LazyColumn` overhead, and auto-cleared `FLAG_KEEP_SCREEN_ON` on `ON_PAUSE`.

---

## [v2.3.0] — Full Arabic Narrator & Rich Audiobook Controls (Arabic & English)

### Full Arabic Narrator & Character-Voice Engine
- **Floating Voice Bubble in Arabic & English**: The floating arcane voice bubble right beside the dock now works seamlessly in **Arabic (`العربية`)** as well as English, showing localized Arabic speaker & mood badges (*الراوي · هادئ*, *"Rose" · هامس*, *"Daren" · عاجل*, etc.).
- **Fluent Arabic Phonetic Pronunciation for English Names**: Automatically pronounces English character & lore names (*"Barry" → باري*, *"Rose" → روز*, *"Daren" → دارين*, *"Hadrik" → هادريك*, *"Eiden" → إيدين*, *"Arraka" → أراكا*, *"Magium" → ماجيوم*, etc.) smoothly in Arabic speech while keeping `"Name"` in English on screen — with zero robotic letter-spelling!
- **Arabic Dialogue Attribution & 9 Situational Emotions**: Unwraps BiDi name quotes cleanly before parsing Arabic dialogue, recognizes Arabic speech verbs (*قال/قالت/صرخ/همس/ضحك/تنهد/...*), attributes 30+ characters, and adapts pitch, pace, and volume across 9 moods in Arabic.
- **Direct Arabic Voice Picker (With Live 1-Tap Preview)**: Lists every detected Arabic voice on your phone alongside **Auto (Best Male HD)** so you can audition and lock in your exact favorite HD Neural Arabic narrator voice.

### Rich Narrator Customization Options (Fully Localized in All 20 Languages)
- **4 Narration Styles**: *Storyteller*, *Dramatic*, *Calm*, and *Lively*.
- **Narrator Voice Depth / Pitch Slider** (`0.80× – 1.15×`) & **Narration Speed Slider** (`0.70× – 1.50×`).
- **Pause Between Paragraphs**: *Short (150ms)*, *Natural (320ms)*, or *Audiobook (550ms)*.
- **Read Choices Aloud**: Optional toggle that narrates available choices after the scene text finishes.
- **Sleep Timer**: *Off*, *10 min*, *20 min*, or *30 min* automatic gentle stop.
- **Interactive Arabic & English Multi-Character Demo**: Plays a dramatic 4-line Arabic or English showcase (*Narrator + Daren + Rose + Arraka*).

---

## [v2.2.1] — Full-Edge Draggable Magnifier & HD Neural Male Narrator Upgrade
- **Full Left-to-Right Edge Reach for Always-On Magnifier**: Decoupled the magnifying capture point (`sourceCenterX`) from the floating glass pill's display bounds (`magnifierCenterX`), letting you drag the aim pointer all the way to the very first word on the far left and very last word on the far right while the pill stays cleanly on-screen above your reading spot (flipping below automatically at the very top line).
- **Male Narrator & Best HD Neural Voice Models (Most Human-Like)**:
  - Switched the **Narrator** strictly to a warm, natural **Male** voice (with **US Male / UK Male / AU Male** accent selector in Settings).
  - Ranked Google's highest-quality **HD Neural / WaveNet** voice models (`QUALITY_VERY_HIGH` / `-network` & local neural) first while filtering out `notInstalled` stubs and demoting robotic legacy voices, with automatic seamless offline fallback.
  - Refined character pitch ranges (`0.82–1.18`) and subtle emotional modulation so every character sounds natural and lifelike without robotic pitch distortion.

---

## [v2.2.0] — Always-On Draggable Magnifier & Experimental Character-Voice TTS (English)

### Always-On Draggable Magnifier
- **Floating Draggable Glass Pill**: Added an **Always-on draggable magnifier** mode inside **Settings → Magnifying Pill** (and a 1-tap `Pin ON/OFF` toggle inside the `Aa` Quick Reader sheet).
- Drag the magnifying pill freely across the story screen using the lens itself or the slim arcane drag tab tucked directly beneath the pill (so your thumb never blocks the zoomed words), or park it on screen and scroll the story smoothly right underneath it — the lens live-updates at full frame rate as you scroll!
- Automatically hides while bottom sheets or other tabs are open, and includes a quick `×` button on the drag tab to dismiss instantly.

### Experimental: Floating Character-Voice Text-to-Speech Bubble (English)
- **Floating Voice Bubble Next to Dock**: Added a compact arcane waveform bubble right beside the collapsed navigation dock on the Story screen (English mode), with a spring-animated live player pill showing the active speaker, situational mood, and `⏮ / ⏯ / ⏭ / ⏹` controls.
- **Distinct Character Voices (30+ Magium Cast)**: Automatically splits English paragraphs into narration and quoted dialogue, attributes speakers (*Barry, Daren, Kate, Rose, Hadrik, Eiden, Flower, Illuna, Arraka, Melindra, Leila, Cutthroat Dave, Tyrath, Selkram*, and more), and maps each character to a distinct on-device English voice pool, pitch, and speaking cadence.
- **Dynamic Situation & Emotion Tones**: Modulates pitch, pace, and volume based on dialogue and scene cues (*Calm, Urgent/Shouting, Whisper, Tense/Combat, Playful, Somber, Fierce/Angry, Eerie, Curious*) with natural micro-pauses between speakers and live paragraph highlighting + gentle auto-scroll while reading along.
- **Dedicated Settings Section**: Added **Settings → Experimental: Character Voice TTS** with bubble toggle, expressive voices toggle, auto-read new scenes toggle, narration speed slider (`0.75×–1.45×`), and an interactive **Test Character Voices** demo button.

---

## [v2.1.1] — Full 20-Language Settings, Menu & Quick Reader Localization
- **Complete Settings Localization (All 20 Languages)**: Every section title, toggle, subtitle, slider label, preset chip, search placeholder, preview paragraph, and update control across **Settings**, **Menu**, **Quick Reader (`Aa`)**, **Journey Log**, and the **Update Banner** is now translated into all 20 languages (bundled offline in `assets/ui_strings.json` for instant 0ms language switching).
- Proper RTL BiDi formatting (`\u200F` + right-aligned preview text) applied for Arabic and Urdu Settings labels too.

---

## [v2.1.0] — Magnifying Pill Rim Layer & Arabic BiDi Name-Ordering Fix

### Magnifying Pill Upgrade
- **Thin Outer Rim Layer**: Added a hardware-accelerated custom pill rim overlay (`Magnifier.Builder.setOverlay`) drawn directly around the magnifying pill contour with crisp outer contrast, subtle inner glass bevel, and light top-edge crystal sheen.
- **New Pill Controls in Settings**:
  - **Live Pill Preview** showing your selected rim style, border thickness, focus ticks, and zoom level.
  - **Pill Border Layer** styles: *Gold Rim*, *Frost*, *Thin Ink*, and *Off*.
  - **Border Layer Thickness** slider (`1.0 dp – 3.0 dp`).
  - **Lens Height Above Finger** slider (`56 dp – 115 dp`) + smart screen-edge clipping so the lens never gets cut off.
  - **Show Edge Focus Ticks** toggle (tiny top & bottom center edge markers that align your gaze without blocking text).
- **Quick Lens Toggle**: Added a 1-tap `Lens ON/OFF` chip inside the `Aa` Quick Reader sheet right beside Eye Filter.

### Arabic & Urdu BiDi Name-Ordering Fix
- **Fixed English Names Jumping to Start/End of Arabic Lines**:
  - Wrapped every protected English name (like `"Rose"`, `"Barry"`, `"Daren"`, `"Flower"`) in **Unicode Left-to-Right Isolates (`\u2066...\u2069`)** with a leading **Right-to-Left Mark (`\u200F`)** so quotation marks stay glued to the name and names sit in their exact grammatical position inside Arabic/Urdu sentences.
  - Explicitly enforced `TextDirection.Rtl` on Arabic/Urdu story paragraphs, choices, and journey history while keeping the app UI strictly Left-to-Right (`LayoutDirection.Ltr`).
  - Preserved attached Arabic clitic prepositions (`و`, `لـ`, `بـ`, `ف`, `كـ`) before restored character names (e.g., `لدافيد 930` → `لـ "Barry"`, `وSara910` → `و"Rose"`).
  - Bumped translation cache to `v3` so existing cached Arabic scenes automatically upgrade cleanly after updating.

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
