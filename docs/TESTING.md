# Device test checklist

Manual checks on the Xiaomi 15T before merging launcher changes. Run them in order; each step lists what to do and what should happen.
`adb` below means `& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"`.

## 1. Install

```powershell
powershell -NoProfile -File katana\build.ps1
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r katana\katana.apk
```

- Expect `Success`. "Katana Theme" appears in the app list.

## 2. Set default home

- Open Katana Theme, tap "Default home app", pick Katana.
- Press Home. Expect the Katana home screen over the wallpaper; the Settings row now reads "Katana".
- Back on the home screen does nothing (it never closes).

## 3. Reboot

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reboot
```

- After unlock, expect Katana as home with the same grid, dock, folders and widgets as before.
- The neon clock shows the current time and, once a network is up, the temperature.

## 4. Widgets

- Long-press empty home space, add "Neon clock". Expect it placed and showing time and temperature.
- Add "Neon analog clock". Expect moving hands.
- Add a widget from another app (any third-party one). Expect it to bind, or the system permission prompt, then show.
- Drag a widget to another spot, resize it, remove it. Expect the layout to survive a home restart (`adb shell am force-stop com.local.katana`, then press Home).

## 5. Weather

- In Katana Theme, turn on location and allow "all the time".
- Expect a temperature on the neon clock within a minute (needs network).
- Deny location permanently, tap the location row again. Expect the app settings screen to open.

## 6. Package install and uninstall

Use any user-installed app as `<pkg>` (`adb shell pm list packages -3`).

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell pm uninstall -k --user 0 <pkg>
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell cmd package install-existing <pkg>
```

- Put the app on home first. After uninstall, expect it gone from the app list and its home cell empty, without a restart.
- After reinstall, expect it back in the app list and back in its home cell.
- From the app menu, tap "Uninstall". Expect the system uninstall dialog; system apps have no Uninstall item.

## 7. Screen rotation lock

- Turn on auto-rotate in quick settings, rotate the phone to landscape on the home screen and in the app list.
- Expect home to stay portrait. Opened apps still rotate normally.

## Results

| Date | Build (commit) | Device / OS | Step | Result | Notes |
|------|----------------|-------------|------|--------|-------|
