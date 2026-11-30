<div align="center">

<img src="app\src\main\ic_launcher-playstore.png" width="110" alt="Aether Launcher Icon" />

# Aether Launcher `v8.10`

**Calm Glass. Spatial Speed. Zero Noise.**

A minimalist yet deeply customizable, privacy-first Android home launcher built with **Kotlin**, **Jetpack Compose**, **Material 3 Expressive**, **hardware GPU Live Blur**, **6×12 Liquid Glass Widgets**, **2083 Bikram Sambat Calendar**, **Apple Pencil–inspired Scribble Search**, **Linux Ricing Themes**, and **Gemini AI**.

*Forked and heavily evolved from the original open-source **[Noma Launcher / FREE Launcher](https://github.com/amalsnair535/noma-Launcher)** by **[Amal S Nair](https://github.com/amalsnair535)**.*

[![Latest Release](https://img.shields.io/badge/Release-v8.10-89B4FA?style=for-the-badge&logo=github)](https://github.com/dhirendrabhatta29-lab/Aether_Launcher/releases)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-A6E3A1?style=for-the-badge&logo=android&logoColor=1E1E2E)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1%20%7C%20Compose-CBA6F7?style=for-the-badge&logo=kotlin&logoColor=1E1E2E)](https://kotlinlang.org)
[![License: MIT](https://img.shields.io/badge/License-MIT-F9E2AF?style=for-the-badge)](LICENSE)

[Download APK Releases](https://github.com/dhirendrabhatta29-lab/Aether_Launcher/releases) • [Key Enhancements](#what-changed-from-noma-launcher) • [Screenshots](#screenshots) • [Architecture](#architecture--build-setup) • [Credits & Licenses](#credits--attribution)

</div>

---

## Screenshots

### Home Screen & Liquid Glass Canvas
| **XOS 3D Bubble Clock & Gemini Card** | **Live on Galaxy S23 (Orbiting Dial Clock)** | **Settings Hub (`v8.10` Reorganized UI)** |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home_xos_glass.png" width="250" alt="Aether Home Screen with XOS 3D Bubble Clock and Gemini Widget" /> | <img src="docs/screenshots/home_orbit_live.jpg" width="250" alt="Aether Home Screen live capture on Galaxy S23 with Orbiting Clock and Literary Greeting" /> | <img src="docs/screenshots/settings_hub_v810.png" width="250" alt="Aether Settings Hub v8.10 with Bento quick status pills and separated Home and Widgets pages" /> |

### Widgets, Digital Wellbeing, App Drawer & News Reader
| **6×12 Snap-to-Grid Widgets & BS Calendar** | **Live Liquid Glass Widgets** | **Time Away Wellbeing Dashboard** |
| :---: | :---: | :---: |
| <img src="docs/screenshots/widgets_6x12_grid.png" width="250" alt="6x12 Snap-to-Grid Widget Editor showing Bikram Sambat 2083 Calendar and BS Chronometer" /> | <img src="docs/screenshots/widgets_glass_live.jpg" width="250" alt="Live Liquid Glass Widgets on Galaxy S23" /> | <img src="docs/screenshots/time_away_dashboard.png" width="250" alt="Time Away Dashboard with Balance Ring, Daily Budget Tracker, and 24-Hour Activity Rhythm" /> |

| **iOS App Library (Liquid Glass Folders)** | **Native Nepali & Global RSS Reader** |
| :---: | :---: |
| <img src="docs/screenshots/app_drawer_ios.png" width="250" alt="iOS App Library Drawer with Liquid Glass 2x2 Category Folders" /> | <img src="docs/screenshots/news_feed_live.jpg" width="250" alt="Native RSS News Feed Reader live on Galaxy S23" /> |

---

## Core Experience & Features

### 1. Spatial 2D Page Manager & OneUI-Grade Motion
- **Customizable 2D Page Ring**: Assign **All Apps**, **Quick Access**, **Universal Finder**, **Widgets**, **News Feed**, and **Time Away** across Left, Right, Top, Bottom, and extra spatial slots.
- **Continuous Canvas & Looping Ring**: 1:1 finger-tracked Samsung OneUI-style horizontal continuous canvas with optional **Looping Home Swipes** and **Predictive Back** live previews across sub-screens.
- **Transition & Motion Lab (`Settings → Motion & Transitions`)**: Live interactive replay card with presets (*Windows Metro, Smooth ExpoOut, Silky Quart, Linear Glide, Minimal Glide, Depth Zoom, Springy*), per-layer toggles and sliders (Slide, Fade, Scale Depth, Spring Damping/Stiffness), Uniform Swipe-to-Home return animation, and **Pixel Unlock Ripple** calibrated for the Galaxy S23 ultrasonic fingerprint sensor (`83%` Y).
- **Split Top Pulldown**: Swipe down left for **Notifications** and right for **Control Centre**, plus optional Vector/LSPosed SystemUI bridge support (`xposed-stub`) for 1:1 shade tracking and double-tap root sleep.

### 2. Independent Home Screen Studio & 21 Clock Styles
- **21 Minimalist Clock Faces**: *XOS 3D Bubble* (KWGT-inspired layered translucent digits), *Swiss Railway*, *Liquid Glass Capsule*, *OneUI Bold Stack*, *Editorial Split*, *Minimalist Analog*, *Rotating Wheels*, *Flip Split-Flap*, *Bubbly 3D*, *Timeline Progress*, *Word-Based Clock*, *Elegant Serif*, *Handwritten*, *Modern Outline*, *Bold Block*, *Monospaced*, *Minimal Stacked*, and digital variants.
- **Independent Element Customizer**: Independently toggle visibility, scale, vertical offset, horizontal/vertical spacing (`quickActionsSpacingDp`), container style (`plain`, `italic`, `pill`, `frosted`), and opacity for **Clock**, **Date**, **Weather & Battery Glance**, **Quick Action Pills**, and **Greetings**.
- **Live Telemetry & Sticky Note**: Optional top-left minimal hardware telemetry (`power`, `temp`, `ram`, `net`) and an auto-saving Home Sticky Note with Liquid Glass / Classy styling and custom `.ttf` font support.
- **Galaxy S23 LTPO Refresh Rate Scaling**: Dynamically switches between **24Hz** (Home idle), **60Hz** (typing / scribbling), and **120Hz** (scrolling / gestures).

### 3. Finer 6×12 Liquid Glass Widgets & Nepali BS Calendar
- **6×12 Snap-to-Grid Layout**: High-precision grid (`6 columns × 12 rows`, persistent across app restarts) with automatic compact `⋯` overflow controls on narrow widgets (`colSpan <= 2`) and nested vertical scroll bridging for Android app widgets.
- **Visual System Widget Picker**: Browse installed third-party Android app widgets with asynchronously loaded `loadPreviewImage` / icon thumbnails and minimum `W×H` grid badges, plus quick Home<->Widgets pinning.
- **Built-in Native Widgets**:
  - **2083 Bikram Sambat (BS) Calendar**: Accurate Nepali calendar dates (month/year & Devanagari numerals) with upcoming scheduled event preview.
  - **BS Day & Year Chronometer**: Tracks progress across Today, Week, BS Month (`Mangsir`), and **BS Year (`2083 BS`)**.
  - **Dual-Country World Clock**: Pick and monitor up to **2 countries** side by side.
  - **Interactive Milestone Countdown**: Tap directly on the countdown widget to select any target date via a BS/AD calendar picker.
  - **Atmosphere & Power**, **Media Controller**, **Quick Note**, and **Gemini AI Widgets**.

### 4. Multi-Mode App Drawer, Icon Packs & Folders
- **Four Drawer Modes**:
  1. **Neo Minimal List** — Swipeable categories with a **Niagara-style A–Z wave-bulge scrollbar**.
  2. **iOS App Library** — Resizable 2×2 Liquid Glass category folders where apps inside folders can be **reordered, promoted, or reset**.
  3. **Pixel App Drawer** — Material You icon grid with suggested/recent apps row.
  4. **Classic Compact** — High-density tabbed alphabetical list.
- **Complete Icon Customization**: System icons, cached **3rd-Party Icon Packs** (Nova/Apex compatible), built-in **Minimal Icon Pack Creator**, and **Per-App Custom Icon Picker** from long-press menus (alongside pinning, category editing, app lock, uninstall/app info, and root power tools).

### 5. Apple Pencil–Inspired Scribble Search & Universal Finder
- **Handwritten Word Scribble (`ScribbleRecognizer`)**: Immediate stroke capture on Home with smooth Bezier ink curves, multi-stroke Google ML Kit Digital Ink recognition + offline fallback, heuristic digit-lookalike healing (`SP0T` → `SPOT`), Scribble Tuner (brush thickness/glow/zones), and **Auto-Launch Sole Match**.
- **Isolated Universal Finder**: Dedicated search page matching installed apps accurately by app label first (preventing package-name false matches), contacts, calendar events, Chrome/web search, **inline media file previews with tap-to-open**, direct **APK package installer** launch, and optional root (`su`) system search.

### 6. Digital Wellbeing ("Time Away") & Mindful Focus
- **Balance Ring & Screen Budget**: Real-time Phone-Free %, unlocks count, delta vs 7-day average, adjustable **Daily Screen Budget Goal** (`-30m` / `+30m`), and **24-Hour Activity Rhythm** histogram highlighting peak usage hour.
- **Focus & Security Guards**: Integrated **Focus Detox Timer**, **Mindful Breathing Pause** before opening distracting apps, triple-tap **UltraFocus Mode**, and **Per-App Lock / Drawer Lock** protected by salted SHA-256 **PIN** or **System Biometrics**.

### 7. Liquid Glass, 13 Ricing Themes, RSS Reader & In-App Updater
- **13 Curated Dark/Ricing Themes**: *Catppuccin Mocha, Catppuccin Macchiato, Nord Frost, Tokyo Night, Gruvbox Dark, Rosé Pine, Dracula, Everforest Dark, Material You, Material 3 Expressive, Liquid Glassmorphism, Charcoal Dark, OLED Void Black* + real-time wallpaper dimming & tinting.
- **Hardware Live Blur**: Native Android `RenderEffect` and Samsung OneUI `SemBlurInfo` blur behind drawers, feeds, sheets, and dialogs.
- **Native Nepali & Global RSS Reader**: Offline Room-cached feeds (*The Kathmandu Post, OnlineKhabar, eKantipur, NY Times*, custom RSS URLs) with automatic RSS image thumbnail extraction and distraction-free article reader.
- **Gemini AI Integration**: Optional API key verification, auto-updating literary greetings on customizable intervals, AI Widget Creator, and AI Smart App Categorizer.
- **In-App GitHub Updater**: Built-in release checker against `dhirendrabhatta29-lab/Aether_Launcher/releases` right inside Settings & About, plus full JSON Backup & Restore.

---

## What Changed from Noma Launcher

Aether Launcher started as a fork of [`amalsnair535/noma-Launcher`](https://github.com/amalsnair535/noma-Launcher) (`FREE Launcher` / `.noma`) and expanded across `v4.x` → `v8.10`:

| Area | Original Noma / FREE Launcher (`v1–v3`) | Aether Launcher Fork (`v4.x – v8.10`) |
| :--- | :--- | :--- |
| **Brand & Identity** | `com.freelauncher.app` (`.noma`) | `com.aether.launcher` (*Aether Launcher*) with adaptive Material 3 icon & dedicated release updater |
| **Home Screen** | Single clock position & combined header | **21 Clock Styles** (incl. XOS 3D Bubble, Swiss, Glass), **Independent Element Customizer** (gaps, scales, styles, opacities), Live Telemetry, Sticky Note, **S23 Unlock Ripple** |
| **Widgets** | Basic placeholder / fixed cards | **6×12 Snap-to-Grid** + visual system widget picker, nested scroll bridging, **BS 2083 Calendar & Chronometer**, **Dual World Clock**, **BS/AD Countdown**, **Gemini AI Widgets** |
| **App Drawer & Icons** | Classic & early Neo Minimal text list | **4 Drawer Styles** (incl. **iOS App Library** w/ resizable folders & rearrangeable apps, **Pixel Grid**), cached **Icon Pack engine**, per-app custom icon picker, Niagara wave scrollbar |
| **Search & Scribble** | Single-letter / basic filter + combined Search | **Multi-word ML Kit + offline Scribble recognition**, digit healing, Scribble Tuner, isolated **Universal Finder** with inline media thumbnails & APK installer support |
| **Visuals & Themes** | 5 basic color themes | **13 Linux Ricing & M3 themes**, **GPU RenderEffect & OneUI `SemBlurInfo` blur**, **Liquid Glass** presets, **S23 LTPO 24/60/120Hz** adaptation |
| **Motion & Haptics** | Fixed 300ms spatial transitions | **OneUI Continuous Canvas**, Looping page ring, **Predictive Back previews**, Animation Lab w/ live replay, **Per-Action Haptics Engine** w/ live waveform card |
| **Wellbeing & News** | Basic screen-off counters & plain RSS list | **Balance Ring**, **Daily Screen Budget**, **24-Hr Rhythm**, Peak Hour, delta vs 7d avg, **RSS image thumbnails**, native reader & multi-source ranking |
| **Settings UX** | Single long scrollable sheet | **Revamped Bento Settings Hub** with deep search, per-category scroll restoration, separated **Home Screen** & **Widgets & Glass** pages |

---

## Architecture & Build Setup

### Tech Stack
- **Language / UI**: Kotlin 2.1, Jetpack Compose (BOM `2024.12.01`), Material 3
- **Persistence & State**: Room `2.6.1`, Kotlin Coroutines & `StateFlow` MVVM (`LauncherViewModel`, `LauncherRepository`)
- **Networking & Parsing**: Retrofit `2.11`, OkHttp `4.12`, Moshi `1.15`, custom RSS XML/media extractor (`RssParser`)
- **On-Device Intelligence**: Google ML Kit Digital Ink Recognition `18.1.0`, Play Services Location `21.3.0`, optional Gemini REST API (`GeminiService`)
- **System Integration**: Android `AppWidgetHost`, `UsageStatsManager`, `BiometricPrompt`, `MediaSessionManager`, `PackageInstaller`, optional compile-only Vector/Xposed Shade Bridge (`xposed-stub`)
- **Testing**: JUnit 4, Robolectric `4.14.1`, Compose UI Test, Roborazzi `1.39.0`

### Building from Source

```bash
# 1. Clone the repository
git clone https://github.com/dhirendrabhatta29-lab/Aether_Launcher.git
cd Aether_Launcher

# 2. (Optional) Configure .env for build-time API properties
cp .env.example .env

# 3. Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# 4. Build Debug or Release APK
./gradlew :app:assembleDebug :app:assembleRelease
```

APKs are output to `app/build/outputs/apk/debug/` and `app/build/outputs/apk/release/`, or downloadable directly from **[GitHub Releases](https://github.com/dhirendrabhatta29-lab/Aether_Launcher/releases)**.

---

## Credits & Attribution

### Creators & Contributors
- **Amal S Nair** ([@amalsnair535](https://github.com/amalsnair535)) — **Original Creator & Developer of [Noma Launcher / FREE Launcher](https://github.com/amalsnair535/noma-Launcher)** (`amalsnair535@gmail.com`). Aether Launcher is built directly atop Amal's open-source foundation (clean Compose MVVM architecture, spatial page model, Room database, Digital Wellbeing engine, and RSS/Universal Search foundations). Huge credit and gratitude for creating and open-sourcing Noma Launcher under the MIT License!
- **Antigravity (Google DeepMind)** — AI Engineering, Architecture Evolution (`v4.x–v8.10`), Liquid Glass / Live Blur Engine, 6×12 Widget System, Gemini AI Integrations & Co-Creation.

### Open-Source Libraries & Inspirations
- **AndroidX & Jetpack Compose / Material 3 / Room / Biometric** (Google / JetBrains) — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)
- **OkHttp, Retrofit, Moshi** (Square) & **Coil** (Coil Contributors) — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)
- **Google ML Kit Digital Ink Recognition** — [Google APIs Terms / Apache 2.0](https://developers.google.com/ml-kit/terms)
- **Robolectric** (MIT / Apache 2.0) & **Roborazzi** (Apache 2.0)
- **LSPosed / Xposed Framework API** (`compileOnly` interface in `:xposed-stub`) — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)
- **Community Color Palettes**: Catppuccin, Nord, Tokyo Night, Gruvbox, Rosé Pine, Dracula, and Everforest.

---

## License

This project is licensed under the **MIT License** — preserving the original copyright of **Amal S Nair (`amalsnair535`)** alongside all Aether Launcher fork modifications and additions. See the [LICENSE](LICENSE) file for the full license text.
