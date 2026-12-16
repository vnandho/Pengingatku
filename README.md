# Eling 2.0.5

Native Android reminder and home-screen widget, offline. Application ID and local storage format are retained from v1; existing reminders default to daily repetition.

## V2
- All clock editing, including the time field in new/edit reminder forms, uses the same system numeric keyboard. Two valid hour digits automatically select the minute field. Cancel or Back from widget editing returns to the launcher without saving; confirming the inner time panel in a full note form only updates the draft until the note is saved.
- Widget content is anchored at the top instead of vertically centered. New widgets start at a more compact default height; existing widget bounds remain controlled by the launcher.
- Dashboard clocks open the same numeric time panel as widget clocks. Saving time, new notes, or edited notes from a widget returns to the launcher; dashboard edits return to the dashboard. Missing exact-alarm permission is reported without opening Settings over the launcher on widget saves.
- Tap a widget clock to open a dedicated 24-hour numeric time panel; save changes only to the time, preserving the note, repeat schedule and enabled state.
- Dark green dashboard with upcoming alarm, counts, search, active/inactive filters, add shortcut, swipe and undo.
- Repeat schedules: every day, weekdays, weekends.
- Original transparent home-screen widget restored: glossy individual rows, time/note editing, bell toggle, plus panel, and launcher-based resize. V2 dashboard and repeat schedules remain.
- No polling; alarms re-scheduled on boot, time-zone/time changes, app update, or exact-alarm permission change. Ringing stops after ten minutes.
- MIUI help and permission shortcuts; lockscreen notification visibility is private.

## Build
Source is now versioned directly. GitHub Actions builds the debug APK and uploads it as an artifact. Java 17, Gradle 8.9, SDK 35. No internet permission in the app.

## Device verification checklist
- Install/upgrade with matching signing certificate; verify old notes and alarms remain.
- Redmi Note 9 Pro Android 12: widget resize, tap time/note/bell, overflow count, home/lock screen alarm, notification stop.
- Verify daily/weekday/weekend, reboot, timezone change, permission denied/granted, swipe undo, dark theme, Android 15 system insets.
- MIUI background policies and launcher widget sizing require testing on actual hardware. Force-stop can suppress alarms; no guarantee of exact delivery without permissions.
- RemoteViews supports taps, not arbitrary gesture animations. Swipe is available inside the app only.

## Notes
Debug APKs signed by different keys cannot update an existing install; back up important notes before uninstalling. V2 has not yet been verified on a physical device.
