# Android Auto projection diagnosis and patch

## What the reference APK actually declares

The supplied `YoutubeCar-v17-Personal.apk` was inspected directly, including its binary AndroidManifest and DEX type definitions.

Observed reference declarations:

- `com.google.android.gms.car.application` metadata points to `@xml/automotive_app_desc`.
- The descriptor contains `uses name="service"` and `uses name="projection"`.
- An exported `com.otonoj1301.ytcar.car.YTCarService` advertises both `CATEGORY_PROJECTION` and `CATEGORY_PROJECTION_OEM`.
- DEX confirms `YTCarService extends com.google.android.apps.auto.sdk.CarActivityService`.
- DEX confirms `YTCarActivity extends com.google.android.apps.auto.sdk.CarActivity`.

The first custom APK omitted all projection metadata, the automotive descriptor, the exported projection service and the CarActivity host. This was a definite manifest/integration gap; installing it with KingInstaller or Shizuku cannot compensate for components the APK does not declare.

## What this patch adds

- JitPack repository and unofficial `com.github.martoreto:aauto-sdk:v4.7` dependency.
- `res/xml/automotive_app_desc.xml` with the same legacy `service` + `projection` capabilities as the reference.
- `com.google.android.gms.car.application` and theme metadata.
- Exported `YTCarService` with the two projection categories.
- `YTCarService extends CarActivityService` and returns `YTCarActivity`.
- `YTCarActivity extends CarActivity`, hosting the same three-tab Fermata WebView engine.
- Media elements are paused when the projected activity loses foreground focus.

## Important platform limitation

This restores the same *legacy OEM projection route* used by the supplied APK. It does not make the app an officially supported Android Auto parked browser/video app.

Current Android for Cars guidance separates Android Auto from Android Automotive OS (AAOS): parked browser/video categories are not supported as ordinary Android Auto parked apps, while browsers/video have different availability on AAOS. Android Auto media apps are a separate, audio-oriented integration based on a media browser service and MediaSession. This app is a WebView/video app, so this patch deliberately does not falsely declare it as an audio-only media app.

Google Play services has also been reported to reject legacy `CATEGORY_PROJECTION` registrations during its current Android Auto app validation. That is a server/system eligibility check, not an APK installation failure. Therefore:
- A successful build confirms the projection classes and manifest are packaged.
- It does **not** guarantee that every current Android Auto / Google Play services version will list or launch the app.
- KingInstaller/Shizuku can grant installation privileges; they cannot override Google's app-category or projection eligibility validator.

## Installation checklist after a successful build

1. Uninstall the previous YT Car Personal debug APK first, or make sure the package ID matches the package being updated.
2. Install the new APK.
3. In Android Auto developer settings, check whether **Unknown sources** is enabled (only applies to legacy sideloaded projection apps where the setting is available).
4. Disconnect the phone from the head unit, force-stop Android Auto, clear Android Auto cache if needed, then reconnect.
5. If it still does not appear, collect Android Auto and Google Play services logs around `CAR.VALIDATOR` / projection discovery. A validator rejection cannot be fixed by changing only the installer.

Official references:
- Android Auto media app discovery: https://developer.android.com/training/cars/media/auto
- Android Auto parked-app support and category limits: https://developer.android.com/training/cars/parked/auto
- Android for Cars parked-app categories: https://developer.android.com/training/cars/parked
- Unofficial legacy SDK API/demo: https://github.com/martoreto/aauto-sdk-demo
