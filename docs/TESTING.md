# Device test checklist

Manual checks on the Xiaomi 15T before merging launcher changes. Run them in order; each step lists what to do and what should happen.
Run this once per PowerShell session so `adb` below works:

```powershell
Set-Alias adb "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
```

## 1. Install

```powershell
cd katana; .\gradlew.bat assembleDebug
adb install -r build\outputs\apk\debug\katana-debug.apk
```

- Expect `Success`. "Katana Settings" appears with the katana icon in the app list.

## 2. Set default home

- Open Katana Settings, tap "Default home app", pick Katana.
- Press Home. Expect the Katana home screen over the wallpaper; the Settings row now reads "Katana".
- Back on the home screen does nothing (it never closes).

## 3. Reboot

```powershell
adb reboot
```

- After unlock, expect Katana as home with the same grid, dock, folders and widgets as before.
- The neon clock shows the current time and, once a network is up, the temperature.

## 4. Widgets

- Long-press empty home space, tap "Add widget". Expect the widgets under a heading per app, Katana's first, each with a preview (the app icon if it has none), name, size and description. Same-named ones differ in size, description or a class name.
- Fling through the list. Expect it to stay smooth while previews fill in.
- Type an app or widget name in the search field above the list. Expect only matches and their headings to stay, "No widgets found" for no match, and a tap to add the right one.
- Swipe up and tap the gear next to search. Expect Katana Settings to open.
- Add "Neon clock". Expect it placed and showing time and temperature.
- Add "Neon analog clock". Expect moving hands.
- Add a widget from another app (any third-party one). Expect it to bind, or the system permission prompt, then show.
- Drag a widget to another spot, resize it, remove it. Expect the layout to survive a home restart (`adb shell am force-stop com.local.katana`, then press Home).

## 5. Weather

- In Katana Settings, turn on location and allow "all the time".
- Expect a temperature on the neon clock within a minute (needs network).
- Settings > Home screen > Temperature unit: pick each option. Expect the neon clock and HUD weather to switch between °, °C and °F at once, with the number converted for °F.
- Deny location permanently, tap the location row again. Expect the app settings screen to open.

## 6. Package install and uninstall

Use a small Play Store app as `<pkg>` and put it on home first. `-k` keeps its data; reinstall it from the Play Store (`cmd package install-existing` does not bring back a Play Store app, and HyperOS refuses to uninstall its own apps such as Calculator).

```powershell
adb shell pm uninstall -k --user 0 <pkg>
adb shell am start -a android.intent.action.VIEW -d "market://details?id=<pkg>"
```

- After uninstall, expect it gone from the app list and its home cell empty, without a restart.
- After reinstalling from the Play Store, expect it back in the app list and back in its home cell.
- From the app menu, tap "Uninstall". Expect the system uninstall dialog; system apps have no Uninstall item.
- Open the app menu from the home screen, dock, a folder and the app list. Expect Home, Back and a tap outside to close it, and moving the finger right after the long press to drag the icon.
- Drag an app from the app list onto an empty home cell, an empty dock slot and another app. Expect it to land, and a folder on the last. Drag one already on home: expect "Already on home".
- Set the font size to its largest and open the app menu in the app list. Expect "Hide from app list" in full and a long menu to scroll on screen.

## 7. Screen rotation lock

Force landscape over adb, check the home screen and the app list, then restore auto-rotate:

```powershell
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell settings put system user_rotation 0
adb shell settings put system accelerometer_rotation 1
```

- While forced to landscape, expect home and the app list to stay portrait. Opened apps still rotate.

## 8. HUD styling

- Expect Chakra Petch on home labels, the dock, the app list, folders, menus, dialogs and Settings.
- Settings > Theme > Font: pick each font. Expect Settings to change at once, and home labels, the app list, menus, dialogs and HUD widgets on returning home. The large time of the Katana clock and other apps' widgets keep their own font.
- Font > Import file: pick a TTF or OTF. Expect it applied and listed as "Imported font", also after a force-stop. Pick a photo instead: expect a message and no change.
- Expect the dock in a violet frame and the Remove bar in a pink frame, both with angled corner brackets; dialogs on an opaque violet frame.
- In Settings > Theme, Scanlines is off on a fresh install. Turn it on, go home: expect faint horizontal lines over the whole screen, and taps, drags and drops still work through them.
- Settings > Home screen > Icon border defaults to White hairline. Pick each of the six styles: expect home, dock, folder and app list icons to redraw with it. "Rim from app color" and "Glass tinted by app color" differ per app; grey icons get white. Force-stop and reopen: expect the choice kept.

## 9. HUD widgets

