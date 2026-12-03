# Nis Redvoznje 🚌

Unofficial Android timetable app for Niš city buses, built with **Jetpack Compose** and **Material 3 Expressive**.
Data comes from **https://jgpnis.rs/red-voznje/**. The app is in **English and Serbian (latinica)**.

Nezvanična Android aplikacija za red vožnje gradskih autobusa u Nišu. Podaci sa **jgpnis.rs**. Jezici: **engleski i srpski**.

## Features / Funkcije

| English | Srpski |
|---|---|
| Line list with search (works without diacritics: "niska" finds "NIŠKA") | Lista linija sa pretragom (radi i bez kvačica) |
| Timetable per direction: Weekday / Saturday / Sunday | Red vožnje po smeru: Radni dan / Subota / Nedelja |
| Current hour highlighted, next departure + countdown | Označen trenutni sat, sledeći polazak i odbrojavanje |
| Arrival interval estimate | Procena intervala dolaska |
| Map: OpenStreetMap in light mode, OpenMapTiles-based Dark Matter in dark mode (optional MapTiler key) | Mapa: OpenStreetMap u svetloj temi, tamna OpenMapTiles mapa u tamnoj temi |
| City / Suburban filter | Filter Gradske / Prigradske |
| Light / dark theme follows the phone by default | Svetla / tamna tema prati telefon |
| Favorites | Omiljene linije |
| News from jgpnis.rs | Vesti sa jgpnis.rs |
| Language, theme (light/dark), dynamic color | Jezik, tema (svetla/tamna), dinamičke boje |
| Works offline from cache | Radi bez interneta iz keša |

Material 3 Expressive parts used: `MaterialExpressiveTheme`, `MotionScheme.expressive()` (springy motion),
`LoadingIndicator` (shape-morphing loader), large rounded shapes, and cards whose corners morph when pressed.

---

## Get the APK

### Option A: GitHub builds it for you (easiest)

