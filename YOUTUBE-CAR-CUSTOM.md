# YouTube Car Personal custom build

The experimental application is in `:ytcar`; its isolated WebView library is `:ytcar-webengine`.

See [docs/youtube-car-personal-architecture.md](docs/youtube-car-personal-architecture.md) for the APK findings, component inventory, and implementation roadmap.

## Build

Use the existing Gradle wrapper and an Android SDK matching the repository's compile SDK:

```bash
./gradlew :ytcar:assembleDebug
```

Expected output:

```text
ytcar/build/outputs/apk/debug/ytcar-debug.apk
```

The app currently opens YouTube in a Fermata-derived WebView shell. The Waze panel, playback service, voice layer and Android Auto projection adapter are staged for subsequent implementation.
