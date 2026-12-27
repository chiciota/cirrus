# Agent Rules for Cirrus

Cirrus (`io.github.chiciota.cirrus`) is an open-source (GPL-3.0) Android weather application built with Kotlin, Jetpack Compose, and Material 3 (`minSdk 26`). Its primary differentiators are a morning one-line weather summary and official weather alerts shown only when active.

The project roadmap and phase acceptance criteria live in `PLAN.md` at the repository root.

## Core Rules

1. **One phase at a time.** Only work on the current phase in `PLAN.md`. A phase is complete only when all its acceptance criteria pass, not merely when the code compiles.
2. **End-of-phase workflow.** At the end of each phase: run all verification commands, check off completed items in `PLAN.md`, create a commit, then stop and report what should be tested on a physical device.
3. **No hardcoded user-visible strings.** Every user-facing string must exist in both `app/src/main/res/values/strings.xml` (English) and `app/src/main/res/values-ro/strings.xml` (Romanian). English is the default app language, even on Romanian-locale devices; Romanian is chosen in Settings.
4. **Real parser fixtures.** Test all network/feed parsers against real captured responses stored in `src/test/resources`. Never invent API fields.
5. **Strict dependency and permission boundaries.** Do not add new libraries or Android permissions without explicit user approval.
   - **Approved permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, plus permissions merged automatically by planned libraries.
   - **Forbidden permissions:** `REQUEST_INSTALL_PACKAGES`, `ACCESS_BACKGROUND_LOCATION`, `ACCESS_FINE_LOCATION`.
6. **Secrets and remote actions.** Never request, print, commit, or store passwords or signing keys. Never push to remote or create releases without explicit user approval.
7. **Language conventions.** All source code, commit messages (Conventional Commits), and project documentation must be written in English.

## Architecture & Technical Constraints

- **Modules:**
  - `domain/` — pure Kotlin/JVM module (models, `SummaryEngine`, `CountyLocator`, `AlertMatcher`, `ThresholdRules`, unit conversions). Fast unit tests without Android runtime or emulator.
  - `app/` — Android application module organized into `data/` (`remote`, `local`, `location`, `repository`), `ui/` (`theme`, `home`, `details`, `places`, `radar`, `settings`, `components`), `background/` (`workers`, `notifications`), and `widget/` (Glance).
- **Data flow:** Network -> Room -> `Flow` -> `ViewModel` -> Compose. UI reads solely from Room so offline mode works naturally.
- **Navigation:** Use Jetpack Navigation 3 (`androidx.navigation3`) exclusively. Do **not** use `navigation-compose`, `NavController`, or `NavHost`.
- **Charts:** Custom Compose `Canvas` (no third-party charting library).
- **Toolchain (Set B):** AGP `8.13.2`, Gradle `8.14.3`, `compileSdk`/`targetSdk` `36`, `minSdk` `26`, Kotlin `2.3.21`, KSP `2.3.16`, Compose BOM `2026.06.01`, Hilt `2.58`, Room `2.8.5`, Navigation 3 `1.2.2`, Lifecycle `2.10.0`, Core `1.18.0`, Activity `1.13.1`, Coroutines `1.11.0`, kotlinx.serialization `1.11.0`, Retrofit `3.0.0`, OkHttp `5.4.0` (`5.5.x` requires `compileSdk 37`). Do not mix Set A and Set B versions.

## Verification

Run at the end of every phase:

```powershell
./gradlew :domain:test testDebugUnitTest lintDebug assembleDebug
```

When testing on a connected device (ask the user before accessing the device):

```powershell
./gradlew installDebug
```
