# Car Launcher

**A GPS-powered home screen (launcher) for Android car head units — no OBD, works offline, Arabic + English.**

Built for an aftermarket Android head unit in a 2012 Toyota Corolla, but it runs on any Android 5.0+ head unit.
Everything it shows comes from the GPS chip alone: speed, heading, altitude, grade, G-force, trip data, road speed limits,
speed cameras, prayer times and the Qibla — no car connection, no internet needed.

<p align="center">
  <img src="docs/screenshots/theme-14-ultra.png" width="49%">
  <img src="docs/screenshots/theme-13-vice.png" width="49%">
</p>

> Created by **[fofe2244](https://github.com/fofe2244)**. If you fork or modify it, keep the credit — see [License](#license).

---

## Contents
- [Features](#features)
- [Screenshots](#screenshots)
- [Install](#install)
- [How it works](#how-it-works)
- [Project structure](#project-structure)
- [Build from source](#build-from-source)
- [Publishing updates](#publishing-updates)
- [Speed-limit & camera database](#speed-limit--camera-database)
- [Performance](#performance)
- [License](#license)

---

## Features

### Dashboard
- **15 themes**, each over a live 3D view of the road ahead (offline map data) and a sky that follows the real sun and moon: Ultra (default), Orbit, Cockpit, Calm, Split, Classic (analog needles), Widgets, Rally, Pulse, Minimal, Neon, Grid, Horizon, Data, Vice.
- **Vice**: a neon beach city in open-world-game style, drawn entirely in code. The scene follows the time of day (day / sunset / night), over-speeding fills a five-star wanted level, and a radar shows heading, Qibla and speed cameras.
- **10 accent colours, several backgrounds**, mixed freely from Settings.
- **Auto day/night**: switches to the light "Day" background from sunrise to sunset (computed offline from your GPS position).
- **Text size** option (90%–140%).
- **Arabic / English** toggle in the top bar. Arabic is fully right-to-left; gauges never mirror.
- Minimal dock: **CarPlay** (long-press to choose which app opens, e.g. ZLink / Carlinkit), **Apps**, **Settings**.

### Live data (GPS only)
| Data | Source |
|---|---|
| Speed | `Location.getSpeed()` — instant, updated the moment each GPS fix arrives |
| Heading + compass | GPS bearing, unsmoothed (held when stopped) |
| Altitude above sea level | NMEA `GGA` / geoid correction |
| Grade % | Δaltitude ÷ Δdistance, smoothed |
| Longitudinal / lateral G | dv/dt and v·dθ/dt |
| Trip | distance, time, average, max (kept across restarts) |
| GPS status | satellites used, fix |
| Prayer times, Hijri date | Umm al-Qura, computed offline |
| Qibla | great-circle bearing to the Kaaba, shown relative to your heading |

### Speed limits & Saher speed cameras
- An offline database of **223k road segments with speed limits** and **359 Saudi speed cameras**, plus 4,600 fuel stations and 14,800 mosques, built from OpenStreetMap.
- Shows the current road limit, a camera banner within 700 m, and "slow down" when you are over.
- Configurable alert margin (+0…+20 km/h) and a fallback limit for roads without data.

### Trips, parking and places (all offline, stored only on the head unit)
- **Trip log** with a route map coloured by speed, and an automatic driving score for every trip. Can be switched off or deleted, and is excluded from Android backup.
- **Where I parked**: saved by itself at every stop, with a QR code that opens the spot on your phone.
- **Average-speed sections**: shows your average so far and the distance left.
- **Nearest fuel station and mosque**, with distance and direction.
- **Add a camera or speed bump** with one press; you are alerted next time.
- **Prayer reminder** while driving, with the nearest mosque.

### FM radio
- A tile that opens the head unit's own radio app and shows the station name when that app exposes it. Not yet confirmed on a real head unit.

### Sound alerts
- 5 alert sounds to choose from: silk, sport, brass, royal, or silk followed by a spoken sentence (Text-to-Speech). Rendered by `tools/make_sounds.py`.
- Alerts duck the music instead of stopping it.
- Separate switches for camera alerts and over-speed alerts.

### Floating overlay (over CarPlay and other apps)
- When the launcher is in the background, a small draggable card appears **on top of any app** on over-speed or near a camera — showing the limit sign, your speed and the camera distance, pulsing red when you are over.
- Optional "always show speed" mode. Tap the card to return to the launcher.

### Acceleration timer
- Measures **any speed range you choose**: presets (0–60, 0–100, 0–120, 0–200, 60–120, 80–120, 100–200) or custom from/to.
- Starts automatically, interpolates the exact crossing times, and keeps the last and best run per range.

### Car odometer
- Type your car's real odometer reading once; GPS distance keeps adding to it while you drive (also while CarPlay is open).
- Shown in the top bar of every theme.
- **Records from the moment the head unit boots**, even if CarPlay opens first and the launcher is never shown.
- Saved every 100 m and at every stop, so switching the ignition off loses almost nothing.
- Distance missed in tunnels, or while the launcher was not running, is estimated from the last saved position.

### Correct time
- Many head units lose their clock when the car is off. After the first GPS fix the launcher shows satellite time instead, and shows `--:--` while the clock is known to be wrong.

### Maintenance
- **Oil change**: interval (5,000 / 7,500 / 10,000 km or custom), odometer at the last change, km left with a progress bar, a one-tap "changed now", oil type, number of bottles, price per bottle, filter price, and an **automatic total cost**.
- **Periodic checklist** of 12 items with km and/or month intervals: air filter, cabin filter, spark plugs, brake fluid, coolant, transmission fluid, tyre rotation, tyre pressure, brake pads, battery, wipers, general inspection.
- Colour status (green / orange / red), and **maintenance notifications** you can switch on or off.

### Other
- **In-app updates**: Settings → Updates → "Check for update" downloads and installs the new version.
- **Back to stock launcher** button to switch home apps easily.
- Auto screen brightness by time of day (Fajr / Day / Maghrib / Night phases), with a manual slider at the top of Settings.
- Driving simulator mode for trying everything while parked.

---

## Screenshots

| | |
|---|---|
| ![Ultra](docs/screenshots/theme-14-ultra.png) Ultra | ![Camera alert](docs/screenshots/camera-alert.png) Camera alert, over the limit |
| ![Trips](docs/screenshots/trips.png) Trip log | ![Parking](docs/screenshots/parking.png) Where I parked |
| ![Orbit](docs/screenshots/theme-00-orbit.png) Orbit | ![Cockpit](docs/screenshots/theme-01-cockpit.png) Cockpit |
| ![Calm](docs/screenshots/theme-02-calm.png) Calm | ![Split](docs/screenshots/theme-03-split.png) Split |
| ![Classic](docs/screenshots/theme-04-classic.png) Classic | ![Widgets](docs/screenshots/theme-05-widgets.png) Widgets |
| ![Rally](docs/screenshots/theme-06-rally.png) Rally | ![Pulse](docs/screenshots/theme-07-pulse.png) Pulse |
| ![Minimal](docs/screenshots/theme-08-minimal.png) Minimal | ![Neon](docs/screenshots/theme-09-neon.png) Neon |
| ![Grid](docs/screenshots/theme-10-grid.png) Grid | ![Horizon](docs/screenshots/theme-11-horizon.png) Horizon |
| ![Data](docs/screenshots/theme-12-data.png) Data | ![Vice](docs/screenshots/theme-13-vice.png) Vice — sunset |
| ![Vice by day](docs/screenshots/vice-day.png) Vice — day | ![Vice, over the limit](docs/screenshots/vice-overspeed.png) Vice — night, over the limit |
| ![English](docs/screenshots/english.png) English | ![Day mode](docs/screenshots/day-mode.png) Day mode |
| ![Settings](docs/screenshots/settings.png) Settings | ![Acceleration](docs/screenshots/acceleration.png) Acceleration timer |
| ![Maintenance](docs/screenshots/maintenance.png) Maintenance — oil | ![Checklist](docs/screenshots/maintenance-checklist.png) Maintenance — checklist |
| ![Overlay](docs/screenshots/overlay.png) Overlay over another app | ![Overlay alarm](docs/screenshots/overlay-alarm.png) Overlay — over the limit near a camera |
| ![Add a mark](docs/screenshots/add-mark.png) Add a camera or bump | |

---

## Install

1. Download `CarLauncher.apk` from the [latest release](../../releases/latest) on the head unit (or copy it over USB).
2. Open it and allow "Install unknown apps" when Android asks.
3. Press the Home button and pick **Car Launcher** → **Always**.
4. In Settings, grant what you want to use:
   - **Location** (required) — speed and everything else. Choose **Allow all the time** so the odometer also records when CarPlay opens first.
   - **Battery optimisation exemption** — keeps the recorder running (Settings → Record from the moment the car starts).
   - **Display over other apps** — the floating overlay.
   - **Notifications** — maintenance reminders.
   - **Modify system settings** — auto brightness.
   - **Notification access** — now-playing info.

After that, updates install from inside the app (Settings → Updates).
To go back to the original launcher, use **Settings → Back to stock launcher**.

---

## How it works

```
             ┌──────────────────── DriveService (foreground, location) ─────────────────────┐
GPS / GNSS ─►│ CarEngine ── speed, heading, G, grade, trip, odometer, accel timer           │
NMEA      ─► │    │                                                                          │
             │    ├─► RoadDb (roads.sqlite) ── limit + nearest camera                        │
             │    ├─► Alerts ── sound (ducked audio focus / TTS)                             │
             │    ├─► OverlayView ── floating card over other apps                           │
             │    └─► Maint ── due items → notification                                      │
             └──────────────┬───────────────────────────────────────────────────────────────┘
                            │ StateFlow
                            ▼
              MainActivity (Jetpack Compose) ── 14 layouts, sheets, settings
```

- **`Core`** is a process-wide singleton (prefs, engine, alerts) shared by the activity and the foreground **`DriveService`**, so GPS, alerts, the odometer and the overlay keep running while CarPlay or any other app is in front.
- The UI is drawn on a fixed **1280-dp-wide canvas** and scaled to the real screen with a density override, so it fits any head-unit resolution or DPI.
- Animated values (speed, heading, G) are read **only in draw code**, so motion redraws without recomposition; identical states are dropped, so a parked car uses ~0% CPU.
- **Updater**: reads `version.json` from the update server, downloads `car.apk`, and opens Android's installer through a `FileProvider` (`ACTION_INSTALL_PACKAGE`).

---

## Project structure

```
android/                      Android app (Kotlin + Jetpack Compose)
  app/src/main/java/com/carlauncher/
    MainActivity.kt           Home activity, permissions, system actions
    DriveService.kt           Foreground service: engine, alerts, overlay, maintenance reminders
    BootReceiver.kt           Starts recording when the head unit boots
    OverlayView.kt            Floating speed / camera card (Canvas)
    MediaListener.kt          Notification listener for now-playing
    core/
      CarEngine.kt            GPS/GNSS/NMEA → live state, trip, odometer, accel timer, simulator
      Odometer.kt             Distance from GPS fixes, including missed gaps
      Clock.kt                GPS time and time-zone correction
      RoadDb.kt               Offline speed-limit + camera lookups
      Alerts.kt               Alert sounds + TTS
      Astro.kt                Prayer times, sunrise/sunset, Qibla, Hijri
      Brightness.kt           Time-of-day auto brightness
      Maint.kt                Maintenance items and due logic
      Prefs.kt                Settings storage
      Updater.kt              In-app updates
      Core.kt                 Shared singleton
    ui/
      Layouts.kt, Layouts2.kt, Vice.kt  Dashboard themes (Ultra: Glass.kt, live road: Scene.kt)
      Common.kt               Top bar, dock, shared widgets
      Sheets.kt               Settings, apps, acceleration sheets
      Maintenance.kt          Oil + checklist sheet
      Theme.kt                Colours, fonts, Arabic/English strings
      Ctl.kt                  UI state
    diag/DiagActivity.kt      Diagnostics screen (screen, GPS, sensors report)
  app/src/main/assets/roads.sqlite   Offline road database (generated)
cloudflare/                   Static Cloudflare Worker that hosts updates
data/build_db.py              Builds roads.sqlite from OpenStreetMap dumps
design/                       Early mockup generators and HTML mockups
tools/publish_update.sh       Build the release + deploy the update
docs/screenshots/             README images
```

---

## Build from source

Requirements: JDK 17+ and the Android SDK (platform 35, build-tools 35).

```bash
cd android
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
# or a debug build:
./gradlew assembleDebug
```

Always ship the **release** build: Compose debug builds are several times slower.
The release is signed with the debug key for simplicity; use your own keystore if you distribute it.

`./gradlew assembleDebug -PnoHome` builds a `.test` variant that does not register as a home app (handy on a phone).

---

## Publishing updates

The app checks `https://<your-worker>.workers.dev/version.json`. To host your own:

1. Change `Updater.SERVERS` in `core/Updater.kt` to your URL, and the worker `name` in `cloudflare/wrangler.jsonc`.
2. `npx wrangler login` once.
3. Bump `versionCode` / `versionName` in `android/app/build.gradle.kts`.
4. Run:
   ```bash
   bash tools/publish_update.sh
   ```
   It builds the release APK, writes `version.json`, and deploys both to Cloudflare. Every installed copy sees the update on its next check.

---

## Speed-limit & camera database

`data/build_db.py` converts OpenStreetMap Overpass dumps (`data/raw/*.json`: roads with `maxspeed`, and `highway=speed_camera` nodes) into `roads.sqlite`:

- `segments(lat1, lon1, lat2, lon2, maxspeed, cell)` and `cameras(lat, lon, maxspeed, direction, exact)`, plus `places` (fuel stations and mosques)
- Indexed by a 0.01° grid cell. A lookup reads the current cell plus its 8 neighbours and picks the nearest segment whose direction matches the heading.

Coverage depends on OpenStreetMap and has gaps, so the app falls back to your own limit. Data © OpenStreetMap contributors, ODbL.

---

## Performance

Designed for low-end head units (tested target: Qualcomm MSM8953, 4 GB RAM, 1280×720):
- PC emulator, live road on, while driving: Ultra 7 ms median frame with 0.29% late frames, Cockpit 5 ms with none; about 27% of one core, 53 MB memory. Not yet measured on the real head unit.
- The live road draws fewer frames on slow units and can be switched off in Settings.
- No database or network work on the UI thread.
- R8-minified release (~22 MB, mostly the road database and sounds).

---

## License

[MIT](LICENSE) with an attribution requirement — © 2026 **fofe2244**.

You may use, modify and redistribute this project, **as long as you keep the copyright notice and a visible credit to the original author**, e.g.:

> Based on Car Launcher by fofe2244 — https://github.com/fofe2244/car-launcher

Map data © OpenStreetMap contributors (ODbL). Fonts under the SIL Open Font License.
