#!/usr/bin/env bash
# Usage: scripts/install-to-tv.sh <TV_IP>[:5555]
# Prereq on the TV: Settings > Device Preferences > About > tap "Build" 7x,
#                   then Developer options > enable "USB debugging" / "Network debugging".
set -euo pipefail

TV="${1:?Usage: $0 <TV_IP>[:5555]}"
[[ "$TV" == *:* ]] || TV="$TV:5555"
APK="$(dirname "$0")/../app/build/outputs/apk/debug/app-debug.apk"

[[ -f "$APK" ]] || { echo "APK not found. Build first: ./gradlew assembleDebug"; exit 1; }

adb connect "$TV"   # accept the "Allow debugging?" prompt on the TV screen
adb -s "$TV" install -r "$APK"
adb -s "$TV" shell am start -n com.mejia.adsfreetv/.MainActivity
echo "Launched. Inspect logs with: adb -s $TV logcat | grep -i chromium"
echo "Remote WebView debugging: chrome://inspect (after: adb -s $TV forward tcp:9222 localabstract:chrome_devtools_remote)"
