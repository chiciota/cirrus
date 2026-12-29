# Contributing to Cirrus

Thanks for helping. Bug reports, translations and code are all welcome.

## Before you start

- **Bug?** Open an issue with the bug template. Issues are public, so leave your exact location out.
- **New feature?** Open an issue first, so we can agree on it before you spend time on code.

## Setup

You need JDK 21 and the Android SDK (platform 36).

```bash
git clone https://github.com/chiciota/cirrus.git
cd cirrus
./gradlew installDebug
```

No API keys are needed.

## Rules

- **Both languages.** Every text the user sees goes in `values/strings.xml` (English) and `values-ro/strings.xml` (Romanian).
- **Real test data.** Network parsers are tested against real captured replies in `src/test/resources`. Don't invent fields.
- **No new libraries or permissions** without agreeing on them in an issue first.
- **No tracking.** No analytics, crash reporting, ads or accounts. If a change sends anything new off the phone, add it to the About screen.
- **Logic goes in `:domain`.** It is plain Kotlin and its tests run without Android.
- **Accessibility.** Touch targets are at least 48 dp, everything works with TalkBack and with text at 200 %.
- **Calm motion.** Animations explain a change and respect the system's "remove animations" setting. No rain or cloud effects.

## Before you open a pull request

```bash
./gradlew :domain:test testDebugUnitTest lintDebug assembleDebug
```

Use [Conventional Commits](https://www.conventionalcommits.org/), for example `fix(radar): keep the zoom after rotation`.

By contributing you agree that your work is released under the [GPL-3.0](LICENSE).
