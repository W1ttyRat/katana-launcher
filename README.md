<p align="center">
  <img src="docs/images/icon.png" width="112" alt="Katana app icon: a sword planted in a hill in front of a violet moon">
</p>

# Katana launcher

Custom Android home screen with a dark violet and pink cyber HUD look. One small APK (`com.local.katana`), plain Java, no libraries: the launcher, seven widgets and glass-styled icons for every app.

Built for and tested on a Xiaomi 15T (HyperOS 3, Android 16). Needs Android 12 or newer.

<p align="center">
  <img src="docs/images/home.jpg" width="32%" alt="Home screen with clock, battery and weather widgets, glass app icons, a folder and the dock">
  <img src="docs/images/widgets.jpg" width="32%" alt="All seven Katana widgets placed on the home grid">
  <img src="docs/images/app-list.jpg" width="32%" alt="App list with recently used apps on top, the A-Z letter rail on the right and the settings gear next to search">
</p>

## In action

| Find an app | Cut to open | Switch loadout | Sheathed app |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/app-list.gif" width="200" alt="Swiping up to open the app list and searching for an app"> | <img src="docs/images/cut-gesture.gif" width="200" alt="A diagonal cut across the home screen opening the Work folder"> | <img src="docs/images/loadout.gif" width="200" alt="A diagonal cut switching from the violet Main loadout to the cyan Night loadout"> | <img src="docs/images/sheathed.gif" width="200" alt="Tapping a dimmed icon and slashing across it in the dialog that opens"> |
| Swipe up for all apps, then type to search. | Draw a diagonal cut to open an app, shortcut or folder. | Change layout, dock, colors and icon borders at once. | Distracting apps open only after a slash or a tap on Open. |

| App menu | Custom apps | Reactive glow |
|:---:|:---:|:---:|
| <img src="docs/images/app-menu.jpg" width="260" alt="Long-press menu of an app with Remove, Swipe down, Customize, Sheathe, Daily limit, App info and Uninstall"> | <img src="docs/images/custom-apps.jpg" width="260" alt="Three apps with their own names, borders and glow colors"> | <img src="docs/images/reactive-glow.jpg" width="260" alt="Screen edges and dock frame glowing pink while charging"> |
| Long-press an app for its options, and its shortcuts when Katana is the home app. | Give an app its own name, image, border and glow. | The edges react to battery, charging, weather and time. |

| Quick commands | Home menu | First-use tutorial |
|:---:|:---:|:---:|
| <img src="docs/images/quick-command.jpg" width="260" alt="Typing 12*8 in the app list search shows the result 96 on top"> | <img src="docs/images/home-menu.jpg" width="260" alt="Home screen menu with Add widget, Wallpaper, Settings and Add page"> | <img src="docs/images/tutorial.jpg" width="260" alt="Tutorial card above the dock explaining the swipe up"> |
| Calculate, set a timer or open a system control from the search. | Long-press an empty spot on the home screen. | Three short steps on a new install. |

The cut, loadout and sheathed clips are slowed down.

## Features

- **Home screen:** up to 9 pages, 3 to 8 columns and rows, a 4-slot dock, folders, and drag and drop. Swipe down for notifications.
- **App list:** recently used apps on top, search at the bottom and an A-Z rail on the side. Apps can be hidden from it.
- **Quick commands:** type `timer 10`, `12*8` or `wifi` in the search, then tap the result. Timers also take `30s` or `2h`, a calculation is copied, and `wifi`, `internet`, `bluetooth`, `volume`, `nfc`, `airplane`, `location`, `display`, `sound` and `battery` open the system's own controls.
- **Cut gestures:** four directions, each set to an app, app shortcut, folder or loadout.
- **Icon swipes:** swipe down on a home screen app to run a second action: an app, app shortcut, folder or loadout.
- **Loadouts:** switch by hand, with a cut, at a time of day or when charging starts or stops.
- **Sheathed apps:** open only after a slash.
- **Daily limits:** for any app, sheathed or not.
- **Custom apps:** name, image, border style, glow color and slash style per app. Each one can be reset.
- **Notification dots:** on apps and folders, off until you allow notification access. Only app names are read, and nothing leaves the phone.
- **Widgets:** seven of Katana's own, plus widgets from any other app. Move and resize them on the grid.
- **Icons:** every app icon is drawn on a glass tile, with six border styles and four sizes. No icon pack needed.
- **Themes:** accent and glow color, each a preset, your own or from the wallpaper, plus glass opacity and corner shape. One tap resets it all.
- **Fonts:** four built-in choices, or your own TTF or OTF file.
- **Blade slash:** plays when you open the app list, launch an app, return home or open a menu. Each one can be turned off, and the speed, color, angle and sparks are adjustable. Haptics and a sound are optional.
- **Reactive glow:** red on low battery, a pulse while charging, and colors for weather and time of day. Each one is off until you turn it on.
- **Backup:** export the home screen, folders, settings, custom apps and loadouts to a file and import it again.
- **Scanlines:** optional faint lines over the home screen, off by default.

## Widgets

| Widget | Default size | Shows |
|---|---|---|
| Neon clock | 4x2 | Time, date and temperature, with a pulsing blade glow |
| Neon analog clock | 2x2 | Analog clock with a pulsing ring |
| HUD time | 3x2 | Time and date |
| HUD battery | 2x1 | 10-segment bar, percent and charging status |
| HUD weather | 2x1 | Temperature and condition |
| HUD next alarm | 2x1 | Next alarm or calendar event, whichever is sooner (events need calendar access) |
| HUD custom | 3x2 | Fields you add, remove and reorder under Style > Fields: time, date, battery, RAM, storage, steps, network speed, weather, next alarm |

