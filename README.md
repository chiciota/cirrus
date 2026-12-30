# Cirrus

An open-source Android weather app that tells you the day in one line.

No ads, no account, no analytics, no Google Play Services.

<p>
  <img src="docs/screenshots/home-light.png" alt="Home screen in the light theme" width="24%">
  <img src="docs/screenshots/home-dark.png" alt="Home screen in the dark theme" width="24%">
  <img src="docs/screenshots/chart.png" alt="Temperature chart for the next 24 hours" width="24%">
  <img src="docs/screenshots/radar.png" alt="Rain radar over Romania" width="24%">
</p>

## What it does

- **One-line summary.** "Tomorrow like today, freezing rain after 02:00", instead of a wall of numbers.
- **Official warnings, only when there are any.** Issued by the Romanian weather service, matched to your county on the phone.
- **24 hours, 10 days and details.** Charts you can drag a finger along, plus rain, wind, UV, air quality, pollen, sun and moon.
- **Rain radar** with playback of the last two hours.
- **Widgets, a morning summary and alerts** you turn on yourself.
- **Works offline** with the last saved forecast.
- **English and Romanian**, light and dark.

> Don't use Cirrus for safety decisions. Forecasts, radar and warnings can be wrong, late or missing.

## Install

Cirrus runs on Android 8.0 or newer. Once a version is published:

1. Download the APK from [Releases](https://github.com/chiciota/cirrus/releases).
2. Compare its SHA-256 checksum with the one on the release page.
3. Open the file and let your browser install apps when Android asks.

Cirrus tells you when a newer version is out. It never downloads or installs anything by itself.

## Privacy

There is no Cirrus server. The app talks directly to these services:

| Service | What it gets |
| --- | --- |
| Open-Meteo | Coordinates of your places, rounded to about 1 km, and your city searches |
| The phone's own address service | Approximate coordinates, only if you use your current location |
| MeteoAlarm | Nothing about you: the app downloads all the warnings for Romania |
| RainViewer, OpenFreeMap | The part of the map you look at, only while the radar is open |
| GitHub | A request for the latest version number, at most once a day; you can turn it off |

Each of them also sees your IP address, as any website does.

## Build

You need JDK 21 and the Android SDK (platform 36). No API keys.

```bash
./gradlew installDebug
```

Tests, lint and build, as in CI:

```bash
./gradlew :domain:test testDebugUnitTest lintDebug assembleDebug
```

A debug build scrolls noticeably slower than a release build. That is normal for Jetpack Compose.

## How it is built

- `:domain` is plain Kotlin: the summary, warning matching, alert rules, radar timing and unit conversions.
- `:app` is the Android part: Jetpack Compose, Material 3, Navigation 3, Hilt, Room, DataStore, WorkManager, Glance and MapLibre.

Data flows one way: network, Room, `Flow`, ViewModel, Compose. The screen only reads from Room, which is why offline mode works.

See [CONTRIBUTING.md](CONTRIBUTING.md) to help and [CHANGELOG.md](CHANGELOG.md) for what changed.

## Data sources

- Forecast and city search: [Open-Meteo](https://open-meteo.com/), CC BY 4.0
- Air quality and pollen: [Copernicus Atmosphere Monitoring Service](https://atmosphere.copernicus.eu/), through Open-Meteo
- Warnings: [MeteoAlarm](https://meteoalarm.org/), EUMETNET, CC BY 4.0
- Radar: [RainViewer](https://www.rainviewer.com/)
- Map: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, through [OpenFreeMap](https://openfreemap.org/) and [OpenMapTiles](https://openmaptiles.org/)
- County borders: [geoBoundaries](https://www.geoboundaries.org/), CC BY 4.0

## Contributors

- [@chiciota](https://github.com/chiciota) — creator, direction and on-device testing
- Claude (Anthropic) and Antigravity / Gemini (Google) — code, tests and release engineering

## License

[GNU General Public License v3.0](LICENSE)
