# GloveBox — Smart Brain for Your Bike

An **offline-first**, lightweight (~3 MB) Android garage & mileage companion for scooters and motorcycles built with Jetpack Compose, Material 3, Room, DataStore, WorkManager, and on-device ML Kit OCR.

![GloveBox Home, Fuel Log & Scan](mockups/mockup_sheet_1_home_fuel_scan.jpg)
![GloveBox Service, Dickey Vault, Guide & Settings](mockups/mockup_sheet_2_service_dickey_profile.jpg)

---

## Key Features

- **Multi-Photo Fuel Scanner (Offline First):**
  - Select up to **4 photos in one batch** (Petrol pump bill + Odometer cluster + UPI/BHIM screenshot + Dispenser LCD) to auto-fill Date/Time, Odometer, Liters, Amount, Rate/L, Invoice/UPI Ref, and Station name.
  - Supports **analog mechanical scooter odometers** (reconstructs spaced drum digits like `4 1 8 4 8 6` → `41848.6`), **printed pump memos**, **dispenser LCDs**, and **UPI payment receipts** (ignoring loan ad banners and dial markings).
  - Optional fallback to your own **Gemini API key** (`Smart AI Scan`) if desired.
- **Accurate Mileage Formulas (`Last Fill Unused` + `Tank-to-Tank`):**
  - Default **`Last Fill Unused`** excludes your latest tank fill from burned fuel until the next odometer reading is logged, with a 1-tap toggle in **Defaults & Preferences** to switch to **Tank-to-Tank (Top-Up)** anytime.
- **Smart Wear-Part Health & Predictive ETA:**
  - Tracks **Engine Oil**, **Air Filter**, **Brakes**, **Spark Plug**, **CVT V-Belt / Chain Kit**, **Gear Oil / Chain Lube**, **12V Battery**, and **Tyre Air** with color-coded health bars (`0–100%`) and **km/day pace-based ETA predictions** across Home, Service, and Care.
  - Automatically syncs Oil/Filter/Brakes baselines from your logged Periodic Service records.
- **Dickey Vault (Front + Back + Offline PDF OCR + Zoom):**
  - Capture **both Front & Back sides** for **RC Book** and **Driving Licence**, or **upload PDF files** (e.g., Insurance policy PDFs, PUC, Service bills) using Android's native `PdfRenderer` + ML Kit OCR to extract Owner Name, Chassis/Engine No., Insurer, Policy Type, IDV, Premium, Blood Group, Vehicle Class, and Expiry dates.
  - Full-screen **pinch-to-zoom, pan & double-tap viewer** with `- / + / Fit` controls and Side Switcher.
  - Automatically syncs extracted RC details (`Reg No.`, `Owner Name`, `Model`, `Mfg. Year`) into your Bike Brain profile.
- **Notifications, Backups & Home Screen Widgets:**
  - 4 dark obsidian/champagne Home Screen widgets (**Fuel & Mileage**, **Service & PUC**, **Dickey Vault**, **Smart Brain Compact**).
  - Offline WorkManager notifications for Service, PUC, Insurance, RC, DL, and fuel check-ins.
  - Full **CSV Export** and **JSON Backup / Restore**.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3 (Edge-to-Edge)
- **Persistence:** Room (`diolog.db` with explicit migrations `1→2→3`), Jetpack Preferences DataStore
- **Background & Widgets:** WorkManager, Android AppWidgetProvider
- **On-Device Vision & PDF:** `play-services-mlkit-text-recognition`, `play-services-mlkit-document-scanner`, native `android.graphics.pdf.PdfRenderer`, `ExifInterface`
- **APK Footprint:** `< 3.2 MB` (`arm64-v8a` + R8 minification & resource shrinking)

---

## Build & Run Locally

### Prerequisites
- Android Studio Ladybug / Meerkat or JDK 17 + Android SDK 35

### Run Unit Tests
```bash
./gradlew testDebugUnitTest --no-daemon
```

### Build Release APK
```bash
./gradlew assembleRelease --no-daemon
```
*(Output APK: `app/build/outputs/apk/release/app-release.apk`)*

### Optional: Sign Release Builds With Your Own Keystore
1. Copy `keystore.properties.example` to `keystore.properties` (kept out of Git via `.gitignore`).
2. Fill in your `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.
3. Run `./gradlew assembleRelease` (or `./gradlew bundleRelease` for Play Store `.aab`).

If `keystore.properties` is not present, Gradle safely falls back to debug signing so local builds and PR checks still succeed out of the box.

---

## Privacy

All data, scans, PDFs, and reminders stay **100% offline on your device**. See [PRIVACY.md](PRIVACY.md).

## License

Licensed under the [MIT License](LICENSE).
