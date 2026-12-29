# TorrentX Android (Liquid Glass)

Android-only TorrentX client built with Jetpack Compose and the [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) Liquid Glass library (`io.github.kyant0:backdrop`). The search engine is the existing clean-room Cardigann engine from [`cardigann-rs`](https://github.com/chethan62/cardigann-rs), called over its JNI bridge — this repo contains only the Android app (UI, engine glue, `libcardigann.so`).

## What works

- Streaming search across every runnable public Cardigann definition (`Cardigann.searchStreamFlow`)
- Liquid-glass surfaces (blur + lens refraction + vibrancy + highlight) over an animated ambient backdrop
- Search options: categories (All/Movies/TV/Music/Games/Software/Anime/Books), sort (Seeds/Size/Date/Relevance), recent-search chips
- Settings → Engine: FlareSolverr URL, per-definition timeout (3–60 s), Apply restarts the client with the new options
- Settings → Jackett (local server): URL + API key for a Jackett on the LAN; Torznab all-indexers results are parsed from XML and merged into every search (`tracker` = `Jackett · <indexer>`), filtered by the selected category via `cat=` ids (cleartext HTTP is enabled so plain `http://<lan-ip>:9117` works; on Android 17 / API 37 the app declares and prompts for `ACCESS_LOCAL_NETWORK`, which LAN connections require)
- Settings → Theme: Dark / Light plus **Wallpaper colours** — Material You dynamic palette seeded from the wallpaper's `WallpaperManager.WallpaperColors` (primary/secondary/tertiary, Android 8.1+; works on ColorOS/OxygenOS where the AOSP dynamic-colour RROs stay at defaults; falls back to the platform `system_accent*` tonal resources on Android 12+, then to the built-in palette); `DynamicColor.kt` mixes the seed towards white/black per theme to keep contrast, and the palette refreshes live while the app is open when the wallpaper changes (`WallpaperManager.OnColorsChangedListener` + `assetsPaths`/`uiMode` config changes, so the activity is not recreated); ambient glows and status-bar icons follow the theme; Plain (glass off) is a flat opaque variant of the same theme
- Settings → Liquid glass: glass on/off, blur radius, refraction height, refraction amount, chromatic fringe — live and persisted
- Adaptive launcher icon (vector gradient background, refractive lens + play foreground, signal arcs, monochrome layer for themed icons) plus an in-app **Launcher icon** switch (Settings → Launcher icon: Glass / Mono) that toggles two activity-aliases via PackageManager, so exactly one entry (TorrentX Glass or TorrentX Mono, dark tile + white lens/play) is visible; choice persists and is resynced on start/import
- Settings → Cardigann definitions: searchable definition list, per-definition enable/disable, settings overrides (text/password/checkbox/select + reset), per-definition extra links (multiple mirror URLs per def, add/remove via `cardigann_add_link`/`cardigann_remove_link`, applied live and persisted), custom YAML definitions (`id:` + `type: public`, stored in `files/custom-definitions/<id>.yml`), Sync definitions
- Tap a result card to copy its magnet; ▶ hands the magnet to an installed torrent client / streaming player (VLC, LibreTorrent, …), ☆ favourites persist with a ★ Favs filter
- Backup & migration: schema-versioned JSON export/import via the clipboard (unknown future fields ignored; engine state rebuilt after import)
- Jackett field also accepts a full Torznab endpoint (e.g. a Prowlarr `/{id}/api?apikey=…` URL) for forward compatibility
- Everything persists across restarts via SharedPreferences; overrides, disabled ids, custom YAML and extra links are replayed into the fresh engine on start

## Build

```bash
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n org.chethan.torrentx.glass/org.chethan.torrentx.MainActivity
```

Prereqs: Android SDK platform 37.2 (`compileSdk { release(37) { minorApiLevel = 2 } }`), targetSdk 37, JDK 17+, AGP 9.5 with built-in Kotlin.

## Engine (`libcardigann.so`)

`app/src/main/jniLibs/arm64-v8a/libcardigann.so` is built from `cardigann-rs`:

```bash
cargo ndk -t arm64-v8a build --release --features jni   # in cardigann-rs
cp target/aarch64-linux-android/release/libcardigann.so app/src/main/jniLibs/arm64-v8a/
cargo ndk -t x86_64 build --release --features jni      # emulator / x86_64 devices
cp target/x86_64-linux-android/release/libcardigann.so app/src/main/jniLibs/x86_64/
```

The Kotlin wrapper in `app/src/main/java/org/chethan/cardigann/` is copied from `cardigann-rs/android/` (same `org.chethan.cardigann` package).

## Tests / CI

- `./gradlew testDebugUnitTest` — JVM unit tests for date/size parsing, custom-YAML validation, Jackett/Torznab URL building (`ModelTest.kt`) and wallpaper-seeded palette contrast/seeding (`DynamicPaletteTest.kt`)
- GitHub Actions `.github/workflows/android.yml` runs the unit tests and `assembleDebug` on every push/PR

## Emulator test environment (x86_64, API 37)

AVD `tx37` uses the Android 17 default x86_64 image (`system-images;android-37.0;default;x86_64`, device `pixel_7`):

```bash
sdkmanager "emulator" "system-images;android-37.0;default;x86_64"
echo no | avdmanager create avd -n tx37 -k "system-images;android-37.0;default;x86_64" -d pixel_7
DISPLAY=:1 emulator -avd tx37 -gpu host -no-audio -no-boot-anim -no-snapshot -memory 4096 -cores 4 &
adb -s emulator-5554 wait-for-device
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n org.chethan.torrentx.glass/org.chethan.torrentx.GlassLauncher
```

Notes: use `-gpu host` with a host display — `swiftshader_indirect` is too slow for the liquid-glass shaders and triggers system_server watchdogs; the host PC's Jackett is reachable from the emulator at `http://10.0.2.2:9117` (Android 17 asks for Local network permission on first Save Jackett); `tx37` is KVM x86_64, so it exercises the `jniLibs/x86_64` engine build.

## Layout

- `app/src/main/java/org/chethan/torrentx/MainActivity.kt` — edge-to-edge ComponentActivity + Compose
- `app/src/main/java/org/chethan/torrentx/App.kt` — screen, glass modifier, streaming search state
- `app/src/main/java/org/chethan/cardigann/` — JNI wrapper from cardigann-rs

## Credits / licences

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — Apache-2.0 (Backdrop + Shapes)
- [chethan62/cardigann-rs](https://github.com/chethan62/cardigann-rs) — MIT (engine + JNI wrapper); Cardigann definitions remain GPL-2.0, downloaded at runtime and never redistributed.
