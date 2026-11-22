<div align="center">

# Aether Launcher `v6.0`

**Calm Glass. Spatial Speed. Zero Noise.**

A modern, glassmorphic Android home launcher engineered with Jetpack Compose, Material 3 Expressive spring physics, hardware GPU Live Blur, Linux ricing themes, Nepali & global RSS native reader, Apple Pencil–inspired Scribble Search, and Gemini AI.

[![Platform](https://img.shields.io/badge/Android-12%2B%20(API%2031--35)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Version](https://img.shields.io/badge/Release-v6.0-7CACF8)](https://github.com/dhirendrabhatta29-lab/noma-Launcher-private/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)

</div>

---

## Visual Atmospheres & Design Language

Aether pairs native static & live system wallpapers with hardware-accelerated GPU Live Blur and curated generated atmospheres:

| **Deep Indigo** | **Aurora Emerald** | **Midnight Rose** | **Nord Frost** |
| :---: | :---: | :---: | :---: |
| ![Deep Indigo](https://placehold.co/320x180/1E1B4B/8AB4F8?text=Deep+Indigo+Atmosphere) | ![Aurora Emerald](https://placehold.co/320x180/064E3B/6EE7B7?text=Aurora+Emerald+Atmosphere) | ![Midnight Rose](https://placehold.co/320x180/4C0519/FDA4AF?text=Midnight+Rose+Atmosphere) | ![Nord Frost](https://placehold.co/320x180/2E3440/88C0D0?text=Nord+Frost+Theme) |

---

## Core Features

### 1. Spatial 2D Page Manager & Material 3 Spring Navigation
- Arrange **Home** at the center with customizable **Top, Left, Right, and Bottom** spatial slots (`All Apps`, `Quick Access`, `Search`, `News Feed`, `Time Away`, `Widgets`).
- Balanced Pixel-style Material 3 spring physics (`dampingRatio = 0.78f`, `stiffness = 360f`) across all page transitions and overlays.
- Swipe Home or press the system Home button from anywhere to return cleanly to Home.

### 2. Hardware GPU Live Blur & Liquid Glass Engine
- Native static and live system wallpaper compositing with zero frame trailing.
- Hardware GPU RenderEffect + SurfaceFlinger Live Blur behind **News Feed**, **Widgets**, **Time Away**, **All Apps**, and the **Home Long-Press Action Menu**.
- Real-time OneUI-inspired split pulldown gesture from the top zone: swipe down on the left for **Notifications** and on the right for **Control Centre**, with adjustable horizontal and vertical thresholds.

### 3. Linux Ricing Themes & Atmosphere Creator
- Built-in Linux ricing palettes: **Catppuccin Mocha**, **Catppuccin Macchiato**, **Nord Frost**, **Tokyo Night**, **Gruvbox Dark**, **Rosé Pine**, **Dracula**, **Everforest Dark**, **Material You**, **OLED Black**, and **Liquid Glassmorphism**.
- **Atmosphere Creator**: Generates color theming/tint without overwriting your wallpaper (with an optional toggle to apply the generated gradient as wallpaper).

### 4. Apple Pencil–Inspired Scribble Search
- Draw directly on the Home Screen with smooth, dot-free Bezier strokes, brush presets, and smart swipe filtering.
- **Auto-Launch Sole Match**: Instantly opens the app the moment only one match remains.

### 5. Resizable Grid Home Widgets & Gemini AI Widget Creator
- Place Android widgets directly on your Home Screen in a **4×4 resizable grid**; long-press any widget on Home or the Widgets page to resize, pin/unpin, or remove.
- **Gemini AI Widget Creator & Literary Greetings**: Enter your Gemini API key (with live green/red verification) to generate lightweight native Liquid Glass widgets and daily literary words/quotes from classic writers.

### 6. Battery-Efficient Native Feed Reader & Niagara Quick-Scroll
- Curated Nepali & global RSS feeds (*OnlineKhabar*, *eKantipur*, *NY Times*, and more) with a distraction-free **Native Feed Reader** and lazy foreground caching (zero background wakelocks).
- **Niagara-Style Right-Side A–Z Slider** (toggleable) + full **App Category Editor** right from the App Drawer.
- **Adaptive LTPO Refresh Rate (Galaxy S23)**: Automatically scales to **24Hz** when idling on Home, **60Hz** while typing/scribbling, and **120Hz** while scrolling or navigating.

---

## Credits & Attribution

- **Dhirendra Bhatta** ([@dhirendrabhatta29-lab](https://github.com/dhirendrabhatta29-lab)) — Project Creator, Design Direction & Product Maintainer of **Aether Launcher**.
- **Antigravity (Google DeepMind)** — AI Engineering, Architecture, UI/UX Redesign, Live Blur Engine, Gemini AI Integration & Build Co-Creator.
- **AurelioMo** ([AurelioMo/glass-ui](https://github.com/AurelioMo/glass-ui)) — Liquid Glass & Glassmorphism design inspiration.
- **Amal S Nair** ([amalsnair535/noma-Launcher](https://github.com/amalsnair535/noma-Launcher)) — Original open-source minimalist launcher foundation.

---

## Building from Source

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

APK releases are published directly in [GitHub Releases](https://github.com/dhirendrabhatta29-lab/noma-Launcher-private/releases).
