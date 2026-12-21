# AdFree TV (research prototype)

A minimal "Brave-for-Android-TV" experiment: a full-screen WebView on YouTube with two ad-blocking layers.

1. **Network layer** (`AdBlocker.kt`): `shouldInterceptRequest` drops requests to ad hosts (doubleclick, googlesyndication, IMA SDK, ...) and YouTube ad endpoints (`/pagead/`, `/api/stats/ads`, `/ptracking`, ...).
2. **Page layer** (`assets/adblock.js`, injected at document start): strips `adPlacements`, `playerAds`, `adSlots` from player JSON (`JSON.parse` / `fetch().json()` hooks), hides ad containers, and as a fallback auto-clicks Skip / mutes / fast-forwards any ad that still plays.

Remote keys: D-pad/OK go to the YouTube TV web UI, **Back** = history back (exits at root), **Menu/Info** = toggle YouTube TV UI <-> mobile site and show the blocked-request count.

## Build

Requires Android Studio (Koala+ / JDK 17) or JDK 17 + Android SDK 34.

```
./gradlew testDebugUnitTest   # AdBlocker unit tests
./gradlew assembleDebug       # -> app/build/outputs/apk/debug/app-debug.apk
```

(Or just open the folder in Android Studio and press Run.)

## Install on your Android TV

1. TV: Settings > Device Preferences > About > tap **Build** 7 times.
2. Developer options > enable **USB debugging** (and **Network debugging** if present). Note the TV's IP (Settings > Network).
3. On your computer (same Wi-Fi): `scripts/install-to-tv.sh <TV_IP>` and accept the prompt on the TV.
   The app appears in the TV home row as **AdFree TV**.

Debugging: `chrome://inspect` on your computer after
`adb forward tcp:9222 localabstract:chrome_devtools_remote` (debug builds only).

## Known limitations (prototype)

- **Google sign-in will likely be refused** in an embedded WebView, so you browse signed-out (no subscriptions/history).
- YouTube changes its page/player internals often; the JSON field names and CSS selectors in `adblock.js` will need maintenance. Treat results as best effort, not guaranteed.
- The TV user-agent string (Tizen) decides whether YouTube serves the leanback UI. If you get the wrong UI, adjust `TV_USER_AGENT` in `MainActivity.kt`.
- Requires a TV with a reasonably current Android System WebView (document-start injection needs a recent one; there is a slower fallback).
- Blocking ads may violate YouTube's Terms of Service and deprives creators of ad revenue. This is for personal research/learning.
