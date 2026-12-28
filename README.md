# TorrentX Android (Liquid Glass)

Android-only TorrentX client built with Jetpack Compose and the [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) Liquid Glass library (`io.github.kyant0:backdrop`). The search engine is the existing clean-room Cardigann engine from [`cardigann-rs`](https://github.com/chethan62/cardigann-rs), called over its JNI bridge — this repo contains only the Android app (UI, engine glue, `libcardigann.so`).

## What works

- Streaming search across every runnable public Cardigann definition (`Cardigann.searchStreamFlow`)
- Liquid-glass surfaces (blur + lens refraction + vibrancy + highlight) over an animated ambient backdrop
- Settings sheet: sync definitions to app storage (`files/cardigann/definitions`), add an extra link per definition (`defId=url`), engine version
- Tap a result card to copy its magnet

## Build

```bash
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.chethan.torrentx.glass/org.chethan.torrentx.MainActivity
```

Prereqs: Android SDK platform 37.2 (`compileSdk { release(37) { minorApiLevel = 2 } }`), JDK 17+, AGP 9.5 with built-in Kotlin.

## Engine (`libcardigann.so`)

`app/src/main/jniLibs/arm64-v8a/libcardigann.so` is built from `cardigann-rs`:

```bash
cargo ndk -t arm64-v8a build --release --features jni   # in cardigann-rs
cp target/aarch64-linux-android/release/libcardigann.so app/src/main/jniLibs/arm64-v8a/
```

The Kotlin wrapper in `app/src/main/java/org/chethan/cardigann/` is copied from `cardigann-rs/android/` (same `org.chethan.cardigann` package).

## Layout

- `app/src/main/java/org/chethan/torrentx/MainActivity.kt` — edge-to-edge ComponentActivity + Compose
- `app/src/main/java/org/chethan/torrentx/App.kt` — screen, glass modifier, streaming search state
- `app/src/main/java/org/chethan/cardigann/` — JNI wrapper from cardigann-rs

## Credits / licences

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — Apache-2.0 (Backdrop + Shapes)
- [chethan62/cardigann-rs](https://github.com/chethan62/cardigann-rs) — MIT (engine + JNI wrapper); Cardigann definitions remain GPL-2.0, downloaded at runtime and never redistributed.