Every push to `main` builds the signed APK on GitHub and publishes it as a **pre-release**
(offered to the owner's Master app; the public app gets it once the owner approves it there):

1. Change the version in `app/build.gradle.kts` (`versionCode` +1 and `versionName`), commit and push to `main`.
2. Wait for the green check in the **Actions** tab (a few minutes).
3. On the phone, open **Releases** on this repository and download `NisRedvoznje-<version>.apk`, then install it.
   Old 32-bit phones need `NisRedvoznje-<version>-old-phones-armv7.apk` instead.
   Or install **Obtainium** and add this repository's URL: it notifies you of new versions and installs them.

Pull requests and other branches are built too: the APK is attached to the workflow run under *Artifacts*.

### Option B: Build on CachyOS (fish shell)

```fish
# 1. Java 17 and Android command-line tools
sudo pacman -S --needed jdk17-openjdk
paru -S android-sdk-cmdline-tools-latest android-sdk-platform-tools

# 2. SDK location (persists across fish sessions)
set -Ux ANDROID_HOME /opt/android-sdk
fish_add_path /opt/android-sdk/cmdline-tools/latest/bin /opt/android-sdk/platform-tools
sudo chown -R $USER /opt/android-sdk

# 3. SDK packages this project needs
yes | sdkmanager --licenses
sdkmanager "platforms;android-35" "build-tools;35.0.0"

# 4. Build
cd Nis-Redvoznje-
chmod +x gradlew
./gradlew assembleRelease

# 5. Install over USB (enable USB debugging on the phone first)
adb install -r app/build/outputs/apk/pub/release/app-pub-arm64-v8a-release.apk
```

Or install **Android Studio** (`paru -S android-studio`), choose *Open*, select this folder, then **Build → Build APK(s)**.

---

## Where the data comes from

| What | URL | Code |
|---|---|---|
| All city lines (1–13, 34, 36) and suburban lines (14–39) with full timetables | `https://jgpnis.rs/red-voznje/` (one HTML page, Cyrillic, converted to Latin) | `JgpNisPageParser.parse()` |
| Fallback if the site layout changes | links to separate line pages | `JgpNisSource.fetchLineIndexGeneric()`, `TimetableParser` |
| News | `https://jgpnis.rs/wp-json/wp/v2/posts` (WordPress REST API) | `JgpNisSource.fetchNews()` |
| News fallback | `https://jgpnis.rs/feed/` (RSS) | `JgpNisSource.fetchNewsRss()` |

jgpnis.rs doesn't publish an official timetable API, so the app reads the public HTML pages.
`TimetableParser` handles the usual layouts: hour + minutes tables, one column per day
(Radni dan / Subota / Nedelja), lists of `HH:MM` times, and headings that name the direction.

If the site's layout differs and timetables come out empty:

1. Open `https://jgpnis.rs/red-voznje/` in Firefox or Chrome, press **F12** and open the **Network** tab.
2. Reload and click a line. Filter by **Fetch/XHR**. If there's a JSON request (for example `admin-ajax.php` or `/wp-json/...`),
   that is the real data source. Put its URL in `JgpNisSource` and map the fields.
3. If there's no JSON, right-click the timetable, choose **Inspect**, and adjust `TimetableParser.kt` to the HTML you see.

Until the parser fits, the app falls back to saved data, then to the built-in sample in
`app/src/main/assets/fallback_timetable.json`.

### Your own JSON source (optional)

Settings → *Data source* accepts a link to a JSON file in the same format as `fallback_timetable.json`:

```json
{
  "lines": [
    {
      "id": "7", "number": "7", "name": "SARAJEVSKA - KALAČ B.",
      "directions": [
        {
          "label": "A", "name": "SARAJEVSKA - KALAČ B.",
          "weekday": ["05:40", "06:30"], "saturday": [], "sunday": [],
          "stops": [ { "name": "Sarajevska - ložionica", "lat": 43.0, "lon": 21.0 } ]
        }
      ]
    }
  ]
}
```

Host it anywhere (for example a raw GitHub file). Stops with `lat` and `lon` show on the map, connected as a route.

## Project layout

```
app/src/main/java/com/nisredvoznje/app/
├── MainActivity.kt
├── data/
│   ├── Models.kt            BusLine, Direction, Stop, NewsItem
│   ├── JgpNisSource.kt      network + HTML/REST/RSS reading
│   ├── TimetableParser.kt   timetable HTML → Direction
│   ├── TransitRepository.kt cache → network → fallback
│   ├── Prefs.kt             favorites and settings
│   └── TimeUtils.kt
└── ui/
    ├── theme/Theme.kt       Material 3 Expressive theme (blue)
    ├── NisRedvoznjeApp.kt         navigation + bottom bar
    ├── Components.kt
    └── screens/             Lines, LineDetail, Map, News, Settings
app/src/main/res/values/strings.xml        English
app/src/main/res/values-sr/strings.xml     Srpski
```

## Note

This is an unofficial app and is not affiliated with the Niš public transport operator.
Before publishing on Google Play, ask jgpnis.rs for permission to use their data and sign the app with your own keystore.

Ovo je nezvanična aplikacija. Pre objavljivanja na Google Play-u zatražite dozvolu od jgpnis.rs za korišćenje podataka.

## Bus routes on the map

City lines (1–13, 11A, 34, 36): official City of Niš GTFS data from
https://data.gov.rs/sr/datasets/gtfs-nish/ (Serbian Open Data License), bundled as
`app/src/main/assets/gtfs_routes.json`. Suburban lines fall back to OpenStreetMap (Overpass).

To update the routes when the city publishes a new GTFS file:

```fish
cd ~/Downloads
curl -LO https://data.gov.rs/s/resources/javni-prevoz-i-gtfs/20260121-081857/gtfs-nis-2026.zip
curl -LO https://data.gov.rs/s/resources/javni-prevoz-i-gtfs/20220207-030848/nis-gtfs-route-lin.geojson
rm -rf gtfs-nis; mkdir gtfs-nis; unzip -o -q gtfs-nis-2026.zip -d gtfs-nis
python3 ~/NisRedvoznje/tools/build_routes.py gtfs-nis ~/NisRedvoznje/app/src/main/assets/gtfs_routes.json nis-gtfs-route-lin.geojson
```

## Live bus data (future)

Times at stops are scheduled: timetable departure (jgpnis.rs) + minutes to the stop (City of Niš GTFS).
When you have a real-time API key, put it in Settings → Live bus data, then implement
`ApiLiveBusProvider` in `app/src/main/java/com/nisredvoznje/app/data/LiveBus.kt`.
Screens and the "Stop arrivals" widget already prefer live times (`Arrival.live = true`).

## Fare zones on the map
`app/src/main/assets/zones.geojson` = thin outlines of Zona I / Zona II (zone_id in the city's GTFS stops.txt).
Rebuild after a new GTFS: `python3 tools/build_zones.py <unzipped gtfs dir> app/src/main/assets/zones.geojson`
(needs numpy, scikit-image, matplotlib).
