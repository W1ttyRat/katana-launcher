# Builds katana.apk without Gradle: aapt2, javac, d8, zipalign, apksigner.
$sdk="$env:LOCALAPPDATA\Android\Sdk"; $bt="$sdk\build-tools\36.0.0"; $jar="$sdk\platforms\android-35\android.jar"
$jbr="C:\Program Files\Android\Android Studio\jbr\bin"; $app="$PSScriptRoot\app"; $o="$PSScriptRoot\out"
Remove-Item $o -Recurse -Force -ErrorAction SilentlyContinue; New-Item -ItemType Directory $o\gen,$o\cls | Out-Null
& "$bt\aapt2.exe" compile --dir "$app\res" -o "$o\res.zip"; if($LASTEXITCODE){exit 1}
& "$bt\aapt2.exe" link -o "$o\base.apk" -I $jar --manifest "$app\AndroidManifest.xml" --min-sdk-version 31 --target-sdk-version 35 --java "$o\gen" "$o\res.zip"; if($LASTEXITCODE){exit 1}
$src=Get-ChildItem "$app\src","$o\gen" -Recurse -Filter *.java | % FullName
& "$jbr\javac.exe" --release 11 -cp $jar -d "$o\cls" $src; if($LASTEXITCODE){exit 1}
& "$jbr\javac.exe" --release 11 -cp "$o\cls;$jar" -d "$o\test" (Get-ChildItem "$PSScriptRoot\test" -Recurse -Filter *.java | % FullName); if($LASTEXITCODE){exit 1}
& "$jbr\java.exe" -cp "$o\test;$o\cls;$jar" com.local.katana.SlashCheck; if($LASTEXITCODE){exit 1}
& "$bt\d8.bat" --lib $jar --output $o ((Get-ChildItem "$o\cls" -Recurse -Filter *.class).FullName); if($LASTEXITCODE){exit 1}
Push-Location $o; & "$jbr\..\..\jbr\bin\jar.exe" uf base.apk classes.dex 2>$null; Pop-Location
& "$bt\zipalign.exe" -f 4 "$o\base.apk" "$o\aligned.apk"
$ks="$PSScriptRoot\debug.keystore"; if(!(Test-Path $ks)){ & "$jbr\keytool.exe" -genkeypair -keystore $ks -storepass android -keypass android -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=katana" }
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --out "$PSScriptRoot\katana.apk" "$o\aligned.apk"; if($LASTEXITCODE){exit 1}
"built"
