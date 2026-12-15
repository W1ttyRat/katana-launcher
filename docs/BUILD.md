# Build and install

No Gradle. `katana/build.ps1` runs aapt2, javac (Android Studio JBR), d8, zipalign and apksigner against the SDK in `%LOCALAPPDATA%\Android\Sdk` (build-tools 36.0.0, android-35).

```powershell
powershell -NoProfile -File katana\build.ps1
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r katana\katana.apk
```

Requirements: phone connected over USB with USB debugging and "Install via USB" (Xiaomi) enabled.
The debug keystore is generated on first build (`katana/debug.keystore`, not committed).
Migrate to Gradle if the launcher grows past a handful of classes (see issue 014).
