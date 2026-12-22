# MineralVault (`com.mineralvault`)

Offline-first **Android + Kotlin Multiplatform (KMP)** Mineral & Crystal Collection Tracker with dynamic custom attributes, multi-facet filtering, CameraX multi-angle specimen capture, offline 3-tier photo galleries, ML Kit QR scanning, and built-in ZXing QR label PDF generation.

---

## Video Demo

- **[Watch Live Walkthrough (`docs/media/demo.mp4`)](docs/media/demo.mp4)** — Recorded on a Samsung Galaxy S24 (`SM_S921B`): populated catalog, multi-facet filtering (`Orthorhombic` + `LW Blue`), specimen detail with real Celestine crystal gallery + scannable QR code, full-screen preview, and live ML Kit QR scanner.

## Screenshots

| Catalog & Thumbnails | Multi-Facet Filters | Specimen Detail & QR Label |
| :---: | :---: | :---: |
| ![Catalog](docs/media/01_catalog.png) | ![Multi-Facet Filters](docs/media/02_filters.png) | ![Specimen Detail & QR](docs/media/03_specimen_detail_qr.png) |

| CameraX Capture (Daylight / UV / Macro) | Live ML Kit QR Scanner |
| :---: | :---: |
| ![CameraX Capture](docs/media/04_camera_capture.png) | ![QR Scanner](docs/media/05_qr_scanner.png) |

---

## Architecture Highlights

- **100% Offline, Zero Backend:** Local SQLDelight database (`MineralVaultDb`) with `templates`, `locations` (materialized path hierarchy), `items`, typed `item_facets` index (no EAV self-joins), `items_fts` (FTS4 full-text search), `media_assets`, and `qr_aliases`.
- **Dynamic Custom Templates:** Pre-seeded *Mineral & Crystal Specimen* template (Species, Locality, Crystal System, Mohs Hardness, Luster, UV Fluorescence, Dimensions mm, Weight g, Provenance, Acquisition Cost) rendered dynamically via Compose Material 3.
- **CameraX + 3-Tier Offline Gallery:** Photo role pills (`Daylight`, `UV-LW`, `UV-SW`, `Macro`, `Label`), EV exposure slider, multi-angle filmstrip, and automatic local `orig` / `prev` (1600px) / `thumb` (320px) + SHA-256 generation.
- **Compact QR Codes & Printable Labels:** Encodes `mv:i:<ulid>` (specimens) and `mv:l:<ulid>` (storage boxes) using ZXing, renders inline scannable QR cards, exports printable PDF labels via Android `PdfDocument` + `FileProvider`, and scans offline with ML Kit Barcode Scanning.

## Build & Run

```bash
# Run shared KMP + SQLite unit tests
./gradlew :shared:jvmTest

# Assemble Android debug APK
./gradlew :androidApp:assembleDebug

# Launch with sample mineral collection pre-seeded
adb shell am start -n com.mineralvault/.MainActivity --ez seed_demo true
```

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.

