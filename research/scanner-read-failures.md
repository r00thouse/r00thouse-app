# Scanner read failures on the `tablet` build

Status: fixed in `846220e`. The fix is a binarizer we control. The detailed
mechanism behind the failures is still partly unexplained — see
[Open questions](#open-questions).

## Environment

| Item | Value |
| --- | --- |
| Device | Quipus `TA71CA5` (`TA71CA5_1`), Intel Clover Trail x86, PowerVR SGX544 |
| Android | 4.4.2, API 19, Dalvik (no ART), 1024x600, density 160 |
| Camera used | front, `camera 1`: preview `640x480`, `focus-mode=fixed`, 13 fps |
| App | `bo.org.hacklab.r00thouse`, AGP 9.5.3, `minSdk 19`, ZXing core 3.5.3 |
| Build under test | `tablet`: `initWith(release)` (R8 on), debug signing, `isDebuggable = false` |
| Reference build | `debug`: no R8 |

The `tablet` build type exists because the platform shows the "Detected
problems with app native libraries" dialog for debuggable apps, and the tablet's
vendor blobs (PowerVR, Clover Trail) are full of text relocations we cannot
rebuild.

## Symptom

Debug build read the sticker in about a second. `tablet` build never read it,
while the preview looked fine and the frames were not black:

```
frame 640x480 min 8 max 255 mean 72 fills 12
```

Frame dumps of the failing runs contained a perfectly legible QR
(`/tmp/opencode/h3.png` from `/tmp/opencode/diag7/diag/frame0-640x480.y`).

## What the probes showed

Instrumentation at the time (since removed): `dumpFrame()` wrote Y planes to
`getExternalFilesDir(null)/diag/`, and a device-side probe ran candidate
binarizers on the same frame in the same process.

| Probe (same 640x480 real frame) | JVM / debug | `tablet` (non-debuggable) |
| --- | --- | --- |
| `HybridBinarizer`, full frame | decoded | `NotFoundException`, matrix uniform |
| `HybridBinarizer`, cropped ROI | decoded | `black=118336/118336` on one run |
| own Otsu, cropped + equalised | decoded | decoded |

JVM replay of 40 dumped frames: `frames with any hit: 14 / 40` on the desktop.
The installed `tablet` build logged `probe all variants: [false, false, false,
false]` for frames that decoded on the JVM, and the exception arrived as
`decode error: rt: null` (obfuscated class name) versus
`com.google.zxing.NotFoundException: null` in the debug build.

## Hypotheses, with verdicts

**R8 obfuscation broke ZXing.** Plausible on the evidence (`rt: null`), and the
production build genuinely had no keep rules applied: `proguardFiles` was never
declared and `app/src/main/keepRules/rules.keep` was not a path AGP reads.
Verdict: real defect, fixed by wiring `proguardFiles(...)` and adding
`-keep class com.google.zxing.** { *; }` — but *not* the root cause. The build
still failed with minification off.

**Minification (`isMinifyEnabled`) broke it.** Ruled out: an unminified
non-debuggable `tablet` APK failed too, with readable exception names.

**Dalvik JIT / dex optimisation differences.** Non-debuggable and debuggable
builds differ in dexopt/JIT behaviour, and the device is old Dalvik on x86.
A build with `-dontoptimize` added to the keep file still reproduced the
uniform matrix, so R8 optimisation alone is not the explanation either.

**Image quality, not build type.** The strongest signal in hindsight. Re-running
the binarizer probe today on `frame11-640x480.y` gives identical numbers in the
**debug** build and the `tablet` build:

```
hybrid  black=0/307200
global  black=193140/307200
otsu    black=175648/307200
```

and *no* variant decodes that particular frame in either build. On a clean
synthetic frame (`/tmp/opencode/synth-640x480.y`, 640x480, QR at 8 px/module)
all three binarizers decode in both builds. So that stored frame is a bad
fixture: washed out, motion-blurred, QR small — the front camera at 0.3 m
produces plenty of those.

That reframes the live A/B: "debug reads, tablet does not" was observed with a
human holding a sticker, not with the same input bytes, and the dump-based
comparison mixed frames. The only reproducible difference we ever captured was
"uniform matrix on some frames", which the debug build can also produce.

## What shipped (`846220e`)

1. `app/src/main/java/bo/org/hacklab/r00thouse/ui/QrDecodePipeline.kt`
   - `QrDecodeVariant(crop, equalize, smooth, otsu = false)`
   - eight variants cycled per frame: four pixel treatments (full / cropped
     ROI / cropped+equalised+smoothed / full+equalised+smoothed) × two
     binarizers (ZXing `HybridBinarizer`, own global `OtsuBinarizer`)
   - `OtsuBinarizer` is a plain `Binarizer`: one threshold from the
     between-class-variance search, `pixel < threshold` set black
   - `equalize()` is contrast-limited adaptive histogram equalisation, 8x8
     tiles, clip factor 3, bilinear LUT interpolation
   - `smooth()` is a separable 3x3 box blur; a 3x3 unsharp mask was tried and
     dropped (decoded 3/108 synthetic frames — it amplifies sensor noise)
2. `app/src/main/keepRules/rules.keep` — ZXing keeps; `app/build.gradle.kts`
   now passes that file to `proguardFiles`.
3. Screen brightness pinned to 1.0 while the scanner is visible
   (`window.attributes.screenBrightness`), restored in `onPause()`. The sticker
   is lit by the panel; with auto brightness the front camera saw
   `min 0 max 0 mean 0` frames once the panel dimmed.

## Synthetic benchmark

`app/src/test/java/bo/org/hacklab/r00thouse/ui/QrDecodePipelineTest.kt` renders
the 16-character payload `HL-1234567890AB` over 3–10 px/module, gaussian blur
σ 0.6/1.0/1.5, contrast 1.0/0.45/0.25, two noise seeds, illumination gradient
25%, noise ±6 — 108 frames — and runs every candidate.

| Variant | Frames decoded |
| --- | --- |
| plain, full | 42 |
| plain, crop | 41 |
| crop + blur | 37 |
| crop + CLAHE 3 + blur, Hybrid | 67 |
| full + CLAHE 3 + blur, Hybrid | 67 |
| crop + CLAHE 1.5 + blur (Hybrid) | 73 |
| crop + CLAHE 6 + blur | 36 |
| shipped variant union (8 variants) | 77–78 / 108, and 40/40 of the "readable" subset |

Cost on the tablet at 640x480: plain 30–42 ms, crop 18–27 ms, equalising
99–112 ms (269–306 ms on the first frames after launch, JIT warming). Preview
stays at 13 fps and the app uses about 11% CPU, so the eight-variant cycle
costs well under a second to come round.

## Online search

No report of this exact behaviour (same frame decodes in one build type and not
another) was found. Searches run: `HybridBinarizer` + release/debug/R8,
`zxing release build NotFoundException`, `zxing minifyEnabled`, GitHub issue
search on `zxing/zxing` for "black matrix". Adjacent material, all different
problems:

- R8/ProGuard stripping ZXing — the usual "release build only" ZXing failure;
  fix is `-keep class com.google.zxing.** { *; }`, which this project needed
  anyway (Xamarin write-up, `scan_snap` package docs).
- All-black `BitMatrix` caused by transparent backgrounds in generated QR
  images (jb51.net article) — generation side, not scanning.
- Inverted (white-on-black) codes yielding a uniform matrix with
  `HybridBinarizer` — polarity, solved with `LuminanceSource.invert()`.
- The ZXing javadoc itself warns `HybridBinarizer` "tends to produce artifacts
  on lower frequency images", which is the closest documented statement to what
  we saw.

## Reproduce

```bash
./gradlew :app:testDebugUnitTest --tests '*QrDecodePipelineTest*'
```

The device-side experiments are gone from the tree by design (they dumped
frames and logged). To redo one: write the Y plane to
`/sdcard/Android/data/bo.org.hacklab.r00thouse/files/probe-640x480.y`, build a
`BinaryBitmap` over `PlanarYUVLuminanceSource(bytes, 640, 480, 0, 0, 640, 480,
false)`, log `blackMatrix` set-bit counts for each binarizer, and read
`logcat -s Probe`.

## Open questions

- Why did identical stored frames give a uniform `HybridBinarizer` matrix in one
  build and a usable one in the other, when today both builds agree? The A/B was
  done live, not on shared bytes; nothing in the recorded evidence rules out
  "different frames".
- Is `HybridBinarizer`'s local threshold path genuinely broken under Dalvik on
  this CPU, or was every uniform matrix just a low-contrast frame? A probe that
  runs both builds over the *same* dumped frame set, with `mean`/`min`/`max`
  logged per frame, would settle it. That data was never collected cleanly.
- The eight-variant cycle decodes in under a second on a good frame, but nobody
  has measured how long a *failed* cycle takes on a washed-out frame, i.e. the
  worst-case time to give up.
- CLAHE clip factor 3 is a compromise; the synthetic table suggests 1.5 for the
  cropped variant (73 vs 67 frames). Worth re-running the benchmark with the
  per-variant clip factor before tuning further.
