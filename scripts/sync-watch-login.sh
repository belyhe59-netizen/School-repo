#!/usr/bin/env bash
set -euo pipefail

if [ -n "${ADB:-}" ]; then
  ADB_BIN="$ADB"
elif [ -x "/home/mark/Android/Sdk/platform-tools/adb" ]; then
  ADB_BIN="/home/mark/Android/Sdk/platform-tools/adb"
elif command -v adb >/dev/null 2>&1; then
  ADB_BIN="$(command -v adb)"
else
  echo "Не найден adb. Укажите путь через ADB=/path/to/adb." >&2
  exit 1
fi

SERIAL="${1:-}"
AUTH_FILE="${AUTH_FILE:-${HOME}/.config/myschool-clean-desktop/auth.json}"
WATCH_PKG="ru.myschool.clean.wear"

if [ ! -f "$AUTH_FILE" ]; then
  echo "Не найден файл сессии ПК-версии: $AUTH_FILE" >&2
  echo "Сначала войдите в MySchool Clean на ПК." >&2
  exit 1
fi

if [ -z "$SERIAL" ]; then
  SERIAL=$("$ADB_BIN" devices | awk 'NR>1 && $2=="device" {print $1; exit}')
fi

if [ -z "$SERIAL" ]; then
  echo "Часы не подключены по ADB. Подключите их: adb connect <IP_ЧАСОВ>:5555" >&2
  exit 1
fi

if ! "$ADB_BIN" -s "$SERIAL" shell pm list packages "$WATCH_PKG" | grep -q "$WATCH_PKG"; then
  echo "Пакет $WATCH_PKG не установлен на устройстве $SERIAL." >&2
  exit 1
fi

"$ADB_BIN" -s "$SERIAL" logcat -c || true

python3 - "$ADB_BIN" "$SERIAL" "$AUTH_FILE" "$WATCH_PKG" <<'PY'
import json, pathlib, re, subprocess, sys, urllib.parse

adb, serial, auth_file, watch_pkg = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
data = json.loads(pathlib.Path(auth_file).read_text(encoding="utf-8"))
token = str(data.get("token") or "").strip()
raw_diary = str(data.get("diary") or "mosreg").strip().lower()
diary = "mes" if raw_diary in ("mes", "mos", "mosru") else "myschool"

if not token or token.startswith("enc:") or len(token.split(".")) != 3:
    print("В auth.json нет открытого JWT-токена (возможно, вход в демо или зашифровано).", file=sys.stderr)
    sys.exit(1)

uri = f"myschoolwatch://auth?diary={diary}&token={urllib.parse.quote(token, safe='.-_')}"
remote_cmd = f"am start -W -a android.intent.action.VIEW -n {watch_pkg}/org.bxkr.octodiary.MainActivity -d '{uri}'"

proc = subprocess.run([adb, "-s", serial, "shell", remote_cmd], capture_output=True, text=True)
out = re.sub(r"token=[^'\"&\s}]+", "token=[REDACTED]", (proc.stdout or "") + (proc.stderr or ""))
print(out.strip())
sys.exit(proc.returncode)
PY
