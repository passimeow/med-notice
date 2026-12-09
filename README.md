# Med Notice

An offline-first Android medication reminder and as-needed (PRN) dose tracking app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room**.

## Features

- **Scheduled Medication Reminders**: Daily fixed times and custom day-of-week schedules backed by `AlarmManager` with automatic rescheduling across reboots and timezone changes.
- **Persistent 3-Minute Repeat & 4-Option Phone/Watch Interface**: Sends a fresh phone & smartwatch alert every **3 minutes** until you interact—with a custom 2×2 expanded notification card on phones, an instant in-app quick-action sheet on tap, and 4 Wear OS watch actions in exact order: **Take**, **Remind in 5 min**, **Snooze 1 hr**, and **Skip**.
- **Injectable Site & Rotation Tracking**: When adding an **Injectable** medication, configure a fixed area or an ordered multi-site rotation (e.g., `Left Arm → Right Arm`, or 4-site abdomen/thighs, plus custom areas). Reminders, Today cards, Manual Logs, History, and Doctor Exports show **where you injected last time** and suggest the **next site** in your rotation.
- **Quick 1-Tap As-Needed (PRN) Logging**: Track medications like Advil with elapsed time since the last dose, optional minimum dosing intervals (next safe dose countdown + early-dose confirmation), and 24-hour dose counts.
- **Manual & Backdated Logging**: Log saved medications or ad-hoc one-off doses with quick time presets (`Now`, `15m ago`, `30m ago`, `1h ago`, `2h ago`, or custom time picker) and notes.
- **History & Doctor Export**: "Last Taken Overview" strip, searchable/filterable chronological dose timeline, and exportable **Doctor Summary** (share/copy text) or **CSV** file via `FileProvider`.

## Tech Stack

- Kotlin 2.3 · Jetpack Compose (Material 3) · AGP 9.0 · Gradle 9.1
- Room + KSP (`app/schemas/` exported)
- `AlarmManager`, `BroadcastReceiver`, `NotificationCompat`, `FileProvider`
- Minimum SDK: API 26 (Android 8.0+) · Target SDK: API 36

## Building & Testing

```powershell
# Run unit tests
.\gradlew.bat testDebugUnitTest

# Build installable debug APK
.\gradlew.bat assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
