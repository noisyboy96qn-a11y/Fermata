# YouTube Car Personal — APK analysis and architecture

## Scope chosen

- Rebuild the YouTubeCar-v17-Personal experience as a new application.
- Keep the useful WebView runtime behavior from Fermata.
- Support phone layouts and an automotive / wide-screen layout.
- Keep the original Fermata application available in this repository; the custom app is a separate Gradle application module.

## Reference APK facts

Inspected file: `YoutubeCar-v17-Personal.apk`

| Item | Observed value |
|---|---|
| App label | YouTube Car |
| Version | 0.1.1 |
| Manifest application ID | `com.ltdat.ytcar` |
| DEX source namespace | `com.otonoj1301.ytcar` |
| minSdk | 28 (Android 9) |
| targetSdk | 36 |
| compileSdk | 37 |
| DEX files | `classes.dex`, `classes2.dex`, `classes3.dex` |
| Primary DEX size | 7,490,336 bytes |
| Main activity | `com.otonoj1301.ytcar.MainActivity` |
| Media service | `com.otonoj1301.ytcar.media.PlaybackService` |
| Automotive activity | `com.otonoj1301.ytcar.car.YTCarActivity` |
| Automotive service | `com.otonoj1301.ytcar.car.YTCarService` |

The APK manifest declares Internet/network, microphone, audio settings, notification, foreground media playback, wake-lock and legacy storage/phone permissions. It declares a non-required microphone feature, a media-button receiver, and a foreground service with the mediaPlayback type. Its automotive service advertises the Google Play Services car projection categories.

The APK contains an embedded reference image for the phone experience. It shows a vertical app rail, YouTube content in the main region, and a Waze/navigation region alongside it on a wide display. The resource tree also contains layouts for phone home, player, account, gesture settings, media-button settings, site launcher items, and car bookmark items.

## Application components discovered from DEX

| Layer | Reference classes |
|---|---|
| App shell | `MainActivity`, `AccountActivity`, `OpenPlayerActivity` |
| Web / playback UI | `PlaybackWebView`, `PlayerScreen`, `PlayerLayout` |
| Automotive | `YTCarActivity`, `YTCarService`, `CarViewRouter`, `CarTextInput` |
| Media | `PlaybackService`, `PlayerSnapshot`, `ArtworkLoader`, `ArtworkProvider` |
| Bookmark / state | `BookmarkStore`, `BookmarkFaviconLoader`, `ViewStateStore`, `PositionRestore` |
| Remote controls | `MediaButtonHelper`, `MediaButtonSettingsActivity` |
| Voice | `VoiceController`, `VoiceCommandParser`, `VoiceCuePlayer` |
| Personalization | `GesturePreferences`, `GestureSettingsActivity`, `PlaybackPreferences` |
| Navigation integration | `WazeBubbleView`, `WazeModClient`, `WazeOverlayPreferences` |
| Account / policy | `AccountStore`, `ActivationClient`, `ActivationGate`, `TermsAcceptance` |

This is an inventory-based analysis of the APK's manifest, DEX class names, strings and packaged resources. It is not a source-level decompilation of the third-party APK. Exact method behavior and pixel-perfect parity still require runtime screenshots/tests and implementation work.

## Fermata source findings

The original Fermata WebView implementation is in:

- `modules/web/src/main/java/me/aap/fermata/addon/web/FermataWebView.java`
- `modules/web/src/main/java/me/aap/fermata/addon/web/FermataWebClient.java`
- `modules/web/src/main/java/me/aap/fermata/addon/web/FermataChromeClient.java`
- `modules/web/src/main/java/me/aap/fermata/addon/web/FermataJsInterface.java`

The original `FermataWebView` configures JavaScript, DOM/database storage, cookies, zoom, viewport behavior, user-agent selection, media autoplay and darkening. However, the class is not standalone: it directly references `WebBrowserAddon`, `MainActivityDelegate`, `FermataActivity`, Fermata preferences, toolbar mediators and app-specific keyboard handling.

Therefore the new `:ytcar-webengine` module extracts the browser-runtime responsibilities while removing those Fermata UI/addon dependencies. The new engine intentionally does not reuse Fermata's app-specific JavaScript bridge or toolbar code.

## New Gradle modules

### `:ytcar-webengine`

A standalone Android library containing `me.aap.fermata.webengine.FermataWebView`.

Responsibilities:
- WebView settings and cookie behavior.
- HTTPS/HTTP navigation.
- External URI routing for standard schemes.
- SSL error cancellation.
- HTML5 full-screen video handling.
- No Fermata Activity, addon, preference-store or toolbar imports.

### `:ytcar`

A standalone Android application with application ID `com.ltdat.ytcar.custom` for development isolation.

Responsibilities:
- Phone navigation rail and YouTube home.
- TV360 and VTVgo shortcuts observed in the reference APK.
- Bookmarks stored in app preferences.
- Wide-screen YouTube/navigation split layout.
- Full-screen video host container.
- Waze launch handoff (not an embedded Waze map yet).

The application ID is deliberately suffixed so the development build can coexist with the reference application. To replace an existing install, change the app ID deliberately and sign with the required certificate; Android will reject an in-place update signed by a different key.

## Planned architecture after the scaffold

```text
ytcar (application)
  ui/phone
    MainActivity
    NavigationRail
    PhoneBrowserScreen
  ui/car
    YTCarActivity
    CarViewRouter
    CarTextInput
  browser
    PlaybackWebView
    YouTubePageBridge
    NavigationRules
  media
    PlaybackService
    MediaSessionController
    PlayerSnapshot
    ArtworkProvider
  data
    BookmarkStore
    ViewStateStore
    PlaybackPreferences
  voice
    VoiceController
    VoiceCommandParser
  navigation
    WazeOverlayController
  |
  +--> ytcar-webengine
         FermataWebView
         BrowserClient
         FullScreenChromeClient
```

## Implementation order

1. Stabilize the WebView engine, navigation allow-list, full-screen video and state restoration.
2. Implement browser tabs, YouTube player controls, saved position and bookmark management.
3. Implement a media controller/foreground service and bridge WebView player events to a MediaSession.
4. Implement Android Auto projection integration, media-button intents, rotary/D-pad navigation and car text input.
5. Implement the Waze overlay only through supported integration mechanisms available on the target head unit. A normal Android app cannot embed an arbitrary third-party Activity in its own view hierarchy.
6. Rebuild voice commands, gestures, activation/account flow and remaining settings after their reference behavior has been verified.

## Current scaffold limitations

- The wide-screen navigation region is currently a placeholder that launches Waze externally; it is not an embedded Waze surface.
- Voice commands are not implemented yet.
- MediaSession / background playback service is not implemented yet.
- The Android Auto projection service is not registered yet; the layout is a responsive wide-screen shell, not yet a working Android Auto projection client.
- Exact visual parity requires reference screenshots for each screen/state and device dimensions.
- This repository has not been built in an Android SDK environment during this scaffold step.