All of them can be resized. HUD widgets also have a Style menu for text size, alignment, accent color and which fields show. Tapping one opens the matching app: alarms for the time, the calendar for the date, the battery page, or your weather app. The neon clock opens the calendar, or your weather app from the temperature. Fields of a custom widget each open their own. Settings > Home screen > Temperature unit picks °, °C or °F. Weather comes from [Open-Meteo](https://open-meteo.com) and needs location access. Steps are counted from when you add the field and need physical activity access; RAM, steps and network speed update every 3 seconds while the home screen is visible.

<p align="center">
  <img src="docs/images/widget-picker.jpg" width="32%" alt="Widget picker with a search field and a preview, size and description of each widget">
</p>

To add one, long-press an empty spot on the home screen and tap "Add widget". Search matches widget and app names.

## Icon styles

<p align="center">
  <img src="docs/images/icon-styles.jpg" alt="The same four app icons in each of the six border styles">
</p>

The APK also works as an icon theme in Nova Launcher, with the white hairline style.

## Folders and settings

<p align="center">
  <img src="docs/images/folder.jpg" width="32%" alt="Open folder on a glass panel over the dimmed home screen">
  <img src="docs/images/settings.jpg" width="32%" alt="Katana settings with a page for each topic, from Theme to System access">
  <img src="docs/images/icon-border.jpg" width="32%" alt="Icon border picker in a HUD-framed dialog">
</p>

On a new install, a short tutorial on the home screen shows the three basics: swipe up for apps, long-press for options, draw a cut.

Long-press an empty spot on the home screen to add a widget, change the wallpaper, add or remove a page, or open Settings. Long-press a folder to open, rename or remove it. When the home screen is full, the next app or widget you add gets a new page by itself. To move an icon or widget to another page, drag it to the side of the screen and hold it there. Settings also opens from the gear next to search in the app list, or from the Katana Settings app.

Cut gestures are set in Settings > Cut gestures. A direction that is set also catches page swipes, app list swipes, icon swipes and scrolling in a widget that are slanted that way, so keep those straight.

To give an app a swipe action, long-press it on the home screen or in the dock and tap "Swipe down". Pick "Nothing" to clear it. Each loadout has its own, and removing the app from the home screen clears it.

To hide an app, long-press it in the app list. Settings > Home screen > Hidden apps brings it back.

To sheathe an app, long-press it anywhere and tap Sheathe. "Daily limit" in the same menu works for any app, sheathed or not, and needs usage access; once the time is used up, Katana does not open the app until midnight. It does not close an app that is already open, and notifications, Katana widgets and other apps can still open it.

Settings > System access > Notification dots opens the notification access page. If Android calls it a restricted setting because the APK was downloaded, open App info for Katana, tap the menu and allow restricted settings first.

Importing a backup replaces the current layout. Widgets come back only if they are still on the home screen or in a loadout, so on a new phone they have to be added again.

## Blade slash

<p align="center">
  <img src="docs/images/slash.jpg" width="32%" alt="A glowing pink cut with sparks opening the app list over the home screen">
</p>

The cut that opens the app list, caught halfway.

## Theme

<p align="center">
  <img src="docs/images/theme-cyan.jpg" width="32%" alt="Home screen with a cyan accent and amber glow">
  <img src="docs/images/theme-green.jpg" width="32%" alt="Home screen with a green accent, cyan glow, sharp corners and accent-colored icon borders">
  <img src="docs/images/theme-red.jpg" width="32%" alt="Home screen with a red accent, orange glow and icon borders in each app's color">
</p>

Accent, glow and corners can be changed in Settings > Theme, icon borders in Settings > Home screen. The table lists the default colors, see [Theme and palette](docs/THEME.md).

| Background | Surface | Lavender | Violet glow | Hot pink | Eye red |
|---|---|---|---|---|---|
| `#0D0E14` | `#272831` | `#A7A5C4` | `#8F86FF` | `#FF2D8A` | `#E8174F` |

Labels, menus and HUD readouts use Chakra Petch. Settings > Theme > Font also offers the system font, JetBrains Mono, Rajdhani, or a TTF or OTF file of your own. On another launcher, HUD widgets always use Chakra Petch. Panels are see-through glass, so the wallpaper stays visible.

## Download

Get the APK from [Releases](https://github.com/W1ttyRat/katana-launcher/releases), allow installs from unknown sources and open it. Then open Katana Settings, tap "Default home app" and pick Katana. Releases are test builds signed with a debug key. The latest one, v0.2.0, is older than this page, so build from source to get everything shown here.

## Build from source

With the phone connected over USB and USB debugging on:

```powershell
cd katana; .\gradlew.bat assembleDebug
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r build\outputs\apk\debug\katana-debug.apk
```

Requirements and signing are covered in [docs/BUILD.md](docs/BUILD.md).

## Documentation

- [Design and architecture](docs/DESIGN.md)
- [Cyber HUD look](docs/CYBER_HUD.md)
- [Theme and palette](docs/THEME.md)
- [Build and install](docs/BUILD.md)
- [Device test checklist](docs/TESTING.md)
- [Original theme setup notes](katana/THEME_GUIDE.md)
- [Issues and planned work](https://github.com/W1ttyRat/katana-launcher/issues)
