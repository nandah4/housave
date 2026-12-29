<div align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_brand_logo.png" alt="Housave logo" width="112" />
  <h1>Housave</h1>
  <p><strong>Remember exactly where everything lives at home.</strong></p>
  <p>A local-first Android inventory app for logging important belongings, nesting multi-level storage locations, printing container QR labels, and tracking restocks and expiry dates without a cloud account.</p>
</div>

---

## Why Housave

Most household searches fail for two everyday reasons:

- **Spontaneous misplacement:** setting down keys, vehicle documents, passports, or chargers while tired or in a hurry, then forgetting where they landed.
- **Micro-location blind spots:** remembering the room, yet forgetting the exact cabinet, shelf, drawer, or storage box inside it.

Housave keeps a fast, private map of your home on your phone so you can record where something goes in seconds and find it back just as quickly.

---

## Key Features

### Frictionless Quick Add
- Log an item with only **name** and **location**, plus optional item and context photos (captured directly with the camera or picked from your gallery).
- Optional details (quantity, minimum stock, unit, consumable flag, category, purchase date, expiry date, and notes) stay tucked inside a collapsible **Additional** section so everyday logging stays fast.

### Multi-Level Micro-Locations
- Organize storage as deep as your home needs: `Room > Furniture > Container > Spot`.
- Create rooms or sub-locations directly from the **Location Picker** while adding or moving an item.
- Clickable breadcrumbs let you jump between parent rooms and nested containers.
- Renaming or moving a parent location updates all descendant paths safely while preventing circular moves.
- Permanent deletion shows a confirmation dialog listing exact sub-location and item counts before removing records and stored photos.

### Instant Search, Filters, and Pinned Essentials
- Real-time offline search across item names, notes, location paths, and categories via SQLite FTS4.
- Filter by category, stock status, expiry window, or sort order.
- Pin essential items (passports, keys, documents) to keep them at the top of **Home** with their latest location.

### Quick Move and Location History
- Move an item from **Home**, **Restock & Expiry**, or **Item Detail** in one tap using the tree picker, location search, or QR scan.
- Every move updates the item location, records a **Last Seen** history snapshot, and offers **Undo** from the snackbar.

### Container QR Labels and Scanner
- Generate unique `HS-LOC-*` QR labels for rooms, drawers, or storage boxes with a summary of what is inside.
- **Save PNG** directly to your gallery or **Print / Export PDF** via Android `PrintManager`.
- Scan a container label with the built-in CameraX + ML Kit scanner to open its contents immediately, pick a location while adding an item, or choose a destination during Quick Move.

### Restock Tracking and Expiry Reminders
- Track consumable items with inline `-` / `+` steppers; items automatically appear in **Need to Buy** when stock reaches `0` or your minimum threshold.
- Set purchase and expiry dates to schedule local `WorkManager` reminders (30, 7, and 1 day before expiry at 09:00 AM, plus your chosen default reminder offset).
- Manage custom categories with icons and muted accent colors.

### Local-First Privacy and ZIP Backup
- Zero accounts, zero subscriptions, and zero required servers. All records and WebP-compressed photos remain on your device.
- Export your entire SQLite database and media folder into a single portable `.zip` archive via Android Storage Access Framework (SAF), and restore it anytime with archive validation, checksum checks, and automatic rollback protection.

### Home Screen Widget
- Jetpack Glance widget providing instant shortcuts for **Search**, **Add Item**, and **Scan QR**, alongside your live **Pinned Essentials**.

---

## Tech Overview

| Layer | Technologies |
| :--- | :--- |
| **Platform** | Native Android (`minSdk 26`, Kotlin, Jetpack Compose, Material 3) |
| **Architecture** | Clean Architecture (pure Kotlin `domain`), MVVM + Unidirectional Data Flow, Hilt + KSP |
| **Local Data** | Room + SQLite FTS4, Jetpack DataStore (Preferences), internal WebP media storage |
| **Media & QR** | CameraX, Android Photo Picker, Coil 3, ML Kit Barcode Scanning, ZXing Core, `PrintManager` |
| **Background & Widget** | WorkManager (`HiltWorker`), NotificationCompat, Jetpack Glance |
| **Logging & Tests** | Timber (`AppLogger`), JUnit, MockK, Turbine, Coroutines Test |

---

## Getting Started

1. Clone this repository and open it in **Android Studio** (JDK 17+ / bundled JBR).
2. Let Gradle sync using the version catalog in `gradle/libs.versions.toml`.
3. Run the app on a physical device or emulator running **Android 8.0 (API 26)** or newer.

### Common Commands

```bash
# Build debug APK
./gradlew assembleDebug

# Run unit tests
./gradlew testDebugUnitTest
```

---

## Roadmap

Planned for future releases beyond MVP v1.0:

- **v1.1:** Optional Google Drive backup (`appDataFolder`), item-level QR labels (`HS-ITM-*`) and retail barcodes, Dark Mode.
- **v2.0:** Interactive 2D Room Canvas, shared households, and optional smart auto-fill.

---

## License

All rights reserved.
