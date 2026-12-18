# Build and install

Gradle project in `katana/` (Android Gradle plugin 9.1.1, Gradle 9.6.0 wrapper, compileSdk/targetSdk 35, minSdk 31). Sources stay in `katana/app/` and the unit tests in `katana/test/`; `assembleDebug` runs the unit tests before packaging.

```powershell
cd katana; .\gradlew.bat assembleDebug
```

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r katana\build\outputs\apk\debug\katana-debug.apk
```

Requirements: `JAVA_HOME` set to a JDK 17+ (Android Studio's `jbr` works), the SDK found through `katana/local.properties` (`sdk.dir=...`, created by Android Studio, not committed) or `ANDROID_HOME`, and a phone connected over USB with USB debugging and "Install via USB" (Xiaomi) enabled.

Signing: if `katana/debug.keystore` exists (key from the old build script, not committed), it signs the APK so `install -r` updates an existing install. Without it the SDK debug key is used; uninstall the old app first.
