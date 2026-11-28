# all-DevPages

<table border="0">
  <tr>
    <td>
      <!-- VERSION -->v6.11.27<br>
      <!-- DATE -->28-Nov-2026<br>
      Android (Kotlin + Compose)<br>
      <a href="https://github.com/landenlabs/all-DevPages">Repo</a>
    </td>
    <td>
      <a href="https://landenlabs.com">
        <img src="screens/landenlabs_400.webp" width="300" alt="LanDen Labs">
      </a>
    </td>
  </tr>
</table>

LanDen Labs **DevPages**: explore Android OS technical data and run small hardware demos.
A Kotlin + Jetpack Compose (Material 3) rewrite of the legacy `all-DevTool`.

- applicationId `com.landenlabs.all_devpages` · minSdk 26 · targetSdk 36 · compileSdk 37.2
- Adaptive layout: bottom bar on phones, nav rail + list/detail panes on tablets
- Appearance: System / Light / Dark × Dynamic / DevPages teal / High contrast (WCAG AAA)

## Screenshots

Phone (dark, DevPages teal): Home, Sensor scope, Theme colors, Monitor

<p>
  <img src="screens/phone/dark-teal/01_home.png" width="200" alt="Home dashboard">
  <img src="screens/phone/dark-teal/13_sensor_scope.png" width="200" alt="Sensor scope">
  <img src="screens/phone/dark-teal/10_theme_colors.png" width="200" alt="Theme colors and contrast report">
  <img src="screens/phone/dark-teal/12_monitor.png" width="200" alt="Monitor">
</p>

Tablet (list/detail with nav rail): Sensors in light dynamic, Battery in dark dynamic

<p>
  <img src="screens/tablet/light-dynamic/04_sensors.png" width="410" alt="Sensors on tablet, light dynamic">
  <img src="screens/tablet/dark-dynamic/05_battery.png" width="410" alt="Battery on tablet, dark dynamic">
</p>

More in [`screens/`](screens/README.md).

## Build

```
./gradlew :app:assembleDebug        # APK in app/build/outputs/apk/debug
./gradlew :app:testDebugUnitTest    # contrast tests
```

## Releasing

```
../../../common/set-version.bash -version 6.11.25 -message "release notes"
```

Updates `VERSION`, `versionName` / `versionCode` in `app/build.gradle.kts` (6.11.25 -> 61125),
and the version/date markers at the top of this README, then commits, tags `vX.Y.Z`, and pushes.

Release signing reads optional `release.properties` (keyStore, keyStorePassword, keyAlias,
keyAliasPassword) from the project root. It is git-ignored; keep passwords out of the repo.

> **TODO when the release keystore is created:** add its SHA-1 to the Firebase API key's
> Android app restriction (Google Cloud Console › project `all-devpages` › APIs & Services ›
> Credentials › "Android key (auto created by Firebase)"), alongside the debug SHA-1.
> Get it with `./gradlew :app:signingReport`. After the app is created in Play Console, also add
> the Play App Signing SHA-1 (Test and release › App integrity › App signing).

## Firebase (Analytics + Crashlytics)

1. In the Firebase console (existing `all-devtool` project or a new one), add an Android app
   with package `com.landenlabs.all_devpages`.
2. Download its `google-services.json` into `app/`.
3. Build. The Google Services and Crashlytics plugins apply only when that file exists;
   without it the build logs a warning and Firebase stays dormant.

Collection starts **off** in the manifest and `Telemetry.init()` turns it on only if the user
setting *About › Share usage and crash reports* is on (default on). Only screen names are
logged. The advertising ID and ad-attribution permissions are removed in the manifest.
Keep `docs/privacy.html` in sync if what is collected changes.

## Layout

| Path | What |
|---|---|
| `pages/Pages.kt` | **Page registry.** One `PageSpec` per page |
| `data/*Providers.kt` | Data pages: functions returning `List<InfoNode>` |
| `data/Live.kt` | Live flows: battery, memory, network, traffic, sensors |
| `pages/LabPages.kt` | Demos: touch, timers, sensor scope, GPS, vibration, monitor |
| `pages/ResourcePages.kt` | Theme colors (+ contrast report), fonts, drawables |
| `ui/components/` | Shared UI: `InfoTreeScreen`, `PageSearchBar`, `HighlightedText`, `DevScaffold`, `LiveTile`, `LineChart`, `Sparkline`, `MeterBar`, `PermissionGate`, … |
| `ui/theme/` | Palettes, `Contrast.kt` (WCAG ratio + auto-adjust), `DevPagesTheme` |
| `app/` | Navigation shell, Home dashboard, global search, appearance sheet |

## Adding a data page

1. Write a provider:
   ```kotlin
   fun fooInfo(context: Context) = info {
       group("Section") { item("Label", value, detail = "API name") }
   }
   ```
2. Register it in `Pages.kt`:
   ```kotlin
   PageSpec("foo", Section.DEVICE, "Foo", "One-line summary", Icons.Rounded.Info,
       InfoContent(staticSource { fooInfo(it) }))
   ```
   Search, highlight, expand/collapse, copy/share, the detail sheet, global search
   and pin-to-Home then work automatically. Use `live = true` and a `Flow` for
   streaming pages, and `header = { … }` for a chart or meter above the data.

## Color contrast

`withMinContrast()` runs on every scheme, including wallpaper dynamic color, so text roles
meet 4.5:1 (AA), or 7:1 (AAA) in High contrast. Chart lines and icons meet 3:1. See
Resources › Theme colors for the live report, and `ContrastTest` for the build-time check.
