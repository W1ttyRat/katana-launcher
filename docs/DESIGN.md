# Launcher design

## Goals
- Replace Nova with an own home screen that matches the wallpaper and keeps it visible.
- Reuse the glass icon style for every app without needing an icon pack.
- Host the existing widgets (and any other widget).

## Non-goals (for now)
- Notification shade gesture, double-tap to lock (need accessibility service or hidden APIs).
- Icon pack support for third-party packs, cloud sync.

## Architecture
One APK, `com.local.katana`:
- `ClockWidget`, `AnalogWidget`: existing widget providers.
- `WeatherJob`: JobScheduler job, every 30 min, Open-Meteo temperature from cached coordinates.
- `SettingsActivity`: launcher settings (location, default home, battery exemption, icon border), opened from the home long-press menu.
- New `LauncherActivity`: HOME/DEFAULT category, `singleTask`, `windowShowWallpaper` theme, transparent background.
- New `AppRepo`: queries `PackageManager` for `ACTION_MAIN/CATEGORY_LAUNCHER` activities, listens for package add/remove.
- New `IconRenderer`: composes the glass tile around each app icon (same look as the icon pack), cached on disk.
- New `HomeStore`: home layout (pages, cells, dock, folders, widget placements, swipe actions) persisted as JSON in app files. Cells are numbered page after page, then the dock.
- `Pager`: swipeable home pages, one `GridLayout` each.
- `Dots`: notification listener that keeps the package names with a clearable notification.
- `Custom`: per-app name, image, border style and glow color. Settings are in the "home" prefs, images are 128 px PNG files in `files/custom`, and the backup holds both. They are the same in every loadout.
- `Backup`: export and checked import of the layout and settings. Location and recent apps are left out.
- Widget hosting lives in `LauncherActivity`: `AppWidgetHost` + `AppWidgetManager.bindAppWidgetIdIfAllowed`, placements in `widgets.json`.
- Drawer: swipe-up panel with search field over a blurred/dim wallpaper.

## Key decisions
- Language: Java only. Kotlin was considered and rejected for now; Rust was rejected because a launcher is UI-bound and would still need Java bindings.
- Plain Android views, no libraries, to keep the APK small and the build Gradle-free.
- Weather uses cached foreground location plus background location permission, 30 min period (JobScheduler minimum is 15).
- Widget animations are cross-fade ViewFlippers because RemoteViews cannot run arbitrary animations.

## Risks
- HyperOS restricts background work and auto-start; the weather job and widget animations may need battery "No restrictions".
- Setting the default home app and re-binding widgets after install varies by OS version.
- Device-only behavior (gestures, wallpaper, widget binding) can only be verified on the phone, via adb and Phone Link.
