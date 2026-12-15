# Spec checklist

Status: ✓ done, ◐ partly, ○ not yet. "Verified" means by unit or Robolectric tests in CI;
nothing here has been checked on a physical phone by the builder.

## Life engine
- ✓ Birth date, lifespan in years or a custom target date
- ✓ Weeks, months and years grids
- ✓ Leap years, month lengths (java.time); time zone read at the edges
- ✓ Never implies a known date of death ("horizon", "ahead", beyond-horizon handled gently)

## Widgets
- ✓ Small, medium, large, plus tall layout; free resizing
- ✓ Dark, light and true black; accent or mono
- ✓ Pre-onboarding state
- ✓ Updates after settings change, reboot, time and zone change, app update
- ✓ Battery: one inexact alarm, no polling, no minute-exact promise

## Messages
- ✓ 99 original lines in 11 themes, offline
- ✓ Deterministic rotation, per-install order, no repeats within a cycle
- ✓ Favourites (home, lines screen, reminder Save button), widget "only saved lines"

## Notifications
- ✓ Morning 08:00, evening 19:30, opt-in silent late night 02:00
- ✓ Times, days, quiet hours, Later (snooze) configurable
- ✓ POST_NOTIFICATIONS asked only on opt-in; blocked state explained with a way to fix it
- ✓ Channels per kind; reboot / time-zone / DST handling; duplicate and stale delivery dropped
- ✓ No exact alarms

## Screens
- ✓ Onboarding, life configuration, home, weeks grid
- ✓ Lines (messages), reminders, appearance and general settings, privacy and about (in Settings)

## Privacy
- ✓ Local only, no internet permission, no analytics, backups disabled
- ✓ Erase everything, export and restore, corrupted data handling

## Delivery
- ✓ Release APK (signed with a development key)
- ✓ Docs: README, architecture, decisions, this checklist, test results
- ◐ Screenshots are Robolectric renders, not phone captures
- ○ Testing on a physical OnePlus Nord 4
