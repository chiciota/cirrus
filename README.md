# Cirrus

Open-source Android weather app built with Kotlin, Jetpack Compose, and Material 3.

Cirrus focuses on clarity: a **one-line daily summary** you can read in two seconds and **official weather alerts** shown only when active—with no ads, no analytics, no accounts, and no Google Play Services dependency.

## Architecture

- `:domain` — Pure Kotlin module for domain models, summary generation, offline county lookup, alert matching, threshold rules, and unit conversions.
- `:app` — Android application using Jetpack Compose, Material 3, Navigation 3, Hilt, Room (via KSP), DataStore, WorkManager, Glance widgets, and MapLibre.

Data flows unidirectionally: Network → Room → `Flow` → ViewModel → Compose.

## Tech Stack

- **Android:** `minSdk 26` (Android 8.0), `compileSdk` / `targetSdk 36`
- **Language & UI:** Kotlin `2.3.21`, Jetpack Compose (BOM `2026.06.01`), Material 3, Navigation 3 `1.2.2`
- **DI & Persistence:** Hilt `2.58`, Room `2.8.5` (KSP `2.3.16`)
- **Build:** AGP `8.13.2`, Gradle `8.14.3`, JDK 21

## Building & Testing

```bash
./gradlew :domain:test testDebugUnitTest lintDebug assembleDebug
```

Install the debug build on a connected device:

```bash
./gradlew installDebug
```

## Data Sources

- Weather & air quality: [Open-Meteo](https://open-meteo.com/) (CC BY 4.0)
- Official alerts (Romania): [Meteoalarm](https://feeds.meteoalarm.org/) (EUMETNET members, CC BY 4.0)
- Administrative boundaries: [geoBoundaries](https://www.geoboundaries.org/) (CC BY 4.0)
- Radar & basemap: [RainViewer](https://www.rainviewer.com/) & [OpenFreeMap](https://openfreemap.org/)

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
