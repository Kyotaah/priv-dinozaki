# Dynamic Rizaki

**An iPhone-inspired Dynamic Island for Android, with deep customization and live activity cards.**

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Version](https://img.shields.io/badge/version-1.8.0-111111)

<p align="center"><img src="docs/dynamic-rizaki-3d.png" alt="Dynamic Rizaki in 3D" width="900"></p>

Dynamic Rizaki places a compact, animated island around your phone's camera cutout. It expands into useful cards for music, messages, calls, timers, navigation, downloads, payments and system events. The appearance and behavior are configurable from the companion settings app.

<p align="center"><img src="docs/dynamic-rizaki-2d.png" alt="Dynamic Rizaki music, notification and privacy cards" width="900"></p>

*Illustrations of the island, drawn for this project; they are not screenshots.*

## What's new in 1.8

- **Dynamic Rizaki:** new name, app ID `com.kyotaah.drizaki` and a new black-hole icon with a matching themed icon.
- **iOS-style settings:** flat grouped lists, coloured icon tiles and a frosted-glass tab bar and status bar.
- **Smarter search:** pick a result and the app opens that setting and highlights it.
- **Privacy dots inside the capsule:** one merged gradient dot when several are active.
- **Lyrics Room:** tap a line to seek, number inputs, ambient light background and cleaner glow.
- **Free bubble drag:** move the second activity anywhere, in landscape too.

## Highlights

- **Music and Lyrics Room:** album artwork, playback controls, animated equalizer, ambient glow, synchronized lyrics and a full-screen lyrics experience with fine-grained timing.
- **Live notifications:** compact and expanded notification cards, quick replies, app-specific presentation and a read-later inbox.
- **Movable activity bubbles:** keep a second activity beside the island, drag it around and merge it back into the main capsule.
- **Built-in browser:** an ad-blocking browser with EasyList and EasyPrivacy filter support.
- **Games and video:** small built-in games and a video panel alongside the island experience.
- **Privacy indicators:** camera, microphone and location activity dots in the capsule.
- **Liquid Glass appearance:** glass materials, blur controls, custom colors, fonts, sizing, positioning and landscape layouts.

## Features

| Area | What Dynamic Rizaki includes |
|---|---|
| Music | Artwork, multiple-player support, playback controls, equalizer, ambient glow, lyrics and Lyrics Room |
| Notifications | Compact pills, expanded cards, quick replies, per-app rules and read-later history |
| Live activities | Calls, timers, stopwatch, alarms, downloads, navigation, payments, charging and battery status |
| System events | Wi-Fi, Bluetooth/headphones, USB, airplane mode, sound mode, Do Not Disturb and other device events |
| Privacy | Camera, microphone and location indicators; optional face-only presentation through Shizuku |
| Brief and status | Clock styles, date, steps, weather and hotspot status |
| Customization | Liquid Glass, blur, colors, fonts, capsule geometry, animations and landscape presentation |
| Extras | Ad-blocking browser, video panel, mini-games, optional LSPosed status-bar fade and settings backup |

Some capabilities depend on Android version, firmware, installed apps or device hardware. For example, flashlight strength adjustment is available only when the device exposes adjustable torch levels, and the optional face-only feature requires its separate Shizuku setup.

## Install and setup

1. Download the current Dynamic Rizaki APK from the repository's Releases page or a recent GitHub Actions artifact.
2. Install it and complete the in-app setup.
3. Enable Dynamic Rizaki's Accessibility service so it can display the island over other apps.
4. Grant notification access for media, notification, timer and download cards.
5. On XOS / Transsion devices, allow auto-start and remove battery restrictions if the system stops the service.

Other permissions are requested only for the features that need them. The app's setup screens explain each permission.

## Gestures

Tap, long-press, pull and swipe actions can be customized in **Features → Gestures**. The active gesture choices are shown in the app so they can be checked without relying on this document.

## Settings

The settings app is organized into **Home**, **Features**, **Appearance** and **About**. It includes settings search, per-screen reset controls, live previews, and export/import for settings backups.

## How it works

An Android Accessibility service manages the overlay windows. Media sessions, notifications and system callbacks feed the activity state, and Jetpack Compose renders the capsule and expanded cards. The video panel uses Android Media3 playback components.

## Build from source

Requirements: JDK 17 and Android SDK 36.

```bash
./gradlew --no-daemon --max-workers=4 testDebugUnitTest lintDebug assembleDebug
```

The debug APK is produced under `app/build/outputs/apk/debug/`. GitHub Actions also runs tests, lint and a debug build on pushes. The debug artifact is versioned as `Rizaki-debug-v1.8.0`. A version tag such as `v1.8.0` builds and signs the release asset `Rizaki.apk` using the repository's configured release secrets.

## Privacy

Most island presentation and settings processing happens locally on the device. Specific optional features contact their own services when used: lyrics providers receive track metadata, and weather requests use the selected city/location. Read the permission descriptions and in-app explanations before enabling optional features.

## Credits and notices

Dynamic Rizaki builds on an earlier Android Dynamic Island project and includes separately licensed components. Upstream attribution and the applicable third-party license texts are retained in [NOTICE](NOTICE), `docs/licenses/` and `app/src/main/assets/third-party/`. These component licenses do not automatically license the whole Dynamic Rizaki application.

Original project: Dynamic Island by Akira9021.
