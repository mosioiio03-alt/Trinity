# TRINITY 3030 Android test APK

This is the first installable Android build: a small, self-contained Java/Canvas raycaster with a retro first-person view, three demon waves, health, firing, and multitouch controls. It has no external libraries or proprietary data files.

**Important distinction:** this APK is a playable mobile prototype, but it does not embed the vendored Quake II SDL engine yet. The Quake II source in `engine/quake2/` is currently the separate desktop/Linux engine build. This native Android prototype makes a real APK deliverable available while the SDL/Quake II Android platform port is still future work.

## Controls

- Left thumb: move and strafe with the virtual stick.
- Drag on the right side: turn/look.
- Hold **FIRE**: repeat hitscan attacks.
- Three waves; defeat all demons to win.

## Build locally

Requires JDK 17 and Android SDK platform 35 / build-tools 35.0.0:

```sh
mkdir -p android/build/classes android/build/dex
javac -encoding UTF-8 -source 8 -target 8 \
  -classpath "$ANDROID_HOME/platforms/android-35/android.jar" \
  -d android/build/classes \
  android/app/src/main/java/com/trinity3030/mobile/*.java
"$ANDROID_HOME/build-tools/35.0.0/d8" \
  --lib "$ANDROID_HOME/platforms/android-35/android.jar" --min-api 23 \
  --output android/build/dex $(find android/build/classes -name '*.class')
"$ANDROID_HOME/build-tools/35.0.0/aapt" package -f \
  -M android/app/src/main/AndroidManifest.xml \
  -I "$ANDROID_HOME/platforms/android-35/android.jar" \
  -F android/build/unsigned.apk
(cd android/build/dex && "$ANDROID_HOME/build-tools/35.0.0/aapt" add ../unsigned.apk classes.dex)
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -f 4 \
  android/build/unsigned.apk android/build/aligned.apk
keytool -genkeypair -noprompt -keystore android/build/debug.keystore \
  -storepass android -keypass android -alias androiddebugkey \
  -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -keysize 2048 -validity 10000
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign \
  --ks android/build/debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out android/build/TRINITY3030-debug.apk android/build/aligned.apk
```

GitHub Actions runs the same build and uploads `TRINITY3030-debug.apk` as the artifact `trinity-3030-android-apk`. The APK is debug-signed for testing/sideloading, not a Play Store release.
