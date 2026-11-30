# Polski — Android wrapper

Native Kotlin/Gradle app that wraps `polski.html` (Numbers, Dates, Clock,
Calendar, Horoscope, Diary) in a WebView and bundles it into the APK, so it
runs fully offline. The web app is served through a `WebViewAssetLoader` over a
stable `https://appassets.androidplatform.net` origin, which keeps the diary's
`localStorage` persistent and lets `speechSynthesis` TTS work.

- Package: `io.github.newbroman.polski` (installs alongside the older TWA build)
- Bundled assets live in `app/src/main/assets/` — to update the app, replace
  `polski.html` (and friends) there and rebuild.
- Only network use is the DM Sans webfont when online; offline it falls back to
  a system sans-serif.

## Build (debug, sideloadable)

Needs a JDK (17+) and the Android SDK (`ANDROID_HOME` set, platform-34 +
build-tools;34.0.0).

```bash
cd android
./gradlew :app:assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

## Build (release, signed with your own keystore)

```bash
cd android
./gradlew :app:assembleRelease \
  -Pandroid.injected.signing.store.file=$HOME/keys/polski/polski.keystore \
  -Pandroid.injected.signing.store.password=STORE_PW \
  -Pandroid.injected.signing.key.alias=polski \
  -Pandroid.injected.signing.key.password=KEY_PW
# → app/build/outputs/apk/release/app-release.apk
```
