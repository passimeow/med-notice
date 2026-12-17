# Med Notice

An offline-first Android medication reminder and as-needed (PRN) dose tracking app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room**.

## Features

- **Scheduled Medication Reminders**: Daily fixed times and custom day-of-week schedules backed by `AlarmManager` with automatic rescheduling across reboots and timezone changes.
- **Persistent 3-Minute Repeat & Phone/Watch Quick Actions**: Sends a fresh phone & smartwatch alert every **3 minutes** until you interact—with native 3-action controls in exact order (**Take**, **Snooze 1 hr**, **Skip**) on your notification shade, paired smartwatch, and tap-to-open quick-action sheet.
- **Injectable Area & Side Tracking**: Select an injection area (**Arms**, **Legs**, **Stomach**, or **Other**) once and stay on that area while freely selecting **Left** or **Right** side—with high-contrast **Last Applied** & **Next Side** cards on the Today screen, take dialog, reminder sheet, notifications, and exports.
- **Quick 1-Tap As-Needed (PRN) Logging**: Track medications like Advil with elapsed time since the last dose, optional minimum dosing intervals (next safe dose countdown + early-dose confirmation), and 24-hour dose counts.
- **Manual & Backdated Logging**: Log saved medications or ad-hoc one-off doses with quick time presets (`Now`, `15m ago`, `30m ago`, `1h ago`, `2h ago`, or custom time picker) and notes.
- **History Calendar & Doctor Export**: Condensed monthly **Calendar View** (with taken, injection, and skipped indicators, 1-tap day inspection, compact Last-Taken filter pills, and a 1-tap toggle to grouped **List View**), expandable search, and exportable **Doctor Summary** (share/copy text) or **CSV** file via `FileProvider`.
- **GitHub Update Alerts & In-App Installer**: Checks GitHub Releases automatically on launch and once daily in the background (with an Android notification and dismissible Today banner), shows release notes, and downloads & installs new APK releases directly inside the app.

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
