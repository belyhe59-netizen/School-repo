# Architecture Overview

MySchool Clean is a direct, zero-middleware client suite for Moscow Electronic School (`school.mos.ru`) and MySchool Moscow Region (`authedu.mosreg.ru`). All three platforms — **Android Phone/Tablet**, **Wear OS Smart Watch**, and **Electron Desktop** — communicate directly with official portal HTTPS endpoints and store tokens encrypted locally on device.

![MySchool Clean Architecture](architecture.svg)

---

## 1. Unified Android Multi-Flavor Project (`app/`)

The Android module compiles two isolated product flavors from a shared core:

| Flavor | Application ID | Version Name | Target Form Factor | Specific Manifest / Constraints |
| --- | --- | --- | --- | --- |
| `phone` | `ru.myschool.clean` | `9.0.0` | Phones, compact screens, tablets | Includes `FileProvider` (for `.ics` export sharing and APK updates) and `REQUEST_INSTALL_PACKAGES` |
| `watch` | `ru.myschool.clean.wear` | `9.0.0-watch` | Round Wear OS 4+ AMOLED watches | Declares `android.hardware.type.watch` (required), standalone metadata, `myschoolwatch://auth` deep link; strips `REQUEST_INSTALL_PACKAGES` and `FileProvider` |

### Core Layers (`app/src/main/java/org/bxkr/octodiary/`)

- **`DataService.kt` & `DiaryCacheManager.kt`**:
  - Reactive state container (`StateFlow<DiaryUiState>`, `dataVersion`) with zero `lateinit var` fields and null-safe `currentChildOrNull()`.
  - Explicit R8-safe schema v2 offline cache (`DiaryCacheManager`) storing profile, schedule events, homeworks (`-7d..+14d`), subject/date marks, attendance/visits, rankings, and school info.
- **`domain/` (Pure JVM-Testable Engines)**:
  - `GradeRadarEngine.kt`: Quarter GPA radar with configurable rounding thresholds (`gpaFiveThreshold`, `gpaFourThreshold`), `roundGrade`, `computeOverallGpa`, cumulative weighted `computeMarkDynamics` for sparklines, and `computePeriodComparison` for period-over-period/year summaries.
  - `AcademicInsightsEngine.kt`: `extractUpcomingTests` (control works, tests, diagnostics, dictations, labs from events + homeworks) and `buildAttendanceSummary` (turnstile entries/exits + missed lesson aggregation across both MES and MySchool).
  - `IcsExporter.kt`: RFC 5545 `VCALENDAR`/`VEVENT` generator with escaped fields and FileProvider-backed `.ics` export.
  - `FocusTimerController.kt`: App-scoped background focus timer with daily session and streak persistence.
  - `ShareFormatters.kt`: Plain-text daily schedule and homework formatters.
- **`LocalNotesStore.kt` & `CustomizationPrefs.kt`**:
  - Persistent lesson notes, bell schedule slots, and `BellPreset` profiles (`STANDARD_830`, `EARLY_800`, `SHORTENED_35`, `SECOND_SHIFT_1330`, `CUSTOM`) with reactive `bellsVersion`.
  - Sanitized `@Keep` `AppCustomization` preferences (GPA rounding thresholds, dashboard module visibility, layout/visual/haptic settings, JSON config import/export).
- **`security/` & `network/`**:
  - `SecureTokenStore.kt`: Hardware-backed `AndroidKeyStore` AES-256/GCM token encryption (`myschool_clean_auth_v1`) with legacy plaintext migration.
  - `TokenRefreshCoordinator.kt`: Single-flight mutex preventing parallel 401 refresh races.
  - Resilient DNS & network routing (system, proxy, VPN bypass, and Wear OS wake-backoff retry with TLS-SNI-preserving IPv4 fallback).
- **`widget/` & `work/`**:
  - Three monochrome Jetpack Glance home-screen widgets: `StatusWidget`, `ScheduleWidget`, and `GpaWidget`.
  - `DiarySyncWorker.kt`: `WorkManager` periodic background sync (`15 / 30 / 60 / 120` min) with network constraints, notification deduplication, and widget refresh.
- **`watch/`**:
  - Round-bezel geometry shell (`WatchRoundChrome.kt`), rotary crown scrolling (`onRotaryScrollEvent`), `WatchLessonChronograph`, `WatchGradeSimulator`, `WatchQuickToolsModal`, and on-demand LAN pairing (`WatchPairingServer` + `WatchCompanionClient`).

---

## 2. Electron Desktop Architecture (`desktop/`)

The Desktop client packages a strict-isolation Electron shell (`desktop/main.js`, `desktop/preload.js`) around a lightweight monochrome renderer (`desktop/src/`):

- **Process Boundary**: `contextIsolation: true`, `nodeIntegration: false`, external navigation blocked to `file://`, and popups denied.
- **IPC Bridge (`preload.js`)**: Exposes minimal scoped channels for encrypted store I/O, OAuth/refresh, allowlisted HTTPS requests (`api:request`), validated proxy routing (`net:set-proxy`), native `.ics` save dialog (`export:save-ics`), native notifications, and LAN watch discovery/pairing (`watch:discover` / `watch:pair`).
- **SSRF & Proxy Hardening**: `api:request` rejects any URL outside HTTPS on five allowlisted hosts (`school.mos.ru`, `dnevnik.mos.ru`, `login.mos.ru`, `authedu.mosreg.ru`, `myschool.mosreg.ru`) with HTTP `403`, and `net:set-proxy` validates host inputs against Chromium proxy-rule injection.
- **Credential Encryption**: Uses OS-native Electron `safeStorage` before persisting tokens to `auth.json`.
- **Packaging**: Electron Builder targets Linux (`AppImage`, `.deb`), Windows (`portable .exe`, `NSIS Setup .exe`), macOS (`arm64 .dmg`), plus Arch Linux (`desktop/arch/PKGBUILD` using system `electron`).

---

## 3. Quality & CI Gates

- `.github/workflows/android-ci.yml`:
  - **Zero-Emoji Gate**: Python scanner across Kotlin, XML, JS, HTML, CSS, Markdown, YAML, SVG, Shell scripts, and `PKGBUILD`.
  - **Desktop Syntax Check**: `npm run check` (`node --check` on all desktop JS files).
  - **Android Verification**: JVM unit tests for both `phone` and `watch` flavors, dual-flavor APK assembly, and `aapt2 dump badging` verification confirming Watch flavor isolation.
- `.github/workflows/desktop-release.yml`:
  - Cross-platform Linux (with headless `xvfb-run` Electron smoke test), Windows, and macOS release builders with per-platform dispatch support and release artifact upload.