- Add HUD time, HUD battery, HUD weather and HUD next alarm. Expect time and date, a 10-segment bar with percent and status, temperature and condition (after the first weather fetch), next alarm time.
- Tap each Katana widget. Expect the neon clock to open the calendar everywhere except on its temperature, the other clocks and next alarm the alarms, a date the calendar, battery the battery page, and a temperature the weather app (Katana Settings while there is no temperature). In a custom widget each field opens its own app or page.
- Settings: open each page, go back with the title and with the back gesture. Expect the main page, and from there the home screen.
- Plug in the charger: expect "CHARGING" and the lit segments pulsing; unplug: expect a still bar.
- Set or change an alarm in the clock app, go home: expect HUD next alarm to show it (weekday added when not today).
- Long-press a HUD widget, drop in place, Style: change text size, alignment, accent and fields. Expect each change at once. Turning on "Calendar event" asks for calendar access; after allowing, expect the next event when it is sooner than the alarm.
- Add HUD custom. Style > Fields: add every field, move some up and down, remove one. Expect the widget to follow at once and all text to fit at 2x1, 3x2 and full width.
- Add Steps: expect the activity permission prompt only then. Deny it: expect "STEPS NO ACCESS". Remove and add it again, allow: expect a count that rises while walking with the home screen open.
- With Network speed shown, start a download and go home: expect the numbers to change every 3 seconds.
- Move and resize each one, then force-stop and press Home: expect place, size and style kept.

## 10. Home pages

- Long-press empty space, tap "Add page". Expect a second page and dots above the dock.
- Fill every page, then add an app from the app list, then a widget. Expect each to land on a new page when nothing else has room, and the launcher to show that page. Cancel a widget's permission or setup screen: expect no empty page left.
- Swipe between pages, also starting on an icon or widget. Expect the page to follow the finger and settle; a vertical swipe still opens the app list.
- Drag an icon, then a widget, to the side of the screen and hold. Expect the page to turn and the drop to land there.
- "Remove this page" on a page with something on it: expect a message and no change. On an empty page: expect it gone.
- Long-press a widget in the top row and let go: expect its menu, not a removal. Drag an app onto a top-row icon: expect the grid to squeeze below the Remove bar and a new folder.
- Long-press two empty cells with two fingers: expect one menu. Press Home: expect it closed.
- Press Home on page 2: expect page 1. Open an app from page 2 and return: expect page 2.

## 11. App list extras

- Open a few apps. Expect them in the top row of the app list, newest first; the row goes away while searching.
- Long-press and swipe sideways on an empty spot in the recent row. Expect nothing to happen, also on the home screen behind it.
- Search "ma". Expect Maps before Gmail, and Enter to open the first result.
- Search "zqxj". Expect "No apps found" and no letter rail. Tap the clear button: expect the whole list back and the keyboard still open.
- With no hidden apps, look at Settings > Home screen > Hidden apps. Expect the tip there, no arrow, and nothing on a tap.
- Scroll the app list down, go back, open it again. Expect it at the top.
- Long-press an app, "Hide from app list". Expect it gone from the list, recent row and search, but kept on home. Settings > Home screen > Hidden apps brings it back.

## 12. Notification dots

- Settings > System access > Notification dots, allow access. Expect a pink dot on apps with a notification, also on a folder holding one, and no dot once it is cleared. Turn access off: expect no dots.

## 13. Backup

- Export the layout, change the home screen, import the file. Expect the old layout, folders, settings and the widgets that are still placed.
- Import some other file. Expect "Import failed, nothing was changed".
- Open a folder with more apps than fit the screen. Expect it to scroll.

## 14. Theme

- Settings > Theme: pick an accent, a glow color, a glass opacity and a corner shape. Expect Settings, dialogs, dock, app list, folders, icon tiles, blade slash and all Katana widgets to follow.
- Accent color > Custom, enter `000000`. Expect a grey that still reads as text. Enter `xyz` and tap OK: expect an error, with the dialog and the text still there. Move the sliders: expect the preview and the code to follow.
- Pick "From wallpaper" for the glow only, then for the accent only. Expect it checked in that list, and the other color unchanged each time. Import a backup with wallpaper colors from before that: expect both from the wallpaper.
- Turn on "Colors from wallpaper", change the wallpaper, go home. Expect new colors, also on the widgets.
- Force-stop and reopen. Expect the theme kept. Export, reset the theme, import. Expect it back.
- "Reset theme". Expect the violet and pink look again, icons included.

## 15. Cut gestures

