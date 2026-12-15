# 001 Live temperature every 30 minutes

Status: open
Depends on: none

## Goal
Add ACCESS_BACKGROUND_LOCATION so WeatherJob can use the last known location in the background, replacing the cached-coordinates workaround.

## Done when
- Permission requested in MainActivity (two-step: coarse first, then 'Allow all the time').
- Job refreshes coordinates and temperature every 30 min without opening the app.
- Temperature on the clock widget changes after moving or waiting, verified on the phone.
