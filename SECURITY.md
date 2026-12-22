# Security Policy

## Supported Versions

Security fixes are backported to the current release line only.

| Version | Supported |
| --- | --- |
| `9.0.x` | Yes |
| `8.1.x` | Critical fixes only |
| `< 8.1.0` | No |

---

## Reporting a Vulnerability

**Do not open a public GitHub issue for security vulnerabilities.**

If you discover a flaw affecting token encryption, OAuth handling, Electron IPC/SSRF/XSS boundaries, or Wear OS LAN pairing:

1. Report it privately using [GitHub Security Advisories](https://github.com/blinoed-UWU/myschool-clean/security/advisories/new).
2. Include the affected platform (`phone`, `watch`, or `desktop`), app version, reproduction steps, and potential impact.
3. Redact all real JWT tokens, cookies, refresh tokens, passwords, and personal student data before sending logs.

We aim to acknowledge reports within 72 hours and coordinate a fix before public disclosure.

---

## Security Architecture Overview

MySchool Clean is a direct, zero-middleware client: your device communicates directly with official school portals over HTTPS without any third-party proxy backend.

### Credential & Token Storage
- **Android & Wear OS (`SecureTokenStore`):** Encrypts `access_token`, `mos_refresh_token`, and `client_secret` using hardware-backed `AndroidKeyStore` AES-256/GCM (`myschool_clean_auth_v1`, 12-byte IV, 128-bit authentication tag) with transparent migration from legacy plaintext entries.
- **Electron Desktop (`desktop/main.js`):** Encrypts stored auth tokens via Electron `safeStorage` (OS keychain / libsecret / DPAPI / macOS Keychain) before writing `auth.json`.
- **Single-Flight Token Refresh:** Both Android (`TokenRefreshCoordinator`) and Desktop serialize refresh requests to prevent token revocation races.

### Network & Isolation Boundaries
- **Desktop Process Isolation:** `BrowserWindow` runs with `contextIsolation: true`, `nodeIntegration: false`, external navigation blocked (`will-navigate` restricted to `file://`), and popup creation denied (`setWindowOpenHandler` returns `deny`).
- **Desktop HTTPS SSRF Allowlist & Proxy Validation:** The `api:request` IPC bridge strictly permits `https:` requests only to five official portal hosts:
  - `school.mos.ru`
  - `dnevnik.mos.ru`
  - `login.mos.ru`
  - `authedu.mosreg.ru`
  - `myschool.mosreg.ru`
  Custom proxy inputs passed to `net:set-proxy` undergo strict host validation to prevent Chromium proxy-rule injection.
- **Wear OS 1-Click LAN Pairing (`WatchPairingServer` / `WatchCompanionClient`):**
  - Runs strictly on demand when the user explicitly opens Wi-Fi login on the watch (local HTTP port `8788`).
  - Requires a freshly generated **4-digit one-time PIN** displayed on the watch screen.
  - Both Android and Desktop pairing clients validate that the target address is a private RFC 1918 LAN IPv4 address (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`) before scanning or transmitting session credentials.
  - The server shuts down automatically after pairing completes or when the screen closes.
- **Minimal Permissions & Watch Hardening:**
  - Zero advertising SDKs, zero telemetry SDKs, zero analytics.
  - The `watch` flavor (`ru.myschool.clean.wear`) removes `REQUEST_INSTALL_PACKAGES` and `FileProvider` entirely.
  - `network_security_config.xml` trusts only system CA certificates in release builds (user certificates are permitted solely in `debug-overrides`).
