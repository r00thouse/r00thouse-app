# Tablet device notes

Quipus `TA71CA5` running Android 4.4.2 (API 19). These are the things that cost
time during a test session.

## adb

- Serial is `EN452404538` (Intel `8087:0a16`), USB link flaps: the device can
  vanish mid-command and come back with the same serial after a second.
  `adb wait-for-device` before a command that matters.
- `adb kill-server; adb start-server` clears most stuck states.
- `adb uninstall` wipes `SharedPreferences`, which resets the scanner's camera
  preference to *rear*. A whole test session was wasted scanning with the back
  camera. Install over the top (`install -r`) instead.

## Screen

- `dumpsys power | grep mScreenOn` tells the truth; `input keyevent 224` wakes,
  `26` toggles power, `82` unlocks.
- `screencap` of a running app sometimes returns a 2,477-byte all-black PNG
  while the launcher screenshots fine. Pressing home first, capturing, then
  returning works.
- `screencap -p /sdcard/x.png` + `adb pull` is reliable;
  `adb exec-out screencap -p` produced corrupt PNGs here.
- Screen coordinates: home "Prestar algo" card ≈ (511, 400) at 1024x600; the
  scanner camera button ≈ (148, 394) and toggles CÁMARA: TRASERA/FRONTAL.

## Camera

- Front (`camera 1`): preview `640x480`, fixed focus, 13 fps, no contrast,
  sharpness or exposure-compensation controls at all
  (`min-exposure-compensation=0`, `effect-values=none`).
- Back (`camera 0`): `1280x720` preview at 19 fps, but decoding a full frame
  there takes ~420 ms, and the labels are held in front of the screen anyway.
- The panel dimming under auto brightness starves the front camera: with the
  label close it delivered `min 0 max 0 mean 0` frames. The app pins screen
  brightness to 1.0 while scanning.

## Builds

- `./gradlew :app:assembleTablet` → `app/build/outputs/apk/tablet/app-tablet.apk`.
- Non-debuggable matters: the "Detected problems with app native libraries"
  dialog is only shown for debuggable apps (`Activity.performStart()`), and the
  tablet's vendor blobs (PowerVR SGX544, Clover Trail gralloc) are full of text
  relocations that cannot be rebuilt from source.
- Log tag for the scanner is `Scanner`; `adb logcat -s Scanner` shows camera
  capabilities, fps every 10 s, and decodes slower than 250 ms.
