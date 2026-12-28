# Thrux Watch Studio

An offline-first Android smartwatch customisation studio built for the **GOBOULT Thrux** (360 × 360 circular HD display, Bluetooth 5.2, companion app **GOBOULT Fit**).

## Features

- **360 × 360 Watch-Face Editor** — Drag-and-drop canvas with custom images, digital & analog clocks, date/day, battery indicator, shapes, dial ticks, custom text, layers, typography, color swatches, 40-step undo/redo, and live preview.
- **Theme Library & Presets** — Pre-seeded Minimalist, Futuristic, Military, Analog, and Digital themes stored locally via Room Database.
- **Import / Export (SAF)** — Export full `360×360` PNG previews, `360×360` PNG/JPEG wallpapers formatted for **GOBOULT Fit**, editable `.json` projects, and `.tws` ZIP bundles.
- **BLE Device Manager & Diagnostics** — Real Android BLE scanning, connection monitoring, GATT service/characteristic discovery, `0x180A` Device Information & `0x180F` Battery Level reads, and live diagnostic log.
- **Verified Compatibility Matrix** — Separates confirmed hardware specs from unsupported proprietary BLE watch-face pushing and closed RTOS firmware limitations.

## Download APK

Pre-built Android APKs are generated automatically via GitHub Actions and attached to the [Releases](../../releases) page.

## GOBOULT Thrux Quick Summary

| Property | Status |
| :--- | :--- |
| Display | 1.39" circular, **360 × 360 px** |
| Bluetooth | Bluetooth 5.2 (dual-mode; manuals report pairing name `Smartwatch RP`) |
| Direct BLE watch-face push | **Unsupported** (closed proprietary protocol; no public API/SDK) |
| Custom watch-face workflow | Export `360×360` PNG/JPEG wallpaper → import in **GOBOULT Fit** |

See [docs/COMPATIBILITY_REPORT.md](docs/COMPATIBILITY_REPORT.md), [docs/INSTALLATION_GUIDE.md](docs/INSTALLATION_GUIDE.md), and [docs/HARDWARE_TESTING_GUIDE.md](docs/HARDWARE_TESTING_GUIDE.md) for details.

## Build Locally

Open the project folder in **Android Studio** (JDK 17 bundled) and run **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
