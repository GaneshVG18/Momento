# Decision log

**D-001 Pure Kotlin core.** Life maths, rotation, scheduling and the settings codec live in a
module with no Android dependency, so they are fully unit tested and reusable.

**D-002 Build in GitHub Actions.** The workspace this was built in cannot reach Google's Maven
repository, so the Android build, tests and screenshot renders run in CI and publish to the
`build-output` branch.

**D-003 Pinned versions.** Kotlin 2.1.21, AGP 8.10.1, Gradle 8.14.3, Compose BOM 2025.05.01,
Glance 1.1.1, DataStore 1.1.7, compile/target SDK 36, min SDK 26.

**D-004 One widget, many sizes.** Instead of three unrelated widgets, one Glance widget chooses
its layout from its real size (`SizeMode.Exact`), so resizing never shows a cramped or empty
layout. Three receivers exist only so the picker offers three starting sizes.

**D-005 Dot matrix as bitmaps in the widget.** Glance can't load fonts. Drawing the figures into
alpha-only bitmaps and tinting them keeps the identity and follows light/dark without redrawing.

**D-006 Inexact alarms only.** Neither the widget nor reminders use exact alarms. That keeps the
permission list short and is kinder to the battery; the app says plainly that Android may deliver
a few minutes late.

**D-007 Settings as one JSON document.** The same codec stores settings and writes backups, so
there is a single format to keep correct, versioned, with per-field fallback.

**D-008 Messages are deterministic.** Rotation depends on the date, the surface and a random
per-install salt. The same day always shows the same line; no line repeats within a cycle.

**D-009 Unsigned CI build, signed locally.** The repository is public, so the signing key never
goes into it or its CI. The release APK is built unsigned and signed afterwards with a
development key kept outside the repository (APK Signature Scheme v2; min SDK 26 needs no v1).

**D-010 Late night is opt-in and silent.** Its channel has low importance and no vibration. A
sound at 2 am would work against the app's purpose.

**D-011 No navigation library.** Six screens and a back stack of depth two don't need one; an
enum and `BackHandler` keep the code direct.
