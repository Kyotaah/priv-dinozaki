<div align="center">

# Dinozaki

**A Dynamic Island for Android, built for XOS and Android 16.**

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)
![Package](https://img.shields.io/badge/package-com.kyotaah.dinozaki-0A84FF)

</div>

A small capsule sits over your camera cutout and stretches into live cards for music, calls, timers, notifications and more. Everything is tweakable from an iOS-style settings app with frosted glass bars.

## Highlights

- Lyrics Room: full-screen word-synced lyrics, tap a line to seek, ambient light that follows the beat.
- Privacy dot inside the capsule for camera, microphone and location, with the app name.
- Bubbles you can drag anywhere and merge back into the pill.
- Ad-blocking browser with EasyList / EasyPrivacy filters.
- Gooey, glassy touch response and a lot of colour and size options.

## Features

| Area | What you get |
|------|--------------|
| Music | Artwork, equalizer, glow, synced lyrics, switching between players |
| Notifications | Reply cards, compact pills, per-app styles, a read-later inbox |
| Live activities | Timers, stopwatch, downloads, navigation, calls, payments, charging |
| Privacy | Camera, mic and location dots; face unlock and lock-screen camera ignored |
| Looks | Glass and liquid effects, fonts, colours, landscape layouts |
| Extras | Optional LSPosed status-bar fade, Face-ID-style card via Shizuku |

## Install

1. Download the latest APK from the Releases page (or a CI artifact) and install it.
2. Open Dinozaki and finish the short setup.
3. Turn on the Accessibility service so the island can draw over other apps.
4. On XOS / Transsion phones, allow auto-start and exempt the app from battery limits.

## Gestures

- Tap the capsule to expand it, swipe to dismiss a card.
- Long-press for quick actions; drag the second bubble to move or merge it.
- Pull down on the capsule to open the expanded view.

## Settings

Four tabs: Home, Features, Appearance and About. The search box jumps straight to the setting you pick, and every screen can be reset on its own. Settings can be exported as a backup.

## How it works

An accessibility service owns a few overlay windows. Media sessions, notifications and system callbacks feed one event bus, and Jetpack Compose draws the cards on top of it.

## Build

Needs JDK 17 and Android SDK 36.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`. Pushing also builds it in CI. Tags starting with `v` build a signed release; keys come from CI secrets (see [release signing](docs/release-signing.md)).

## Project layout

| Path | Contents |
|------|----------|
| `app/src/main/java/com/kyotaah/dinozaki/island` | Capsule, cards, effects |
| `.../service` | Accessibility service, media, notifications, privacy monitor |
| `.../ui` | Settings app and Lyrics Room |
| `.../lyrics` | Lyric providers and word-sync |
| `.../browser` | Ad-blocking browser |
| `.../face` | Optional face-unlock card |

## Credits

Dinozaki grew out of an earlier open-source Dynamic Island project and uses third-party components. Their notices are in [NOTICE](NOTICE), `docs/licenses/` and `app/src/main/assets/third-party/`; please keep them when redistributing.
