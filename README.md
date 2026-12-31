# Dinozaki

A Dynamic-Island-style overlay for Android, tuned for XOS (Infinix / Transsion) and working on any Android 8.0+ phone. A capsule sits over the camera and grows into live cards for whatever is happening on the phone.

## What it does

- **Music** – artwork, equalizer, ambient light that rises with the beat, word-synced lyrics, and a full-screen **Lyrics Room** with its own layouts, backgrounds and tap-to-seek lyrics.
- **Notifications** – message cards with replies, compact pills, per-app styles, and a "read later" inbox.
- **Live activities** – timers, stopwatch, downloads, navigation, calls, payments, charging and system events.
- **Privacy indicators** – a dot inside the capsule for camera, microphone and location use, with the app that used it. Face unlock and lock-screen camera use are ignored.
- **Bubbles** – a second activity pops out beside the capsule; drag it anywhere, and drop it near the pill to merge it back.
- **Looks** – glass and liquid effects, gooey touch response, colours, fonts, sizes and landscape support.
- **Ad-blocking browser** – a small built-in browser that blocks ad and tracker requests and pop-ups (EasyList / EasyPrivacy filters).
- **Optional extras** – LSPosed module for a real status-bar fade; Face-ID-style unlock card (needs Shizuku).

## Requirements

- Android 8.0 (API 26) or newer. Android 13+ recommended.
- The Accessibility service must be enabled for the island to draw over other apps.

## Build

Needs JDK 17 and the Android SDK 36.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. Pushing to the repository also builds it in CI.

## Releases and updates

Pushing a `v*` tag builds and signs a release APK (`Dinozaki.apk`) used by the in-app updater. Signing keys are supplied as CI secrets and are never stored in the repository; see [release signing](docs/release-signing.md). Export a settings backup from the app before switching signing keys or reinstalling.

## Project layout

| Path | Contents |
|------|----------|
| `app/src/main/java/com/kyotaah/dinozaki/island` | The overlay: capsule, cards, effects |
| `.../service` | Accessibility service, notifications, media, privacy monitor |
| `.../ui` | The settings app and the Lyrics Room |
| `.../lyrics` | Lyric providers and word-sync engine |
| `.../browser` | The ad-blocking browser |
| `.../face` | Optional face-unlock card |
| `xposed-stub` | Compile-time stubs for the optional LSPosed module |

## Attribution and licenses

Dinozaki builds on an earlier open-source Dynamic Island project and bundles third-party components. Their notices and licenses are listed in [NOTICE](NOTICE), `docs/licenses/` and `app/src/main/assets/third-party/`. Keep them when you modify or redistribute this project.
