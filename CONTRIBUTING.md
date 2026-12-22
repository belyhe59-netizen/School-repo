# Contributing to MySchool Clean

Thank you for your interest in contributing to **MySchool Clean** (`blinoed-UWU/myschool-clean`).

MySchool Clean is a cross-platform monochrome client for Moscow Electronic School (`school.mos.ru`) and MySchool Moscow Region (`authedu.mosreg.ru`), targeting **Android Phones & Tablets**, **Wear OS Smart Watches**, and **Desktop (Linux, Windows, macOS)**.

---

## Core Design & Engineering Rules

All contributions are expected to adhere to these non-negotiable standards:

1. **Zero Emojis Anywhere**
   - Do not use emojis or pictographic dingbats (`U+1F300-U+1FAFF`, `U+2600-U+27BF`, `U+1F1E6-U+1F1FF`, `U+FE0F`) in code, comments, XML resources, SVG assets, workflows, or documentation.
   - This rule is strictly enforced by `.github/workflows/android-ci.yml` on every push and pull request.
2. **Pure Monochrome Aesthetic**
   - Base surfaces: pure AMOLED black `#000000` and crisp white `#FFFFFF` (with clean grayscale hierarchy).
   - Semantic accent: `#E55353` is reserved exclusively for weekends, holidays, overdue homework, grade risk warnings, and error states.
   - No decorative clutter, no ads, no analytics, and no trackers.
3. **Android Compatibility Constraints**
   - **JDK 21** for Gradle execution; **Kotlin 1.8** target syntax (use `object`, never `data object`).
   - Preserve `@Keep` / ProGuard rules on Gson network and cache models so R8 release minification (`isMinifyEnabled = true`) never strips serialized fields.
   - Respect product flavor separation:
     - `phone` (`ru.myschool.clean`) — phones, compact displays, and tablets.
     - `watch` (`ru.myschool.clean.wear`) — standalone round Wear OS watches (`android.hardware.type.watch`, no `REQUEST_INSTALL_PACKAGES`, no `FileProvider`, crash-safe without WebView).
4. **Desktop Security & Reliability**
   - Keep `contextIsolation: true` and `nodeIntegration: false` in Electron `BrowserWindow`.
   - Never relax the HTTPS SSRF host allowlist in `desktop/main.js` or bypass HTML escaping on untrusted API strings.

---

## Repository Structure

```text
app/src/main/java/org/bxkr/octodiary/
  domain/          Pure Kotlin business logic engines (unit-tested on JVM)
  network/         Portal APIs, OkHttp routing, DNS resilience, token refresh
  models/          Gson API & cache models
  security/        Android Keystore AES-256/GCM token storage
  screens/         Jetpack Compose screens (phone, tablet, adaptive watch hooks)
  components/      Reusable UI components and categorized settings dialogs
  ui/              Nothing monochrome theme, adaptive layout metrics, 3D/motion
  watch/           Wear OS round shell, chronograph, grade simulator, LAN pairing
  widget/          Android home-screen Glance widgets
  work/            WorkManager background sync
app/src/phone/     Phone-flavor manifest (updater permission & FileProvider)
app/src/watch/     Watch-flavor manifest, theme, and strings
app/src/test/      JVM JUnit tests across both flavors
desktop/           Electron app (main.js, preload.js, src/, arch/PKGBUILD)
docs/              Monochrome SVG assets and technical documentation
scripts/           Helper scripts (e.g. ADB watch login sync)
.github/           CI/CD workflows, issue forms, and PR template
```

---

## Local Development & Verification

### Android (Phone + Wear OS Watch)

Requirements: JDK 21 and Android SDK (compileSdk 36, minSdk 26).

```bash
# Run JVM unit tests for both product flavors
./gradlew testPhoneDebugUnitTest testWatchDebugUnitTest --no-daemon

# Build debug APKs for both flavors
./gradlew assemblePhoneDebug assembleWatchDebug --no-daemon

# Build release APKs (requires keystore.properties for release signing)
./gradlew assemblePhoneRelease assembleWatchRelease \
  -x lintVitalAnalyzePhoneRelease -x lintVitalPhoneRelease \
  -x lintVitalAnalyzeWatchRelease -x lintVitalWatchRelease --no-daemon
```

When developing offline with a populated Gradle cache, append `--offline`.

### Electron Desktop

Requirements: Node.js 20+ (or system `electron` binary on Arch Linux).

```bash
cd desktop

# Verify JavaScript syntax across all desktop modules
npm run check

# Run automated headless Electron smoke test (demo mode + security checks)
npx electron . --smoke-test --no-sandbox

# Package installers
npm run build:linux   # AppImage + .deb
npm run build:win     # portable .exe + NSIS Setup .exe
npm run build:mac     # macOS .dmg
```

---

## Submitting a Pull Request

1. Fork the repository and branch from `main` using a descriptive name (`feat/...`, `fix/...`, `docs/...`, `ci/...`).
2. Keep pull requests focused on a single concern and write unit tests for domain logic or bug fixes.
3. Run the verification commands above and confirm zero emoji violations.
4. Fill out `.github/PULL_REQUEST_TEMPLATE.md` clearly, including redacted screenshots for visual changes.
5. Never commit keystores, `keystore.properties`, personal tokens, or real student API dumps.
