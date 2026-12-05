# Nis Redvoznje — notes for Claude Code

Unofficial Android timetable app for Niš city buses (Kotlin, Jetpack Compose, Material 3 Expressive,
Glance widgets, MapLibre). Languages: English + Serbian (Latin script). The owner is Stefan; a friend helps with code.

## How Stefan works
- **Shell: fish.** Write every terminal command in fish syntax, not bash.
- Install/build commands start by `cd`-ing into the right folder.
- Talk to him in plain words: he is learning, not a professional developer. Short, clear replies.
- He tests on his phone and reports UI feedback with screenshots; small, focused changes per request.

## Build, install, release
- PC: CachyOS. Project lives in `~/Projects/Nis-Redvoznje-` (git clone of GitHub `NulaDev/Nis-Redvoznje-`).
- Local build + install over USB:
  ```fish
  cd ~/Projects/Nis-Redvoznje-
  ./gradlew assembleRelease
  and adb install -r app/build/outputs/apk/pub/release/app-pub-arm64-v8a-release.apk
  ```
- **Every change bumps the version** in `app/build.gradle.kts`: `versionCode` +1 and `versionName`
  (patch for fixes, minor for features). APK/zip copies kept on the PC are named `NisRedvoznje-<version>.apk`.
- GitHub Actions (`.github/workflows/build-apk.yml`) builds every push; a push to `main` publishes
  pre-release `v<versionName>` with the APKs of both flavors: `pub` (everyone) and `master` (owner's test app,
  `.master` id). Users see the master flavor as **"Beta"** (app name, icon "B", labels); inside the code, the flavor,
  app id `.master` and the APK names `NisRedvoznje-Master-<v>.apk` stay as they are (renaming them would make Beta a new app
  or break its updates). In-app updates (`update/Updater.kt`): Master sees pre-releases, the public app only the "latest"
  release. The owner approves in Master (starts `approve.yml`). **Never approve or un-prerelease a release yourself
  unless Stefan asks.** An already released version is never rebuilt: raise the version, and add it to
  `changelog.xml` (3 languages) + `Changelog.kt` (the release text comes from there).
  A new feature people can use also gets steps in `guide.xml` (3 languages) + `Guide.kt`: shown after the update and in Settings. The repo uses **SHA-256 git objects**, so the workflow clones with
  plain `git` (actions/checkout can't fetch it) and uses the runner's preinstalled Android SDK.
- Signing: `app/release.keystore` + `app/keystore.properties` are private and git-ignored, **never commit them**
  (backup in `~/keys/nis-redvoznje/`; GitHub uses the secrets KEYSTORE_BASE64 / KEYSTORE_PROPERTIES).
  The old key in the git history is public: never use it again.
  Never change the key without asking: a new key forces uninstalling the app (favorites lost).

## Data sources
- Timetables + news: **jgpnis.rs** (scraped HTML, `JgpNisSource` / `JgpNisPageParser`). It only publishes the
  weekday timetable in force now.
- City lines (routes, stops, minutes between stops, both weekday modes): City of Niš GTFS (data.gov.rs),
  bundled as `app/src/main/assets/gtfs_routes.json`, built by `tools/build_routes.py`. Only 17 city lines.
- Suburban routes: OpenStreetMap via Overpass at runtime (`OverpassSource`), often missing/slow.
  Suburban routes + stops are bundled in `assets/suburban_routes.json` (`tools/build_suburban.py`, from the community
  GTFS at gitlab `vekejsn/gtfs-generators`; no license stated). Overpass is only a fallback. Timetables always follow jgpnis.rs.
- Map: OpenFreeMap tiles + MapLibre; walking routes: FOSSGIS OSRM foot profile (`WalkingRouter`).
- Fare zones: `assets/zones.geojson` (from `tools/build_zones.py`).

## Decisions already made (keep them)
- Two weekday timetables: **"Zimski" (winter) and "Letnji" (summer)** — never call them school days /
  school holidays in the UI. Letnji applies in summer and during every school break; dates in
  `SchoolCalendar.kt` (update once a year from the Ministry's school calendar). Weekends/holidays same all year
  (public holidays → Sunday timetable). `WeekdayModes` detects which mode jgpnis.rs shows and fills the other from GTFS.
- Bus rows: big "14 min" (or "Sada"), clock time + next bus small under it; no "≈" on rows.
- No A/B direction chips except loop lines 34A/34B; directions are shown by destination names. No arrows in UI.
- Bottom tabs: Linije, Moje stanice, U blizini (location-pin icon). Vesti (news) = 📰 button in the top bar.
- Map screens: edge-to-edge bottom sheet with 32 dp top corners; map credit
  "© OpenStreetMap · OpenFreeMap · MapLibre" bottom-left just above the sheet.
- Walking path follows the user live (`LiveWalk.kt`, `WalkGeometry.kt`), drawn only for the last **500 m**,
  re-routes when >25 m off the path, disappears within 15 m of the stop. Foot routing only (never car).
- Favorite stops match only the same side of the street (≤ 8 m). Next-stop label shows the two most common
  next stops when lines split ("FZNR / Čarnojevića").
- Times are estimates from the timetable; live bus positions will come later via an API key (`LiveBus.kt`).

## Code tips
- Strings live in `values/`, `values-sr/`, `values-b+sr+Latn/strings.xml` — add every new string to all three,
  escape apostrophes (`\'`).
- "Today" for timetables, holidays and winter/summer: use `AppClock.today()` / `AppClock.now()`, not `LocalDate.now()`
  (Master can pretend another date). Reminders/alarms keep the real clock. Positions go through `Locator` (Master fake location).
- Releases: `approve.yml` makes a pre-release public, `undo.yml` takes the public one back (both started from Master).
- Night buses are stored as "24:15"; use `Direction.upcomingAt()` for next departures (handles midnight and
  the winter/summer mode).
