# r00thouse

Kiosk app for the hacklab lending station. A member scans an item's QR sticker, picks their name and a loan period, and walks out with the gear. Staff scan the same sticker to take it back. The tablet runs unattended on Android 4.4 hardware and talks to the `hacklab-cosas` API with a kiosk-scoped token.

The app is bilingual Spanish and English, with Spanish as the primary member language. The visual system is El Aguayo, shared with `hacklab-membresias`.

## What it does

- **Lend**: scan a sticker, pick a member from the `cosas` directory, pick 1 h, 4 h, 24 h or 1 week (24 h default), confirm. If the item has `qty > 1`, a stepper sets how many units leave.
- **Return**: scan a sticker, choose from every open loan of that item, confirm. Returning closes the whole loan, wherever it was started.
- **Manual entry**: a 16-character Crockford keypad for damaged or unreadable stickers.
- **Setup**: first-run wizard or a `cosas://setup` provisioning QR carrying the API base and token. Setup validates the token scope and backend support before it saves anything.
- **Settings** (staff PIN): connection test, kiosk toggle, camera and torch preference, language, change PIN, re-provision, Home-app instructions, diagnostics.
- **Soft kiosk**, off by default: immersive sticky mode, keep-awake, Back suppression, optional Home-app alias. API 19 limits how far this can go; the app is not a device owner.

Every screen works in phone portrait and tablet landscape. Success returns Home after 5 seconds, idle screens reset after 90 seconds, and the next person always gets a clean screen.

## Requirements

- Android 4.4 KitKat (API 19) or newer, x86 or ARM. The reference device is a Quipus `TA71CA5` Cloverview tablet with 1 GB RAM.
- A `hacklab-cosas` server that supports kiosk clients: kiosk-readable open loans, a member directory, `member_id` on leases, and provisioning QRs. The app refuses a server without this support instead of guessing.
- A `kiosk`-scoped API token created in `cosas`, delivered as a setup QR or entered by hand.
- An HTTPS API base with a TLS 1.2 certificate the tablet trusts. The app pins nothing and installs no trust-all manager.
- Internet access on the tablet. Lending and returning are online-only.

## Build

Set up the Android SDK with platform 37 and a JDK 17. Then:

```sh
./gradlew :app:assembleDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.

For the hacklab tablets, build the `tablet` variant:

```sh
./gradlew :app:assembleTablet
```

That produces `app/build/outputs/apk/tablet/app-tablet.apk`. It uses the release config (R8 minified, shrunk resources) signed with the debug key, and it is deliberately not debuggable. The platform only shows the "Detected problems with app native libraries" dialog for debuggable apps, and the warnings on these tablets come from vendor blobs, not from this APK, which ships no native libraries.

Install over an existing copy so preferences survive:

```sh
adb install -r app/build/outputs/apk/tablet/app-tablet.apk
```

Version code and name live in `app/build.gradle.kts`; dependencies live in `gradle/libs.versions.toml`.

## Deploy a tablet

1. Install the APK.
2. Scan the setup QR from `cosas`, or enter the API base and token.
3. Set the staff PIN.
4. Enable kiosk mode if the tablet stays in the lab.
5. Optionally set r00thouse as the Home app from Settings.
6. Test one lend and one return.

A setup QR contains a secret and is shown once. Tokens stay app-private, are masked after setup, and are never logged. To rotate a token, create a new one in `cosas`, re-provision each tablet, then revoke the old token. A revoked token shows "Token no válido" and cannot write.

## How it works

The app is a single `:app` module, one `MainActivity`, and fragments for Home, Scanner, Lend, Return, Result, Setup and Settings. `MainActivity` owns navigation, the idle timer, the kiosk behaviour and PIN dialogs.

- **Network**: OkHttp 3.12 with a TLS 1.2 socket factory for API 19. Reads are retried once on transport errors, `429` and `5xx`. Writes are never retried automatically. An ambiguous lend is reconciled against open loans; a return is idempotent.
- **Scanning**: Camera1 plus ZXing core, with a software preview path and local contrast preprocessing for the fixed-focus front camera. Torch is used when the device exposes it.
- **API**: `GET /me`, `GET /items/:code`, `GET /items/:code/leases`, `GET /members`, `POST /items/:code/leases`, `POST /leases/:id/return`, plus item photos when present. Requests use `Authorization: Bearer`, `Accept: application/json` and a `r00thouse/<version>` user agent.
- **Storage**: `SharedPreferences` only. No database, no background work, no offline queue.
- **Security**: `allowBackup=false`, `FLAG_SECURE` on setup and settings, PBKDF2-HMAC-SHA1 PIN with a per-device salt, constant-time compare, and a persisted 5-attempt/30-second cooldown.

## Tests

JVM unit tests cover code parsing, URL rules, setup URIs, PIN rules, time formatting, loan presets, member filtering, API errors and the QR decode pipeline:

```sh
./gradlew :app:testDebugUnitTest
```

Instrumentation tests run on an API 19 x86 emulator or a real tablet:

```sh
./gradlew :app:connectedDebugAndroidTest
```

## Docs

- `SPEC.md`: behaviour spec, API contract, error matrix, copy deck, acceptance criteria.
- `DESIGN.md`: El Aguayo tokens, typography and components.
- `PRODUCT.md`: product brief, users, scope and principles.
- `research/`: measurements from the tablet hardware, including scanner read failures and device quirks.
- `AGENTS.md`: build commands and repository rules for agents.

`SPEC.md` is the authority for flows and contracts. Where a doc and the code disagree, treat the spec as intent and the code as current behaviour, and fix whichever is wrong.

## Constraints

The project targets API 19 and that will not change. Do not add Compose, CameraX, ML Kit, Play Services, WorkManager, Room, Navigation, Hilt/Dagger or Firebase. Dependencies must support API 19 and must not ship native `.so` files. OkHttp stays on 3.12.x; 3.13 and later need API 21. Platform APIs newer than 19 need a `Build.VERSION.SDK_INT` guard and a fallback.

## License

LGPL 2.1. See `LICENSE`.
