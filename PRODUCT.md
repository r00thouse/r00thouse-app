# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

- **Lab members** — people in the hacklab who borrow gear ("I want to take this soldering station home for the afternoon") and bring it back ("I brought the oscilloscope back"). They are untrained walk-up users, often standing at a public tablet.
- **Lab volunteers / staff** — set up the tablet, keep it running, and get out of kiosk mode when needed. They know the hacklab, not Android admin.
- **Admin (outside this app)** — creates the kiosk token, marks items lendable, and sees who has what in the `cosas` web app.

The tablet is public: member names appear only in the picker and open-loan list; tokens, emails, OIDC subjects and loan history never appear.

## Product Purpose

A native Android kiosk app for a tablet fixed in the hacklab. V1 has exactly one member-facing function, **Préstate Cosas** — lend an item or take it back by scanning the item's QR sticker, using a `kiosk`-scoped API token against the `hacklab-cosas` API. Success means a member can borrow in under ~20 seconds (scan, pick name, pick duration, confirm), staff can return anything lent from the tablet or elsewhere, and the station survives a shift unattended without duplicate writes or member-facing technical errors.

## Positioning

The tablet is a shared, honour-system lending station, not a personal account: no login, no member verification on the device, only a least-privilege kiosk token. The loan book is the record. A neighbouring app could not truthfully copy the model without the backend's kiosk-readable open loans, member directory and `member_id`-carrying leases.

## Operating Context

- Tablet fixed in the hacklab, often unattended; optional soft-kiosk mode, off by default, enabled in PIN-protected settings.
- Target hardware: Intel Atom "Cloverview" x86 tablets, likely 1 GB RAM, low-end cameras, Android 4.4 (API 19). Sideloaded APK; no Play Store, no Google account, no GMS.
- Network expected, not guaranteed. Online-only: reads may be retried, writes are guarded and reconciled, never blindly retried. No offline queue.
- Deployment per tablet: install, scan setup QR (or enter URL + token), set PIN, optionally enable kiosk, optionally set the app as the Home app, test one lend and one return.
- The same APK runs on phones; every screen must work in phone portrait and tablet landscape. No separate phone experience in v1.

## Capabilities and Constraints

Recorded from `SPEC.md` (status: draft for review, dated 2026-11-30) and `AGENTS.md`; the brief was treated as the product record because no human was available in this session. Treat the spec, not this summary, as authoritative for flows and contracts.

V1 scope: first-run setup wizard plus provisioning QR; lend (member picker, duration presets 1 h / 4 h / 24 h / 1 week default 24 h, quantity stepper only when `qty > 1`); return of any open loan of the item, full quantity only; scanner (Camera1 + ZXing core, front camera default, torch when available, manual 16-character Crockford keypad); result screen with 5 s auto-return; PIN-gated settings (connection test, kiosk toggle, camera, language, change PIN, re-provision, Home-app instructions, about, in-memory diagnostics); bilingual es/en with system-locale default; soft kiosk (immersive sticky, keep-awake, Back suppression, optional launcher alias).

Hard constraints:
- `minSdk` **19**, `targetSdk` 37, `compileSdk` 37, Java 11 source compatibility, single `:app` module, package `bo.org.hacklab.r00thouse`. Never raise `minSdk`.
- Forbidden: Compose, CameraX, ML Kit, Play Services, WorkManager, Room, Navigation, Hilt/Dagger, Firebase, any dependency with native `.so` files or minSdk > 19. OkHttp 3.12.x maximum (3.13+ needs API 21) or `HttpsURLConnection`; Android `org.json`.
- TLS 1.2 explicitly enabled with normal certificate and hostname validation; never an "accept all" trust manager. Cleartext rejected in release.
- Security: `allowBackup=false`; token app-private, masked after setup, never logged; `FLAG_SECURE` on setup and settings; PBKDF2-HMAC-SHA1 PIN with per-device salt, constant-time compare, persisted 5-attempt/30 s cooldown.
- Member inactivity rule: 30 rolling days (720 h) since last `cosas` login, enforced server-side and shown disabled in the app.
- Non-goals for v1: inventory browsing/search/editing, admin loan book, OIDC login on the tablet, offline mode, phone-specific personal experience, payments/reservations/notifications, NFC/Bluetooth scanners, DPC provisioning, Play distribution, guest lending, staff override of inactivity.

Open decisions (from the spec's §18): sideload-only distribution; "1 month" = 30 rolling days on the server clock; one-time setup QR in the `cosas` admin; no guest lending and no inactivity override; members must have logged in once to appear; the deployment allows setting r00thouse as the Home app; a front camera exists on every target; RSA certificate chain trusted by the tablets; admin members page read-only in v1.

## Brand Commitments

- App label `r00thouse`; home title **"Préstate Cosas"** (es) / **"Lend Things"** (en) with the lead "Presta o devuelve material del hacklab." / "Lend or return hacklab gear."
- Voice: plain, direct, localised member-facing copy from the spec's copy deck; never show technical codes or raw server messages to members.
- The visual system is **El Aguayo — el colectivo tejido**, imported from `hacklab-membresias`: hilo/negro/verde, JetBrains Mono + Archivo, square geometry, stitched rules, selvedge and hexagon cells. The app uses the Hacklab wordmark/hexagon (`landing-logo-2022.svg`) and a dark counterpart, “Aguayo nocturno”, because the app must support both modes. See `DESIGN.md`.
- Bilingual Spanish/English is a product commitment, not an enhancement. Spanish is the primary member language.

## Evidence on Hand

- `SPEC.md` — full behavioural spec, locked decisions, API contract, error matrix, copy deck, test plan.
- `docs/cosas-api-changes.md` — backend changes the app depends on.
- `AGENTS.md` — build command and the `minSdk 19` rule.
- Codebase is the Android Studio template: manifest without activities, one `app_name` string, default purple/teal Material theme. No screens, no real assets, no member data, no testimonials, no photography. Do not fabricate any.

## Product Principles

1. **The next person always gets a clean screen.** Reset on idle, success countdowns, no half-filled forms after process death.
2. **One action, no ceremony.** Action-first flow; the confirmation screen is the confirmation; never a second dialog on a happy path.
3. **Never write twice.** A lost response is reconciled against open loans, not retried blindly; a return is idempotent.
4. **Explain, don't expose.** Members see localised human messages; tokens, codes and diagnostics stay behind the PIN.
5. **Work on the worst device.** 1 GB RAM, API 19, x86, 2013 camera: every choice must survive it or be guarded.

## Accessibility & Inclusion

WCAG AA contrast for text and controls; primary targets ≥ 56 dp high (48 dp minimum touch target); body ≥ 16 sp, titles 24–32 sp; icons carry content descriptions; status never conveyed by colour alone ("Vencido" as text); TalkBack order follows visual order; text scales with system font size without clipping; animations ≤ 200 ms and respectful of "remove animations"; no sound on Home.