- With nothing set, swipe between pages, swipe up for the app list, and draw diagonals. Expect all of them to act as before: a fast steep diagonal up still opens the app list.
- Settings > Cut gestures: set an app, an app shortcut and a folder on three directions. Draw each cut. Expect the blade to follow the finger and the action to run on release.
- Open the picker of a set direction again. Expect it at the current choice, marked "Current", with icons, a search field, and package names under apps with the same name. A set shortcut marks its app and is checked in the second list.
- Draw a cut but bend it back before lifting. Expect no action. Start one on an icon and on a widget: expect no tap.
- With all four set, repeat the page swipes, the app list swipe, and dragging an icon and a widget diagonally. Expect them to work as before.
- Start a page swipe flat and curve it diagonally before lifting, then do the same with an app list swipe. Expect the page to turn and the list to open, and no cut.
- Put a second finger down in the middle of a cut. Expect the blade to vanish and no action.
- Put a cut on a folder, then delete the folder and draw the cut. Expect only a message.
- Uninstall the app on a cut, then draw it. Expect only a message, and "Unavailable, tap to set again" in Settings. Pick "Nothing": expect "Not set".
- Force-stop and reopen: expect the cuts kept. Export, clear them, import: expect them back.

## 16. Loadouts

- Settings > Loadouts and backup > New loadout, name it. Expect it in use, with the same home screen as before.
- Change its accent and icon border, move icons, remove a widget, add another. Switch to Main and back, from Settings and from the home long-press menu. Expect both setups as they were left, with folders and working widgets.
- Force-stop, reopen, switch again. Expect nothing lost.
- Set a cut to a loadout and draw it. Rename the loadout: expect the cut to follow. Delete it: expect only a message.
- Set one loadout for when charging starts and one for when it stops. Plug in and out on the home screen, then inside another app. Expect the switch at once, or on the way back home.
- Set a daily time one minute ahead and wait on the home screen. Expect the switch. Setting a time that has passed today must not switch right away.
- Export, delete a loadout, import. Expect it back. Import a backup from before loadouts: expect the loadouts kept.

## 17. Reactive glow

- Settings > Reactive glow: all four are off on a fresh install, and the home screen looks as before.
- Turn on Low battery, then `adb shell dumpsys battery unplug` and `adb shell dumpsys battery set level 5`. Expect red edges and a red dock frame. `adb shell dumpsys battery reset`: expect the normal look back.
- Turn on Charging and plug in. Expect a slow pulse that stops, but keeps its color, in power saving, and ends when unplugged or full.
- Turn on Weather and Time of day. Expect a glow in rain, snow, fog or storm, else by the hour, and none by day in clear weather.
- With the pulse on, open the app list or another app. Expect no glow there, and no frames drawn by Katana (`adb shell dumpsys gfxinfo com.local.katana`).

## 18. Sheathed apps

- Long-press an app, tap "Sheathe". Expect one explanation the first time ever, and none for the next app. Expect the app dimmed on home, in the dock, in its folder, on the folder's tile and in the app list, also after a force-stop. "Unsheathe" brings it back.
- Tap it in each of those places, open it with Enter from search, with a cut, and through one of its shortcuts. Expect the slash dialog every time.
- Slash across the icon: expect the app to open. A tap, a short stroke or one beside the icon does nothing. The Open button opens it, also with TalkBack. Cancel and Home close the dialog.
- Without usage access, set a daily limit. Expect the usage access page, and the app still opening after a slash until access is allowed.
- Allow access. Expect the minutes used in the dialog, and no way to open the app once the limit is reached.
- Set a daily limit on an app that is not sheathed. Expect it to look and open as before, with the limit named in its menu, until the time is used up; then only the limit message, also from search, a cut and a shortcut.
- Sheathe and unsheathe that app. Expect the limit kept.
- Export, unsheathe, import. Expect it sheathed again with its limit. Import a backup from before limits stood alone: expect its sheathed apps and limits.

## 19. Custom apps

- Long-press an app, tap "Customize". Set a name, an image, a border and a glow. Expect each on home, in the dock, in a folder and on its tile, in the app list and in the recent row, and the dialog to come back after each change.
- Search the custom name. Expect the app. Expect it sorted under that name in the app list.
- Pick something that is not an image, if the picker allows it, or cancel the picker. Expect no change.
- Reset one field, then "Reset all". Expect the normal look back, without old icons left over.
- Change the border style in Settings. Expect apps with their own border to keep it.
- Force-stop and reopen, reboot, and install an update of the app. Expect the custom look kept.
- Export, "Reset all", import. Expect everything back, the image included. Import a backup from before custom apps: expect the custom looks left alone.

## 20. Slash styles

