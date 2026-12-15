# MEMENTO

A calm, offline life-in-weeks app for Android, with home-screen widgets.
Built for a OnePlus Nord 4 on OxygenOS, works on Android 8.0 (API 26) and later.

> MEMENTO should not constantly remind you that you are going to die.
> It should remind you that you are alive.

## What it does today (milestone 1)

- Onboarding: birth date, then a lifespan in years or a target date you choose.
- Home: how much of the horizon you have lived, your age, weeks and days lived and ahead,
  a line for today, and the full life grid in weeks, months or years.
- Widgets: one widget that adapts to its size (small, wide, tall, large). It draws a
  dot-matrix percentage, the remaining days and, at large sizes, the whole life grid.
- Settings: theme (system, light, dark, true black), accent (signal red or none),
  grid granularity, widget lines, erase everything.

Still to come: the message library screen, morning and evening notifications,
export and restore.

## Privacy

Everything stays on the phone. There is no account, no network permission, no
analytics and no ads. The only permission is `RECEIVE_BOOT_COMPLETED`, so the
widget can schedule its next refresh after a restart. Backups are switched off.

## Install (sideload)

1. Download `MEMENTO-<version>.apk` to the phone.
2. Open it. Android asks to allow installs from that app (Files or Chrome): allow it once.
3. Long-press the home screen, tap Widgets, find MEMENTO, and drag one out.

The APK is signed with a **development key** generated for this project, not a
Play Store key. Keep using the same APK line for updates; an APK signed with
another key will not install over it.

## Build

The project needs JDK 17+ and the Android SDK (compile SDK 36).

```
./gradlew :core:test            # pure Kotlin engine tests
./gradlew assembleRelease       # unsigned release APK unless a keystore is set
./gradlew :app:recordRoborazziDebug   # screenshot renders (Robolectric)
```

To sign during the build, set `MEMENTO_KEYSTORE`, `MEMENTO_KEYSTORE_PASSWORD`,
`MEMENTO_KEY_ALIAS` and `MEMENTO_KEY_PASSWORD`.

CI (`.github/workflows/build.yml`) builds, tests and renders screenshots on every
push to `main` and publishes the results to the `build-output` branch.

## Layout

- `core/` pure Kotlin: life maths, grid, time boundaries, dot font, message library
  and rotation, reminder planning, settings codec. Unit tested.
- `app/` Android: Compose screens, Glance widgets, DataStore persistence.

## Fonts

Inter and JetBrains Mono, both under the SIL Open Font License (see `licenses/`).
