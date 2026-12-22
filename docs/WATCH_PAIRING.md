# Wear OS Installation & 1-Click Wi-Fi Pairing Guide

MySchool Clean ships a dedicated standalone Wear OS build (`ru.myschool.clean.wear`, `watch` product flavor) designed for round AMOLED displays (tested on Xiaomi Watch 2, Wear OS 4 / API 34, 466x466).

Key design properties of the Watch edition:
- Works completely standalone over Wi-Fi without requiring a companion service running permanently on the phone.
- Does not require on-watch WebView or typing passwords on a tiny watch keyboard.
- Strips `REQUEST_INSTALL_PACKAGES` and `FileProvider` and disables intrusive self-update dialogs.

---

## 1. Install the Watch APK via Wireless ADB

1. On your Wear OS watch, enable Developer Options:
   - Open **Settings -> About watch -> Software version / Build number** and tap 7 times.
2. Enable **Developer options -> Wireless debugging** (and **ADB debugging**).
3. Ensure your computer (or Android ADB tool) and watch are on the **same Wi-Fi network**.
4. Pair and install `myschool-clean-watch-9.0.0.apk` from [GitHub Releases](https://github.com/blinoed-UWU/myschool-clean/releases):

```bash
# Step A: Pair once using the IP:port and 6-digit pairing code shown on the watch
adb pair <WATCH_IP>:<PAIRING_PORT>

# Step B: Connect to the main Wireless Debugging port
adb connect <WATCH_IP>:<DEBUG_PORT>

# Step C: Install the signed watch APK
adb install -r myschool-clean-watch-9.0.0.apk
```

Verify the installed package:

```bash
adb shell pm list packages ru.myschool.clean.wear
```

---

## 2. Sign In via 1-Click Wi-Fi Pairing (Recommended)

This is the fastest and safest way to sign in on Wear OS without WebView or keyboard input.

1. Launch **MySchool Watch** on your watch and tap **Wi-Fi login** (`Вход по Wi-Fi`).
2. The watch starts a temporary local HTTP server on port `8788` (or a fallback port displayed on screen) and generates a fresh **4-digit one-time PIN**.
3. On your **Android phone** or **Desktop PC** (already signed in to MySchool Clean on the same Wi-Fi network):
   - **Android Phone:** open `Настройки -> Сеть и фон -> Смарт-часы Wear OS`.
   - **Desktop PC:** open `Настройки -> Часы Wear OS`.
4. Tap **Find watch on Wi-Fi** (`Найти часы в Wi-Fi`). The client probes your local RFC 1918 subnet (`GET /ping`) to locate the watch automatically.
5. Enter the **4-digit PIN** shown on the watch screen and tap **Transfer account to watch** (`Передать аккаунт на часы`).
6. Once accepted, the watch encrypts the session token in `AndroidKeyStore` (AES-256/GCM), shuts down the pairing server automatically, and loads your schedule and marks.

---

## 3. Fallback Sign-In Methods

If your router enforces AP/client isolation or automatic discovery cannot see the watch:

### A. Local Browser Page
Open `http://<WATCH_IP>:8788` (using the IP and port shown on the watch screen) in any browser on the same Wi-Fi network, enter the 4-digit PIN, and paste either a Bearer JWT token or an OAuth redirect URL (`code=...` or `token=...`).

### B. ADB Sync Script from Linux Desktop
If you already signed in on the Linux Desktop app (with plaintext token available) and your watch is connected over ADB:

```bash
./scripts/sync-watch-login.sh
```

Or pass an explicit ADB device serial:

```bash
./scripts/sync-watch-login.sh 192.168.0.74:5555
```

The script launches the `myschoolwatch://auth` deep link directly into `ru.myschool.clean.wear` and redacts the token from terminal output.

### C. Demo Mode
Tap **Demo mode** (`Демо`) on the watch login screen to inspect the full round AMOLED interface, chronograph, and grade simulator offline without credentials.

---

## 4. Troubleshooting

| Symptom | Cause | Fix |
| --- | --- | --- |
| Watch not found during Wi-Fi scan | Phone/PC and watch are on different VLANs, mobile data is active, or router AP isolation is enabled | Connect both devices to the same 2.4/5 GHz Wi-Fi SSID, disable VPN temporarily on phone/PC, or enter `<WATCH_IP>` manually. |
| "Invalid 4-digit PIN" | PIN regenerated after reopening Wi-Fi login | Re-read the active 4-digit PIN displayed on the watch screen. |
| Network error right after waking watch | Wear OS Doze / standby DNS delay | Retry once; the watch DNS resolver automatically applies wake-backoff retries and verified IPv4 fallback while preserving TLS SNI hostnames. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Existing debug/differently signed build installed | Run `adb uninstall ru.myschool.clean.wear` before `adb install`. |
