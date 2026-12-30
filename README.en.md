<p align="center">
  <img src="design/Glance-Launcher.png" width="128" height="128" alt="Glenten app icon">
</p>

<h1 align="center">Glenten</h1>

<p align="center">
  <b>v1.5</b> · A minimal Android standby clock · Jetpack Compose
</p>

<p align="center">
  <a href="README.md">简体中文</a> · <b>English</b>
</p>

<p align="center">
  <img src="design/Glance-Landscape.png" width="760" alt="Glenten preview">
</p>

## Overview

Glenten is an Android standby clock: open it and a full-screen clock face appears, in landscape or portrait. It speaks Simplified Chinese, English and Japanese (following the system language, or set per app in system settings). The default build uses [COUI-Kit](https://github.com/ItosEO/COUI-Kit) (Android 12 / API 31+); the `-PlegacyUi` build supports Android 8.0 (API 26+).

**Installation**  Starting with v1.2, GitHub releases use a dedicated signing certificate. The package name remains `dev.standplay.preview`. Only builds signed with the same key can update in place. If you have a debug-signed build, save any local data you need before uninstalling. Uninstalling clears private app data.

## Quick start

| Gesture | Result |
| --- | --- |
| First launch | Tap the clock, select another face, and open settings in the interactive tour. Skip it or replay it in About Glenten. |
| Swipe left / right on home | Cycle through clock faces and the album; remembers your choice |
| Drag the bottom page indicator | Slide across the dots to preview multiple pages in one gesture. Lift to snap to the nearest page or tap a dot to jump there. The last dot opens the album. After three idle seconds the strip fades. Tap the screen to bring it back. |
| Swipe up on home | Open the swipe-up widget chosen in Settings (Weather by default; Stocks, Hydration, Battery, Device Battery or Recorder); swipe down to return |
| Swipe down on home | Open music playback; swipe up to return |
| Long-press a clock face | A curved band of light reveals the style picker. Swipe to browse, tap to use, gear for settings, swipe up to delete the current style |
| Long-press the album | Open the dedicated photo background editor |
| Settings → Widgets | Open Stocks, Hydration, Battery, Device Battery and Recorder pages; swipe vertically to go back |

## Clock faces

The 19 faces and full-screen photo album adapt to landscape and portrait. The original faces are Digital Clock, Analog Style, Date & Avatar, Daily Agenda, Overlay Calendar, Full Dial, City Sign, Dual Calendar, Deep Ocean and Night Red. Dual-panel faces let you assign content to each side separately. The screen stays on by default. Between 22:00 and 07:00 the window brightness drops to 9%. Day and night remember separate faces, and editing restores system brightness.

Eight animated faces follow Night Red. Brushstrokes, Afterglow, Ribbon, Liquid Neon, Halftone, Minute Reel, Dusk and Prism Dial appear in that order before the album. Long press and select Customize to pause the background or switch between English and local dates. Ribbon and Halftone show the temperature when available. Android 13 and later render the animations with runtime shaders. Earlier releases use simplified Canvas animations. Library thumbnails stay still.

The photo clock and glass surfaces on Afterglow, Liquid Neon, Halftone and Prism Dial use [AndroidLiquidGlass](third-party/android-liquid-glass/README.md). Android 13 and later support refraction. Android 12 provides blur and highlights. Older devices use a simplified appearance.

## Style editor

Four tabs: Style / Color / Font / Widgets. Tap the check to save or the cross to discard; every style is saved separately.

- The seven font choices are Black (Archivo Black), Serif (DM Serif Display), Narrow (Barlow Condensed), Mono, Light, Segment and Sans. Bundled fonts include their OFL licenses.
- Settings and editor text use the system font for Chinese, Japanese and Korean, and Google Sans Flex for Latin text and numerals. Clock faces and the album keep their selected fonts.
- Colors: ten built-in palettes; background, text and accent can be customized with a color picker (swatches, hue bar and preset chips) — no hex typing needed.
- Widgets: 12/24-hour clock, seconds, date, phone battery, name, avatar (system picker with persistable permission), today's plan, greeting, stop codes, direction icons and more, shown according to the layout.
- Add style: next to "Use this style" at the bottom of the style picker, "Add style" opens the style library: styles not yet added are added and located on tap; styles already added are located directly.
- Delete and restore: swipe up on the current style to delete it (at least one remains); add it back anytime via "Add style", or restore all deleted styles from Settings.

## Video clock

Long-press the face immediately before the album. Choose Customize → Style → Import video and select a playable local video strictly shorter than 15 seconds. Save with the check mark. The video loops silently while visible. Turn off Animate background to display a still frame. Keep the original file available.

## Photo background (album)

Long-press the album to open a dedicated editor with a live preview on the left and scrollable controls on the right.

- Picture: choose via the system file picker with persistable URI permission; switch back to the built-in glacier photo anytime.
- Choose an original Motion Photo to detect and play its embedded clip. If the clip is a separate file, use Pair video to attach it. Ordinary photos remain still.
- Preview all seven fonts live.
- Adjust the tint of the glass digits with the color picker.
- Position: bottom right, bottom left, top right, top left or center.
- Restore default style, save or cancel; cancelling writes nothing.

## Settings

Landscape uses a category list and detail pane. Portrait opens each category on its own screen.

- Display lets you choose System, Light or Dark for settings, the tutorial and editors. Clock face colors remain independent. You can also adjust keep-awake and night dimming.
- Music & Notifications: notification access, full-screen notifications, preview animation, sender and message, foreground system banner suppression request.
- Widgets: preview weather effects, jump to Weather, Stocks, Hydration, Battery, Device Battery and Recorder pages.
- Clock faces lets you restore deleted faces or jump to the album.
- About Glenten displays the version, project link and tutorial replay, and offers "Check for updates" (reads the latest GitHub Release and guides you through downloading and installing it) and "Visit website" (glenten.pages.dev, with an error icon when unreachable), plus "Licenses & attribution": filter by libraries, fonts or data, search, and tap a row for details, links and the full license text.

## Music & notifications

After granting notification access on the player page or in Settings, Glenten uses Android media sessions to show artwork, track info and playback controls. While playing, the progress bar is a Material wavy line that settles when paused; when the track changes, next flips right-to-left and previous left-to-right, and the background takes its color from the artwork. Playback stays in the original app; sessions that cannot seek disable dragging.

Foreground notifications use a two-stage animation: the source app icon appears centered on a blurred background, then shrinks and moves left to reveal the message; after about 3.5 seconds it can be tapped away while the original notification stays in the notification shade. Lock-screen, ongoing, media, group summary, call, alarm and low-importance notifications are excluded. No message history is recorded and no notification or media data is uploaded. Settings can turn off full-screen notifications, sender/message details and the foreground system banner suppression request, and can preview the notification animation.

## Weather

The first visit to Weather asks for approximate location (foreground only). Once granted it refreshes every 15 minutes, and can be refreshed manually at the bottom right. Location uses a tiered cache (fresh within 10 minutes, up to 6 hours old) and queries fused and network providers in parallel. Data comes from [Open-Meteo](https://open-meteo.com/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), non-commercial free API): current temperature, ten weather effects mapped from weather codes, day/night flag and a five-day forecast. Weather effects can be previewed offline in Settings.

## Widgets

- Swipe-up widget: choose in Settings → Widgets what opening home with an upward swipe shows; Weather is the default, with Stocks, Hydration, Battery, Device Battery and Recorder available.
- Battery: a ring progress style shared with the other widgets, using the current face palette and font for the status, large percentage and caption; data comes from the system battery broadcast.
- Stocks: Tencent minute quotes, switchable by code, refreshed every minute (API stability not guaranteed).
- Hydration: local daily log with +250, custom amount, daily goal, undo and a seven-day history.
- Device Battery: reads connected device battery over Bluetooth Classic / GATT / BLE; shows unknown when not reported, never fakes a value.
- Recorder: AAC / M4A recording with pause, resume, stop and save, playback list and export; foreground only, saved automatically when leaving the page or going to background, stored on device.

## Permissions & privacy

- `INTERNET`: weather and stock data.
- `ACCESS_COARSE_LOCATION`: approximate location in foreground only, for local weather.
- `RECORD_AUDIO`: recorder only.
- `BLUETOOTH` / `BLUETOOTH_CONNECT`: read Bluetooth device battery.
- `REQUEST_INSTALL_PACKAGES`: only used to install Glenten updates downloaded in the app.
- Notification access (Notification Listener): connect to system media sessions and show new notification animations.

Messages and notifications are shown in the foreground only and are never saved or uploaded; hydration logs and recordings stay on this device.

## License

Glenten is released under the [MIT License](LICENSE).

## Build

Environment: Android SDK 37.1, Gradle 9.6.0, Android Studio JBR.

```powershell
# Default build (COUI, API 31+): APK, unit tests, lint
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug

# Unsigned R8 release
.\gradlew.bat :app:assembleRelease

# Maintainer signing and certificate verification with the local Windows profile (PowerShell 7)
.\scripts\sign-release.ps1

# Optional debug-signed R8 build for local verification
.\gradlew.bat -PtestSigning :app:assembleRelease

# Verify video and Motion Photo playback in an isolated build on an unlocked device
.\gradlew.bat -PisolatedTest :app:connectedDebugAndroidTest

# Android 8.0+ compatibility build (legacy UI)
.\gradlew.bat -PlegacyUi :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The unsigned R8 APK is written to `app/build/outputs/apk/release/app-release-unsigned.apk`. The signing script reads local credentials and writes the signed APK, checksum and local troubleshooting map to `build/releases/v<version>/`. Keep signing credentials out of version control.

[Compose previews](app/src/main/java/dev/standplay/StandPlayPreviews.kt) · [Launcher icon](design/Glance-Launcher.png) · [Themed icon](design/Glance-Themed.png) · [Play Store icon](design/Glance-PlayStore.png) · [Preview](design/Glance-Landscape.png) · [Player design](design/Glance-Player.png)

The launcher icon uses a 108 dp canvas with the key artwork inside the central 66 dp safe zone; foreground, background and monochrome layers are native vector resources, and the launcher mask is provided by the system. Run [render-icon.ps1](design/render-icon.ps1) on Windows to re-export the previews and store icons. [Adaptive icon guidelines](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive) · [Google Play icon guidelines](https://developer.android.com/distribute/google-play/resources/icon-design-specifications)
