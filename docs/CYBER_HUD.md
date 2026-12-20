# Cyber HUD design

Target look for the launcher: a game-like heads-up display over the katana wallpaper. Palette stays as in [THEME.md](THEME.md); the violet-to-pink gradient is no longer the default for everything.

## Look
- Thin neon lines, angled corner brackets, monospace labels. Wallpaper stays the main image.
- Font: one bundled OFL monospace font (JetBrains Mono or Space Mono) for labels, readouts, dock and dialogs. (#17)
- Optional faint scanline overlay, off by default. (#17)

## Icons
- Shape: rounded glass tile (current `iconback.png`).
- Rim color is a setting with six choices: white hairline, single accent, rim from app color, top edge only, glass tinted by app color, red accent. (#18)

## Home
- 5x6 grid and 4-slot dock (#5, #6), hosted widgets that move and resize (#7).
- HUD readouts (`HudWidget`) are Katana widgets on that grid, so they are placed, moved and resized like any widget: time and date, battery and charging, weather, next alarm or event, and a custom one where the user picks and orders the fields (#45). Each has style options: text size, alignment, which fields show, accent color. (#19)

## App list
- Swipe up: blurred, dimmed wallpaper, icon grid, A-Z letter rail on the right, search bar at the bottom within thumb reach. (#8)

## Motion: blade slash
- A fast diagonal violet-pink cut; content wipes in along the cut line.
- Plays on: opening the app list, launching an app, unlock / return home, dialogs and menus. (#11)
- Each place can be turned on or off, speed is adjustable (default ~250 ms), and so are color, angle and sparks. Haptics and sound are off by default. Launch slash is off by default because it delays the app by ~150 ms.
- Off when system animations are off or in power saving.

## Settings
- `MainActivity` becomes `SettingsActivity`, opened from the home long-press menu. Holds rim color, slash toggles and speed, scanlines, grid size and the existing permission prompts. (#12)

## Suggested order
#12 settings, #17 font and styling, #18 rim colors, #8 app list, #19 HUD widgets, #11 slash animations.