- Settings > Blade slash: change the color, angle and sparks, and tap Preview after each. Expect the change there, in the app list, on menus and when returning home. Expect a cut drawn by hand to keep the finger's angle.
- Expect haptics and sound off at first. Turn both on: expect them with every slash, the sound not in silent or vibrate mode, and neither in power saving outside the preview.
- Long-press an app, tap "Customize", then "Slash". Change each option. Expect the dialog to open with that slash, and the app's long-press menu, launch and sheathed slash to use it while other apps don't. Set an option back to "Same as other apps".
- With many sparks and the slow speed, play a few slashes. Expect no added janky frames (`adb shell dumpsys gfxinfo com.local.katana`).
- Export, change the styles, import. Expect them back, also the ones of single apps.

## 21. Command search

- In the app list search, type `timer 1`. Expect "Start timer: 1 min" above the apps, and a tap to start it in the clock app.
- Type `12*8`. Expect "= 96" and a tap to copy it. Type `12/0` and `12*`: expect no result and no crash.
- Type `wifi`. Expect a tap to open the system Wi-Fi panel. Try the other words from the README too.
- Type the name of an app that is also a command, such as `battery`. Expect the app below the command, and Enter to open the app. Enter runs the command only when no app matches.

## 22. Icon swipes

- Long-press a home app, tap "Swipe down: Not set" and pick a folder. Swipe down on the icon. Expect the folder to open and the app not to. Repeat with an app, a shortcut, and an icon in the dock.
- Tap the icon: expect the app. Long-press and move: expect a drag. Swipe up from it: expect the app list. Swipe sideways from it: expect the page to turn, also when the swipe ends downwards.
- Swipe down on an icon without an action, a folder or empty space: expect the notifications.
- With a cut set for both downward directions, swipe straight down on the icon. Expect the swipe action; a diagonal still cuts.
- Set the swipe to a sheathed app. Expect the slash dialog.
- Delete the folder a swipe opens, then swipe. Expect only a message, and "Swipe down: Unavailable" in the menu.
- Pick "Nothing": expect "Not set" and no action. Remove an app with an action and add it again: expect "Not set".
- Force-stop and reopen: expect the actions kept. Export, clear them, import: expect them back. Import a backup from before icon swipes: expect it to work, without swipe actions.

## 23. Home gestures and menus

- Swipe down on an empty spot and on a widget that does not scroll. Expect the notifications, and no tap on the widget. Swipe down on a widget with a list, such as a calendar or mail widget: expect the list to scroll.
- Swipe between pages, also ending downwards, and draw a set cut downwards. Expect no notifications.
- Swipe down in the app list and with a menu or folder open. Expect no notifications.
- Long-press an empty spot, tap "Wallpaper". Expect a choice of apps, or the only one.
- Long-press a folder, on the grid and in the dock. Expect a menu like an app's, with Open, Rename and Remove. Expect Remove to ask first, and Home to close the menu.
- Long-press a folder and move without lifting. Expect the menu to close and the folder to follow the finger, to another cell or to Remove.

## 24. First-use tutorial

A phone that already has Katana never shows it. Use another phone or user, or, without touching your data, a temporary build with `lastUpdateTime` passed twice in `Tutorial.due(Context)`; do not commit that.

- Set a fresh install as the home app. Expect a card above the dock: swipe up, long-press, draw a cut. Do each: expect the next card after it, and none after the last. The cut only plays the blade while its direction is not set.
- Expect "Next" to move on without doing the step, and "Skip tutorial" to end it. Restart in the middle: expect the same step. Restart after the end: expect no card.
- With TalkBack on, expect each step to be read out, with how to do it in TalkBack, and both buttons to work.
- Install this version over an older one: expect no card.

## 25. Readability

- Set a bright wallpaper. Expect the status bar, clock, date and temperature to read on a dark fade that is gone by the middle of the screen. Tap, long-press and drop an icon in the top row: expect them to work as before.
- Settings > Blade slash, scroll down. Expect the rows to be cut off below the status bar.
- Set the font size to its largest (`adb shell settings put system font_scale 2.0`). Expect names in the app list, its recent row and folders on up to two lines without overlap, and the HUD battery to show "CHARGING" in full while charging. Set it back: expect one line and the same sizes as before.

## Results

One row per run. List only steps that failed or need a note.

| Date | Build (commit) | Device / OS | Result | Notes |
|------|----------------|-------------|--------|-------|
| 2026-12-18 | 82c7f15 | Xiaomi 15T (2506BPN68G), Android 16, HyperOS OS3.0.13.0 | All 7 pass | 4: neon analog resized to 4x2 and kept after force-stop; Translate "Voice" bound without a prompt. 5: permanent location denial not rechecked. 6: home cell refresh checked with `pm disable-user` / `pm enable`. 7: forced landscape over adb (`user_rotation 1`). |
