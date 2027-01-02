<div align="center">

<a href="https://github.com/passimeow/med-notice/releases/latest">
  <img src="docs/banner.png" alt="Med Notice — Privacy-First Android Medication Tracker & Reminders" width="100%" />
</a>

<br /><br />

**Material 3 Expressive Android medication reminder, injectable site rotation tracker, home screen widget, dose history calendar, and private backup & restore.**

[![Latest Release](https://img.shields.io/github/v/release/passimeow/med-notice?style=for-the-badge&color=006773&label=Latest%20APK)](https://github.com/passimeow/med-notice/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/passimeow/med-notice/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Material%203-Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Offline First](https://img.shields.io/badge/Data-100%25%20On--Device-2E7D32?style=for-the-badge)](#privacy--permissions)

[Features](#key-features) •
[Screenshots](#screenshots) •
[Installation](#installation) •
[Privacy & Permissions](#privacy--permissions) •
[Tech Stack](#architecture--tech-stack) •
[Build from Source](#building--testing)

</div>

---

**Med Notice** is a clean, native Android application built with Material 3 Expressive that makes daily medications, as-needed (PRN) pain relievers, weekly injectables, archiving, and device-to-device backups effortless—without accounts, subscriptions, ads, or cloud tracking.

## Screenshots

<div align="center">
<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/today-dashboard.png" alt="Today Dashboard" width="210" /><br />
      <sub><b>Today Dashboard</b><br />PRN quick-log, cooldown timers &amp; last injection site</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/history-calendar-light.png" alt="History Calendar Light Mode" width="210" /><br />
      <sub><b>History Calendar</b><br />Monthly adherence dots &amp; grouped day cards</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/history-calendar-dark.png" alt="History Calendar Dark Mode" width="210" /><br />
      <sub><b>Dark Mode &amp; Collapsible Filters</b><br />Compact filter toggle with remembered state</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/medications-cabinet.png" alt="Medications Cabinet Active Tab" width="210" /><br />
      <sub><b>Medications Cabinet</b><br />Active, Paused &amp; Archived tabs with 1-tap archive</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/medications-archived.png" alt="Archived Medications Tab" width="210" /><br />
      <sub><b>Archived Medications</b><br />Retains all history, last dose taken &amp; 1-tap Restore</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/widget-upcoming-light.png" alt="Upcoming Medications Home Widget (Light)" width="250" /><br />
      <sub><b>Interactive Home Widget (Light)</b><br />1-tap Take, injection Site &amp; + Log pill</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/widget-upcoming-dark.png" alt="Upcoming Medications Home Widget (Dark)" width="250" /><br />
      <sub><b>Interactive Home Widget (Dark)</b><br />Resizable 2–4 rows with live progress badge</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/settings-menu.png" alt="Settings Menu with App Colors, Backup & Updates" width="230" /><br />
      <sub><b>Settings Menu (from History Gear)</b><br />App vs Wallpaper colors, Backup &amp; Restore, Archive Manager &amp; Updates</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/backup-import-dialog.png" alt="Import Backup Dialog (Replace or Merge)" width="250" /><br />
      <sub><b>Private Backup &amp; Restore</b><br />Device storage or personal cloud JSON transfer with Replace or Merge</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/reminder-action-sheet.png" alt="Reminder Action Sheet & Injection Site Picker" width="250" /><br />
      <sub><b>Reminder Quick-Action &amp; Site Rotation Sheet</b><br />Sticky area selector, last-applied callout &amp; Take / Snooze 30 min / Skip</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/archived-manager.png" alt="Archived Medications Manager" width="230" /><br />
      <sub><b>Archived Medications Manager</b><br />Inspect all archived meds, restore to Active, or delete permanently</sub>
    </td>
  </tr>
</table>
</div>

---

## Key Features

### Material 3 Expressive Design & Interactive Home Screen Widget
- **Material 3 Expressive design language**: Bold editorial typography, vibrant signature Teal + Coral/Amber tonal hierarchy (with optional **Material You wallpaper colors** on Android 12+), organic scalloped celebration motifs, spring-morphing connected button groups, full-pill primary actions, and Material 3's compact **Short Navigation Bar**.
- **Interactive Upcoming Medications widget**: Pin the resizable Material 3 Expressive widget directly from inside Med Notice (Updates/Settings dialog → **Add**) or your launcher's widget picker to view today's upcoming scheduled doses and active PRN reminders, check off doses in 1 tap (**✓ Take**), jump straight into injection site selection (**Site →**), or tap **+ Log** to record an as-needed dose instantly.

### Organized Medication Cabinet (Active, Paused & Archived)
- **Active, Paused & Archived tabs**: Quickly switch between currently active medications, temporarily paused routines, and archived past prescriptions with live per-tab counts.
- **Non-destructive archiving**: Archive any medication from its card or the Edit screen to immediately stop reminders and hide it from Today and the home widget while **retaining all medication settings, schedules, injection site history, full dose logs, and last dose taken**—and restore it to Active anytime in 1 tap.

### Persistent Reminders & Smartwatch Quick Actions
- **Flexible scheduling**: Create daily fixed-time schedules or custom day-of-week routines backed by Android's `AlarmManager`, automatically restored after device reboots and timezone changes.
- **Persistent 3-minute repeat alerts**: If a dose reminder goes unanswered, Med Notice posts a fresh heads-up alert and smartwatch buzz every **3 minutes** until you interact with it.
- **Native phone & watch actions**: Act directly from the Android notification shade, paired Wear OS watch, or bridged smartwatch in exact order: **Take**, **Snooze 30 min**, or **Skip**—or tap the notification to open the quick-action sheet.

### Injectable Area & Side Rotation Tracking
- **Sticky area selection**: Choose **Arms**, **Legs**, **Stomach**, or **Other** (custom area) once. Med Notice stays on your chosen area when logging while letting you pick **Left** or **Right** side freely (and automatically remembers if you switch areas).
- **High-visibility site history**: Prominent **LAST APPLIED** and **NEXT SIDE** panels appear directly on the Today screen, dose confirmation dialog, reminder sheet, and reminder notifications—so you never have to guess where your last injection went.

### As-Needed (PRN) Next-Dose Reminders & Manual Logging
- **Opt-in next-dose reminders**: When logging an as-needed medication like Advil (or via the bell button on any PRN card), toggle **"Remind me for next dose"** using its minimum dosing interval or a custom time—firing full phone & smartwatch notifications (**Take**, **Snooze 30 min**, **Skip**) with optional chained follow-up reminders.
- **Clutter-free Today screen**: PRN medications only appear on the Today screen while they have an active cooldown or pending reminder, keeping Today focused on what matters right now while all saved PRN meds remain accessible in **Log Dose** and **Medications**.
- **Minimum dosing intervals & backdating**: Track elapsed time since your last dose, rolling 24-hour counts, safety cooldown confirmations, quick backdating presets (`Now`, `15m ago`, `30m ago`, `1h ago`, `2h ago`, or custom time), notes, and ad-hoc entries.

### Condensed History Calendar & Clinical Exports
- **Monthly calendar view**: See an entire month of adherence at a glance with color-coded day indicators (**Taken**, **Injection**, **Skipped**), monthly totals, and a 1-tap **Today** jump pill.
- **Collapsible medication filters & search**: Filter the calendar and timeline using a compact, collapsible **Last Taken** pill strip (whose collapsed state persists across sessions) plus an expandable search bar for medication names, injection sites, and notes.
- **Doctor Summary & CSV export**: Share or copy a clean plain-text **Doctor Summary** or export a standard **RFC-4180 CSV** file of your dose history via Android's share sheet (`FileProvider`).

### Private Backup & Restore (Device Storage & Personal Cloud)
- **Full device-to-device transfer**: Export a clean UTF-8 JSON backup containing all Active, Paused, and Archived medications, schedules, injection site rotation rules, full dose history, active PRN reminders, and app preferences.
- **Device storage & personal cloud only**: Back up and import directly through Android's system file picker (Storage Access Framework) or Share Sheet—supporting on-device storage (`Downloads` / `Documents`) and your own personal cloud apps (**Google Drive**, **OneDrive**, **Dropbox**, **Nextcloud**, etc.) with **zero cloud accounts, zero third-party SDKs, and zero developer servers**.
- **Choose Replace or Merge on import**: Preview the exact contents of any backup before restoring, then choose **Replace existing data** (clean 1:1 new-device restore) or **Merge with existing data** (keeps existing entries while deduplicating medications, schedules, and dose logs).

### Dedicated Settings Menu & Archived Medications Manager
- **Quick gear shortcut**: Open **Settings** from the gear icon on the top-left of the **History** tab (badged automatically when an app update is ready).
- **Broken-out App Colors selector**: Choose visually between **App Colors** (Med Notice's signature Teal & Coral palette) and **Wallpaper** (Android 12+ Material You dynamic colors).
- **Archived Medications manager**: View every archived medication in one dedicated list with its **Last taken** timestamp and retained dose count, restore any medication back to Active, or permanently delete it from archive (with an optional toggle to also remove or keep its historical dose logs).
- **Unified App Updates & Widget controls**: Check for GitHub releases, toggle daily update notifications, and pin the **Upcoming Medications** home screen widget in 1 tap right from Settings.

### Automatic GitHub Release Updates
- **Stay current effortlessly**: Checks GitHub Releases automatically on launch and once daily in the background, notifying you politely when a newer version is posted.
- **Direct in-app installation**: Read release notes, stream the verified `.apk` download with live progress, and upgrade in-place without losing any saved medications or history.

---

## Installation

> **Requires Android 8.0 (API 26) or newer.**

1. Open the [**Latest Release**](https://github.com/passimeow/med-notice/releases/latest) page on your Android phone.
2. Download the attached `MedNotice-v*-debug.apk` asset.
3. Open the downloaded file to install (enable **Install unknown apps** if prompted by Android).
4. Grant **Notifications** (and **Alarms & reminders** on Android 12+) inside Med Notice for reliable dose reminders.

Once installed, Med Notice will automatically alert you when future releases are published on GitHub and let you download and install updates directly from inside the app.

---

## Privacy & Permissions

All medications, schedules, injection sites, and dose logs are stored **exclusively on your device** in a local SQLite database (`Room`). Med Notice does **not** require an account, does **not** send health data to any server, and includes **zero** analytics or tracking SDKs.

| Permission | Purpose |
| --- | --- |
| `POST_NOTIFICATIONS` | Deliver scheduled dose reminders and optional app update alerts. |
| `SCHEDULE_EXACT_ALARM` | Fire scheduled dose reminders and 3-minute repeats accurately on time. |
| `RECEIVE_BOOT_COMPLETED` | Automatically restore active medication alarms after your phone restarts. |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Used **only** to check GitHub Releases and download official app updates. |
| `REQUEST_INSTALL_PACKAGES` | Launch Android's package installer when you choose to install an in-app update. |

---

## Architecture & Tech Stack

- **Language & UI**: Kotlin `2.3.20` · Jetpack Compose (Material 3, light & dark themes)
- **Persistence**: AndroidX Room `2.8.5` + KSP (`app/schemas/` versioned migrations)
- **Scheduling & Notifications**: `AlarmManager`, `BroadcastReceiver`, `NotificationCompat` + `WearableExtender`
- **Updates & Sharing**: Dependency-free GitHub Releases API client (`HttpURLConnection` + custom RFC-8259 JSON parser), verified APK streaming downloader, `FileProvider`
- **Build System**: Android Gradle Plugin `9.0.1` · Gradle `9.1.0` · JDK 17 · Min SDK `26` · Target SDK `36`

```text
app/src/main/kotlin/com/mednotice/app/
├── backup/         # Zero-dependency JSON backup serializer, schema validator & Replace/Merge matcher
├── data/           # Room entities, DAO, non-destructive migrations, repository
├── di/             # Lightweight manual dependency container (AppContainer)
├── domain/         # Pure Kotlin calculators (schedules, PRN intervals, injection rotation, calendar grid, CSV/summary exporter)
├── notifications/  # AlarmManager scheduler, ReminderReceiver, BootReceiver, Wear OS-ready NotificationHelper
├── update/         # GitHub Releases API client, semantic version comparator, daily update scheduler, APK downloader/installer
├── widget/         # Home screen Upcoming Medications AppWidgetProvider & responsive state builder
└── ui/             # Jetpack Compose screens (Today, Medications, Add/Edit, History Calendar, Settings, Archived Manager)
```

---

## Building & Testing

```powershell
# Run all local JVM unit tests (Windows PowerShell)
.\gradlew.bat testDebugUnitTest

# Build an installable debug APK
.\gradlew.bat assembleDebug
```

```bash
# macOS / Linux
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The generated APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
