## Summary

- What changed and why:
- Affected platforms:
  - [ ] Android Phone / Tablet (`phone` flavor)
  - [ ] Wear OS Smart Watch (`watch` flavor)
  - [ ] Electron Desktop (`desktop/`)
  - [ ] Documentation / CI (`.github/`, `docs/`, `README.md`)

## Design & Code Quality Checklist

- [ ] **Zero emojis**: verified no emojis or dingbats (`U+1F300-1FAFF`, `U+2600-27BF`, `U+1F1E6-1F1FF`, `U+FE0F`) in touched files.
- [ ] **Monochrome aesthetic**: follows `#000000` / `#FFFFFF` palette with `#E55353` reserved for weekends, overdue items, risk alerts, and errors.
- [ ] **Kotlin 1.8 compatibility** (Android): no `data object` or newer Kotlin syntax; R8 `@Keep` preserved on Gson models.
- [ ] **Security & privacy**: no plaintext token logging, Electron SSRF allowlist and `contextIsolation` preserved, no `REQUEST_INSTALL_PACKAGES` added to `watch` flavor.

## Verification Performed

- [ ] Android unit tests: `./gradlew testPhoneDebugUnitTest testWatchDebugUnitTest`
- [ ] Android builds: `assemblePhoneDebug` / `assembleWatchDebug` (or release builds)
- [ ] Desktop check: `cd desktop && npm run check`
- [ ] Desktop smoke test: `electron . --smoke-test --no-sandbox`
- [ ] Documentation updated (`README.md` / `CHANGELOG.md` / `docs/`) where user-facing behavior changed.

## Screenshots or Evidence (Optional)

Attach redacted screenshots or command output summary if UI or build outputs changed.
