# Privacy Policy for GloveBox

**Effective Date:** December 15, 2026

GloveBox ("Smart Brain for Your Bike") is an **offline-first** Android application designed to keep all of your vehicle records, fuel logs, service history, and personal road documents private on your device.

## 1. Data Storage
- All fuel entries, odometer readings, service records, PUC records, wear-part care logs, and vehicle profile settings are stored **locally on your device** in an app-private SQLite Room database and Preferences DataStore.
- Captured document photos (RC, Insurance, Driving Licence, PUC, Service Bills) and uploaded PDFs are copied to **app-private storage** (`filesDir/vault/` and `filesDir/scans/`) and are never uploaded to any developer server.

## 2. Offline OCR & Document Scanning
- Receipt, fuel pump display, odometer, UPI payment screenshot, and PDF OCR scanning run **100% locally on-device** using Google ML Kit on-device text recognition / document scanner and Android's native `PdfRenderer`.
- No cloud server receives your fuel photos or vehicle documents during offline scanning.

## 3. Optional Smart AI Scan (User-Supplied Gemini Key)
- GloveBox provides an optional **Smart AI Scan** setting where you may paste your own personal Google Gemini API key.
- If and only if you configure your own API key **and** explicitly tap **"Retry with Gemini AI"**, the selected fuel/odometer image(s) are sent directly from your device to Google's Gemini API using your own key. If left blank, no network AI calls are made.

## 4. Analytics, Ads & Third-Party Sharing
- **Zero ads**, **zero tracking SDKs**, and **zero analytics/telemetry**.
- You control your data at any time via **JSON Backup / Restore** and **CSV Export** in Profile & Settings.
