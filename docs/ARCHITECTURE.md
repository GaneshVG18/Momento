# Architecture

MEMENTO has two modules and no network layer.

```
core/  pure Kotlin (JVM). No Android imports, so every rule is unit tested on any machine.
app/   Android: Compose screens, Glance widgets, DataStore, alarms and notifications.
```

## core

| Package | What it owns |
|---|---|
| `life` | `LifeConfig` (birth date + lifespan or a target date), `LifeCalculator` (age, days and weeks lived and ahead, percentage in tenths, birthday, beyond-horizon), `LifeGrid` (weeks, months or years as cells), `GridFit` (densest grid that fits a box), `TimeBoundaries` (next midnight / part of day, for widget refresh) |
| `messages` | `MessageLibrary` (99 original lines with stable ids), `MessageRotation` (deterministic, no repeats within a cycle, per-install order), `MessagePools` (which themes fit which part of the day) |
| `schedule` | `ReminderPlanner`: next trigger for a reminder, quiet hours, snooze, duplicate and stale delivery rules, DST gaps |
| `settings` | `MementoSettings` (everything configurable) and `SettingsCodec` (versioned JSON, field-by-field fallback) |
| `dots` | `DotFont`, an original 5x7 dot-matrix font used by the app and the widget |
| `format` | Grouped numbers, ages, plurals |

All date maths uses `java.time` with `LocalDate`, so leap years and month lengths are exact and
time zones only matter at the edges (what "today" is), which the app reads from the system zone.

## app

- **Data:** `SettingsRepository` keeps one JSON document (the same format as a backup file) in
  Preferences DataStore. A corrupted file is replaced with defaults; a field that fails to parse
  falls back to its default without losing the rest.
- **UI:** one activity, Compose, a small enum-based screen switch (no navigation library).
  `AppViewModel` combines settings with a minute clock so the day rolls over while open.
- **Widgets:** `MementoWidget` (Glance, `SizeMode.Exact`) picks one of four layouts by size.
  Dot-matrix figures and the grid are drawn into small alpha bitmaps and tinted per theme, because
  Glance cannot use custom fonts. Three receivers offer three starting sizes of the same widget.
- **Refresh:** `WidgetRefresh` sets one inexact alarm for the next midnight or part-of-day change,
  plus `updatePeriodMillis` (3 h) as a safety net, plus an immediate refresh after any setting
  changes, a reboot, a time or zone change, or an app update.
- **Reminders:** `Reminders` owns three notification channels and one inexact
  `setAndAllowWhileIdle` alarm per kind. `ReminderReceiver` posts, dedupes by local date, handles
  Save and Later, and schedules the next one. Everything is recomputed from settings after a
  reboot, a time change or any settings change, so alarms never pile up.
- **Backup:** export writes the settings JSON through the system file picker; restore reads at most
  256 KB, decodes, and changes nothing if the file isn't a MEMENTO backup.

## Permissions

`RECEIVE_BOOT_COMPLETED` and, from Android 13, `POST_NOTIFICATIONS` (asked only when reminders are
turned on). No internet, no exact alarms, no storage permission, backups disabled.
