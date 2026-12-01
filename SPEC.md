# r00thouse — Kiosk “Préstate Cosas” — SPEC

Status: draft for review. Date: 2026-11-30.
Companion document: [`docs/cosas-api-changes.md`](docs/cosas-api-changes.md) — the
backend changes this app depends on.

“Specs, no code” — this document describes behaviour, contracts, constraints and
acceptance criteria. It does not contain implementation code.

---

## 1. Purpose

A native Android app for a tablet fixed in the hacklab, with an optional soft-kiosk
mode. V1 has exactly one member-facing function:

**Préstate Cosas** — lend an item to a hacklab member, or take it back, by scanning
the item’s QR sticker. The tablet talks to the `hacklab-cosas` API using a
**kiosk-scoped API token**.

Application ID: `bo.org.hacklab.r00thouse`; single `:app` Gradle module.

The same APK runs on phones, and every screen must work in phone portrait and
tablet landscape. V1 does not ship a separate phone experience.

Future “smart hacklab” functions are explicitly out of scope, but the home screen
and navigation are designed so that they can be added later.

---

## 2. Goals and non-goals

### 2.1 Goals

1. A member can borrow an item from the tablet in under ~20 seconds: scan, pick
   their name, pick a duration, confirm.
2. Staff can return an item that was lent from the tablet, the web app, or another
   phone: scan, see the open loan(s), confirm.
3. The tablet survives a shift: network errors are explained, writes are not
   silently duplicated, and the next person always gets a clean screen.
4. The app is usable by anyone without training, on a 2013-era x86 tablet, at
   Android 4.4 (API 19).
5. The token is least-privilege (`kiosk` scope), never visible after setup, and
   the tablet can be left unattended.

### 2.2 Non-goals (v1)

- Browsing, searching or registering the inventory.
- Editing items, photos, statuses, quantities or tokens.
- The admin loan book (`GET /leases`).
- Login with an OIDC account; no user session on the tablet.
- Offline lending/returning, an offline queue, or background sync.
- A phone-specific personal experience (future).
- Payments, reservations, waitlists, notifications, overdue reminders.
- Bluetooth/NFC scanners, hardware keyboards, DPC/device-owner provisioning.
- Play Store distribution, auto-update, fleet management.
- Visitors who are not members, and any bypass of the member inactivity rule.

---

## 3. Locked decisions

| # | Decision |
|---|---|
| D1 | V1 = setup + “Préstate Cosas” (lend/return). Responsive; no tablet-only layout. |
| D2 | Kiosk mode is an option, **off by default**, enabled in PIN-protected settings. It is a *soft* kiosk. |
| D3 | The `cosas` backend is extended: kiosk-readable open loans, member directory, `member_id` on leases, provisioning QR. See the companion doc. |
| D4 | `minSdk` stays **19**. Target devices are x86 Cloverview tablets. No CameraX, Compose, ML Kit or Play Services. Camera1 + ZXing core. |
| D5 | Configuration is a first-run wizard plus a provisioning QR. The QR may pre-select kiosk mode. |
| D6 | Borrowers are chosen from the backend member directory, populated automatically on successful OIDC login to the `cosas` web app. |
| D7 | A member who has not logged in to `cosas` for **30 rolling days** (720 h) cannot borrow. Enforced by the server; shown disabled in the app. |
| D8 | Loan terms: presets 1 h / 4 h / 24 h / 1 week, default 24 h; quantity stepper only when shelf `qty > 1`, default 1. Return closes the whole loan quantity. |
| D9 | Flow is action-first: “Prestar algo” / “Devolver algo” → scan → confirm. |
| D10 | Return lists **all** open loans of the item and requires selecting one; no partial-unit returns. |
| D11 | Scanner accepts the full `/r/<code>` URL from any host, raw and pretty codes; QR only; manual Crockford keypad always available. |
| D12 | Success auto-returns home after 5 s; idle (non-home) resets after 90 s; screen kept awake in kiosk; success/error tones + vibration. |
| D13 | Language follows the system locale (`es` or `en`) with a settings override. Local time, 24 h, `dd/MM HH:mm`. |
| D14 | App label `r00thouse`; home title “Préstate Cosas” / “Lend Things”; visual system **El Aguayo** imported from `hacklab-membresias` (logo, bundled JetBrains Mono + Archivo, hilo/ink/green, square geometry) with a dark counterpart, per `DESIGN.md`. |
| D15 | One staff PIN (4–6 digits, PBKDF2, no default) gates settings, kiosk exit and re-provisioning. 5 wrong attempts → 30 s cooldown. Re-provisioning resets the PIN. |
| D16 | Online-only. Reads may be retried; writes are guarded and reconciled, never blindly retried. |
| D17 | No member identity verification on the tablet (honour system); the loan book is the record. |

---

## 4. Personas and jobs

| Persona | Job |
|---|---|
| Lab member | “I want to take this soldering station home for the afternoon.” |
| Lab member | “I brought the oscilloscope back.” |
| Lab volunteer / staff | “Set up this tablet, keep it running, and get out of kiosk mode when needed.” |
| Admin (outside this app) | “Create the kiosk token, mark items as lendable, see who has what.” |

The tablet is public. It shows member names only in the member picker and open-loan
list, and never shows tokens, emails, OIDC subjects or the loan history.

---

## 5. Environment and hard constraints

- `minSdk 19` (Android 4.4.2+), `targetSdk 37`, `compileSdk 37`, Java 11 source
  compatibility. Do not raise `minSdk`.
- Target hardware: Intel Atom “Cloverview” tablets, x86, likely 1 GB RAM, low-end
  cameras. The APK must run on x86 and must not depend on native libraries.
- Camera stack: Camera1 (`android.hardware.Camera`) + ZXing core (pure Java).
  `CameraX` (API 21+), Compose (21+), ML Kit (21+) and Play Services are forbidden.
- Android 4.4 TLS: the deployment is HTTPS with TLS 1.2 and a certificate the
  tablets trust (tested by the operator). The app must explicitly enable TLS 1.2,
  must keep normal certificate/hostname validation, and must never install an
  “accept all” trust manager.
- No Google account, no Play Store, no GMS assumption.
- Network is expected, not guaranteed. V1 does not queue writes offline.
- Kiosk lockdown is limited by API 19: immersive mode + keep-awake + back
  suppression. HOME can only be intercepted if the app is set as the device’s
  launcher; that is a documented deployment step, not code that requires root.

---

## 6. Information architecture

```
Launch
 ├─ no configuration ─────────────► Setup wizard
 ├─ configuration + PIN set ──────► Home
 └─ configuration but no PIN ─────► Setup wizard (PIN step)

Home
 ├─ Prestar algo ─► Scanner ─► Lend screen ─► Result ─► Home
 ├─ Devolver algo ─► Scanner ─► Return screen ─► Result ─► Home
 ├─ long-press title 3 s ─► PIN ─► Settings
 └─ manual code ─► Lend/Return screen (same as after scan)

Settings (PIN)
 ├─ connection (read-only + test)
 ├─ kiosk mode on/off
 ├─ camera (front/back, torch preference)
 ├─ language (system / es / en)
 ├─ change PIN
 ├─ re-provision (wizard; resets config and PIN)
 ├─ “use as home screen” instructions
 └─ about / diagnostics
```

Screen names used below are conceptual; they do not prescribe Activities or
Fragments.

---

## 7. Screens and flows

### 7.1 Setup wizard

Purpose: turn a blank tablet into a working station.

1. **Welcome.** One sentence, language follows the system, “Empezar”.
2. **Connect.**
   - Primary: “Escanear QR de configuración” opens the camera and scans a
     `cosas://setup` QR (see §9.2).
   - Secondary: manual entry of the API base URL and token (paste allowed).
   - Accepted base URLs: `https://host`, `https://host/`, `https://host/api/v1`.
     Normalise to `https://host/api/v1`; reject any other path, query or
     fragment. In release builds `http://` is rejected; debug builds may allow
     cleartext for a local test server.
3. **Validate.** Call `GET /me` with the token.
   - Require `scope == "kiosk"`. A `read` or `write` token is rejected with a
     clear message (“Este token no es de tipo Tablet”).
   - Show the token’s `name` and the server host.
   - If the server lacks the member directory, reject with “Actualiza Cosas en
     el servidor” (see §10.4).
4. **PIN.** Staff enters a 4–6 digit PIN twice. No default, no skip.
5. **Kiosk.** Toggle “Modo kiosco”, default **off**; a provisioning QR with
   `kiosk=1` pre-selects **on**, staff can still turn it off.
6. **Done.** Save config, PIN hash and settings atomically, then Home.

Failure rules: nothing is persisted until step 6. Back/cancel returns to the
previous step; leaving the wizard discards the scanned token from memory.

### 7.2 Home

- App name small; title **“Préstate Cosas”** (es) / **“Lend Things”** (en).
- Two very large buttons, stacked on phones and side by side when there is room:
  - **Prestar algo**
  - **Devolver algo**
- Footer: connection indicator and app version. The indicator is informational;
  it never blocks the buttons.
- Hidden staff entry: long-press the title for 3 s → PIN → Settings. There is no
  visible gear in kiosk mode; outside kiosk a small overflow icon may expose the
  same PIN prompt.
- On resume and every 60 s, a lightweight `GET /me` checks the token and updates
  the indicator. A revoked token shows “Token no válido” but still allows the PIN
  path to Settings.
- Home has no idle reset; the station stays here.

### 7.3 Scanner

- Full-bleed camera preview, large instruction “Apunta al QR de la etiqueta”,
  and a visible “Cancelar”.
- Continuous QR decoding; on a valid code: freeze preview, short beep + vibration,
  navigate to the lend or return screen.
- Controls: “Cambiar cámara” (if more than one), “Linterna” (only when the active
  camera reports a torch mode), “Introducir código”.
- Front camera is the default; the last successfully used camera is remembered
  per device. If the preferred camera is unavailable, fall back to any camera and
  say so.
- The same sticker scanned twice within 2 s is ignored (debounce), but scanning
  the same item again later is allowed.
- Invalid QR content: show “Ese QR no es una etiqueta de Cosas” and keep scanning
  (no network call).
- Denied camera permission: explain and offer Settings + manual code entry.
- Leaving the scanner cancels the action and returns to the previous screen.
- Analysis target is ~640×480; decoding is throttled to at most ~4 attempts/s on
  the Cloverview class. No frame is ever written to disk.

### 7.4 Manual code entry

- 16-character Crockford keypad: `0-9 A-Z` minus `I L O U`; no system keyboard
  required (a paste action is allowed).
- Display groups of 4; backspace and clear; max 16 characters.
- Accept a pasted full `/r/<code>` URL, raw code or pretty code, normalise it.
- “Continuar” is enabled only for a plausible code; network lookup follows.
- The same normalisation and validation as the camera path (§10.1).

### 7.5 Lend screen

Header: action “Prestar” and the scanned item.

**Item card** (loaded with `GET /items/:code`):
- First photo if `photo_count > 0` (async, cached in memory, icon fallback if the
  photo call fails or is forbidden), `name` (or “Artículo sin nombre”),
  `code_pretty`, `location` (or “—”), status label, shelf `qty`.
- If the item is not lendable, or `qty == 0`, or `status` is `broken`/`missing`:
  show a prominent banner and disable the final button. `status == in_use` is
  allowed when `qty > 0`.

**Member picker** (required):
- A search field (“Buscar persona”) and a horizontally scrollable list of recent
  members stored locally (max 12, most recent first).
- Results show `display_name`; show `@username` as a secondary line when it
  differs, to disambiguate.
- Members with `can_borrow == false` are shown only when searched, disabled, with
  “Sin acceso: debe iniciar sesión en Cosas”.
- The list is fetched from `GET /members` on screen open, cached in memory for
  5 min, and refreshed on demand. Local filtering is accent- and case-insensitive.
  If the directory is larger than the fetched page, typing searches server-side
  (debounced 300 ms).
- No result: “No aparece. Que inicie sesión una vez en Cosas.” No “visitante”
  option.
- Selecting a member collapses the picker into a selected chip with “Cambiar”.

**Terms:**
- Duration segmented control: 1 h / 4 h / 24 h / 1 week. Default 24 h.
- Quantity stepper 1..`item.qty`, shown only when `item.qty > 1`; default 1.
- “Prestar” button, disabled until a member is selected and the item is eligible.
  One tap; no extra confirmation dialog (the screen is the confirmation).
- The button is disabled immediately and shows progress until the answer.

**Success:** Result screen with “Prestado”, item name, member name, due time.
**Failure:** stay on the screen, show the mapped message, keep the member and
terms for a retry when it is safe (see §11).

### 7.6 Return screen

Header: action “Devolver” and the item.

**Item card** as above, but eligibility checks do not apply: returning is always
allowed while an open loan exists, including for `broken`/`missing`,
non-lendable or inactive-member items.

Load `GET /items/:code/leases` (kiosk view: open only).

- **Zero open loans:** “Este artículo no está prestado.” + “Volver al inicio”.
- **One or more:** list every open loan as a selectable row:
  borrower, quantity, “desde dd/MM HH:mm”, due time, and an “Vencido” badge when
  `overdue == true`.
- Selecting a row enables “Marcar como devuelto”, which opens a confirmation
  dialog naming the item and borrower.
- On confirm: `POST /leases/:id/return` with an empty body.
- A `409 already_returned` is treated as success (“Ya estaba devuelto”).
- Returning closes the lease’s full quantity. To return a second unit, scan again
  and pick the next loan.
- A deleted/retired item (410) or a server without the kiosk lease endpoint (403)
  shows an explanatory message and directs staff to an admin; the app cannot
  return it.

### 7.7 Result screen

- Big icon, one-word outcome (“Prestado” / “Devuelto”), the item name, the member
  name, and the due time for lends.
- “Hacer otra cosa” returns to Home immediately.
- Auto-return to Home after 5 s with a visible countdown.
- For a failed action, show the mapped error message, a “Reintentar” only when it
  is safe, and “Volver al inicio”. Technical codes are not shown to members.

### 7.8 Settings (PIN)

- Connection: server host, token name, scope (`kiosk`), “Probar conexión”
  (calls `GET /me`). Token value is never displayed again.
- Kiosk mode toggle (see §8).
- Camera: front/back preference; “Probar cámara”.
- Language: system / Español / English.
- Change PIN (old PIN → new PIN twice).
- Re-provision: starts the setup wizard; on completion replaces config and PIN,
  clears recent members and any in-memory caches.
- “Usar como pantalla de inicio”: explains and opens the system Home settings.
- About: app version, build, API base, server `GET /` version if available,
  device model/API level.
- Diagnostics: last 100 app events (no token, no member names); “Borrar registro”.

---

## 8. Kiosk mode (soft, API 19)

When enabled:

- Enter immersive sticky mode on every screen (status and navigation bars hidden;
  `SYSTEM_UI_FLAG_IMMERSIVE_STICKY`, available on API 19).
- Keep the screen awake while the app is in the foreground (`FLAG_KEEP_SCREEN_ON`).
- Back never leaves the app: it navigates within the flow, and is a no-op on Home.
- No visible settings entry; the long-press title + PIN path remains.
- The app never shows the token, the PIN or diagnostics on the main screen.
- The kiosk flag persists across restarts and process death.
- No orientation lock; every screen is responsive and survives rotation.

What API 19 cannot do, and the spec accepts:

- No Lock Task / screen pinning. Recent-apps and Home are OS-level. To keep users
  in the app, the tablet must be configured with r00thouse as the **default Home
  app**: the app declares a disabled `activity-alias` with `MAIN` + `HOME` +
  `DEFAULT`; staff enable it from Settings and confirm in the system chooser.
  With that, Home returns to this app. Without it, Home exits the app.
- No suppression of the notification shade, power menu or volume keys.

Exit: long-press the title 3 s → PIN → kiosk turns off and normal chrome returns.
Re-enable from Settings. If the PIN is lost, re-provision with the QR or clear app
data; both require physical access.

Auto-start: only as a consequence of being the Home app. No `BOOT_COMPLETED`
receiver.

---

## 9. Configuration, provisioning and QR formats

### 9.1 Stored configuration

| Key | Notes |
|---|---|
| API base | Always ends `/api/v1`; HTTPS in release |
| Token | `cosas_…`, private prefs, never logged, never backed up |
| Token name/scope | Display only; scope must be `kiosk` |
| PIN hash + salt + iterations | PBKDF2-HMAC-SHA1, constant-time compare |
| Kiosk enabled | Boolean, default false |
| Camera id + facing | Last successful camera |
| Language | system / es / en |
| Recent member ids + names | Max 12, for convenience only |
| Failed PIN attempts + lockout until | Persisted across restart |

`allowBackup` is **false**; the token must not leave the device through Android
backup or adb backup.

### 9.2 Provisioning QR (generated by `cosas`)

The `cosas` admin creates a `kiosk` token; the creation page renders a one-time QR
encoding a URI with these query parameters (percent-encoded):

```
cosas://setup?v=1&url=https%3A%2F%2Fcosas.example.org%2Fapi%2Fv1&token=cosas_…&kiosk=1
```

- `v` — payload version, currently `1`.
- `url` — full API base, including `/api/v1`.
- `token` — the one-time token value.
- `kiosk` — optional, `1` pre-selects kiosk mode; omitted/`0` leaves it off.

App rules: parse only this scheme/host/path; require `v=1`; validate the URL and
token as in §7.1; call `GET /me`; require `scope=kiosk`; then continue the wizard.
The QR is a credential: the setup screens set `FLAG_SECURE` (no screenshots), do
not log the payload, and drop it from memory after validation. The admin page warns
that the QR contains a secret and is shown once.

### 9.3 Sticker QR (generated by `cosas`)

The printed sticker encodes the full production URL, e.g.
`https://cosas.example.org/r/2h000000nf6h9ssf`. The app must **not** compare the
host or depend on a configured host: it accepts any URL whose path contains an
`/r/<code>` segment. It also accepts the raw and pretty code forms.

---

## 10. API usage

All calls: `Authorization: Bearer <token>`, `Accept: application/json`,
`User-Agent: r00thouse/<version> (Android <sdk>)`.
Base URL comes from configuration; paths below are relative.

### 10.1 Code normalisation

1. Trim.
2. If it parses as a URI with a path segment `r` followed by a segment, take the
   following segment (case-insensitive `r`).
3. Remove spaces and dashes.
4. Uppercase; validate `^[0-9A-HJKMNP-TV-Z]{16}$` (Crockford base32 without
   I, L, O, U).
5. Send the lowercase 16-character code in the URL path.

Invalid input never reaches the network; it shows the “not a Cosas sticker”
message.

### 10.2 Calls used by v1

| Purpose | Call | Notes |
|---|---|---|
| Validate token | `GET /me` | Expect `kind:"token"`, `scope:"kiosk"` |
| Detect server support | `GET /` | Optional `capabilities` array; also a `GET /members?per_page=1` probe if absent |
| Resolve sticker | `GET /items/:code` | 200 item, 404 unknown, 410 deleted/retired |
| Item photos | `GET /items/:code/photos` | Only if `photo_count > 0`; then GET the returned absolute `url` with the same auth |
| Member directory | `GET /members?q=&page=1&per_page=200` | Kiosk-readable; fields `id`, `display_name`, `username`, `can_borrow`, `last_login_at` |
| Open loans | `GET /items/:code/leases` | Kiosk response is `{open:[…]}` (no history) |
| Start loan | `POST /items/:code/leases` | `{member_id, hours, qty}` — no `borrower` from the tablet |
| Close loan | `POST /leases/:id/return` | Body `{}` |

Not called by the app: `GET /leases`, any write other than the two loan calls, any
token endpoint, `GET /export.csv`.

### 10.3 Exact write payloads

Start a loan:

```json
{"member_id": 42, "hours": 24, "qty": 1}
```

- `hours` is one of `1`, `4`, `24`, `168`.
- `qty` is the stepper value, `1..item.qty` as last seen; the server is
  authoritative and may answer `409 no_qty` if the shelf changed.

Close a loan:

```json
{}
```

### 10.4 Compatibility probe

Setup validates the server by calling `GET /me`, then `GET /members?per_page=1`.
If the members call answers `404`/`403` for a kiosk token, setup fails with
“Actualiza Cosas en el servidor”; the app never falls back to a write token or
to guessing. Setup cannot probe `GET /items/:code/leases` because it has no item
code yet; a server that lacks the kiosk loan read surfaces at runtime as a clear
“Actualiza Cosas en el servidor” error on the first return/lend reconciliation.

If `GET /` returns `capabilities`, the app may use it for a clearer message; it
must not require it.

### 10.5 Timeouts and retries

- Connect timeout 5 s; read timeout 10 s; write timeout 10 s.
- `GET` may be retried once on a transport error, `429` (respect `Retry-After`,
  capped at 10 s) or `5xx` with a short backoff.
- `POST` is never retried automatically. See §11.2.
- One action at a time: all action buttons are disabled while a write is in
  flight, and the scanner is paused.

---

## 11. Error handling and write safety

### 11.1 Error matrix

| Condition | Message (es) | Recovery |
|---|---|---|
| Invalid QR / code | “Ese QR no es una etiqueta de Cosas.” | Keep scanning / re-enter |
| `404 not_found` | “Código desconocido. ¿Es una etiqueta de Cosas?” | Rescan |
| `410 gone` | “Este artículo fue eliminado o la etiqueta fue retirada.” | Ask an admin |
| `401 unauthorized` | “Token no válido o revocado.” | PIN → Settings |
| `403 forbidden` | “Este token no puede hacer esta operación.” | PIN → Settings |
| `409 not_leaseable` | “Este artículo no se puede prestar.” | Back |
| `409 no_qty` | “No quedan unidades en la estantería.” | Refresh item, back |
| `409 already_returned` | Treat as success: “Ya estaba devuelto.” | Home |
| `409 member_inactive` | “Sin acceso: debe iniciar sesión en Cosas.” | Clear member, choose another |
| `422 validation` | “Datos no válidos.” | Back / retry after fixing |
| `429 rate_limited` | “Demasiadas peticiones. Espera un momento.” | Retry after `Retry-After` |
| `5xx` | “Cosas no está disponible.” | Retry |
| Transport/timeout | “Sin conexión con Cosas.” | Retry; reconcile writes |

Unknown fields in a JSON error are ignored. The `error.message` from the server is
logged but not shown verbatim; the app uses its own localised copy.

### 11.2 Lend: ambiguous failure reconciliation

A lend may succeed on the server while the response is lost. The app must not
create a second loan by retrying blindly.

1. Before `POST`, fetch `GET /items/:code/leases` and remember the set of open
   lease ids (this also verifies that the kiosk loan read exists).
2. If the POST ends in a transport error, timeout or `5xx`:
   - fetch `GET /items/:code/leases` again;
   - look for a new open lease with the same `member_id`, `code` and `qty` that
     was not in the remembered set;
   - if exactly one matches, treat the lend as successful and show it;
   - if none matches, show “No se pudo confirmar” with a safe “Reintentar”;
   - if several match, show “Revisa los préstamos abiertos” and do not retry.
3. `409`/`422` responses are definitive; never retry them unchanged.
4. A successful POST clears the remembered set.

### 11.3 Return: idempotent

- A retried return that reaches a closed loan returns `409 already_returned`;
  the app treats it as success.
- A transport error is retried once after re-reading the open leases; if the loan
  is gone, treat it as returned. If it is still open after the retry, show “No se
  pudo confirmar la devolución” and do not keep retrying automatically.
- No partial returns.

### 11.4 Token and server failures

- `401` on any call puts the app in a “token revoked” state: actions are blocked,
  the footer turns red, and the PIN/Settings path stays available. No cached
  writes are attempted.
- A missing new endpoint is a configuration/deployment error, not a member error;
  show the setup/upgrade message.

---

## 12. UX rules

### 12.1 Responsive layout

- No hardcoded orientation; all screens support portrait and landscape.
- Single-column content with a max width (~640 dp) and generous margins; the
  scanner is full-bleed. On wide screens the two Home buttons may sit side by side.
- Primary targets at least 56 dp high; body text at least 16 sp; titles 24–32 sp.
- The largest element on every screen is the action the user came to perform.
- Visual language is `DESIGN.md` (El Aguayo); light and dark are both required.
  Kiosk defaults to light; staff may force light/dark in settings.

### 12.2 Timing

| Event | Behaviour |
|---|---|
| Successful action | Result for 5 s, then Home; “Hacer otra cosa” skips the wait |
| Idle on scanner / lend / return | 90 s → Home, clearing member, terms and scan state |
| PIN dialog | No idle reset while open |
| Repeated identical scan | Ignored for 2 s |
| Home | No idle reset |

Animations are short (≤200 ms) and optional; respect “remove animations” if
practical.

### 12.3 Sound and touch

- Short, distinct tones: scan detected, success, error.
- Vibration on scan and success when the device has a vibrator.
- No sound on Home; volume keys are not intercepted.

### 12.4 Accessibility

- Every icon has a content description; buttons have text labels.
- Status is never conveyed by colour alone (“Vencido” text, not just red).
- TalkBack order follows the visual order.
- Text scales with the system font size without clipping; scrolling is allowed
  where needed.
- Contrast meets WCAG AA for text and controls.

### 12.5 Language and time

- Strings in `values/` (English) and `values-es/` (Spanish).
- Resolution: persisted override → system locale (`es-*` → Spanish, otherwise
  English).
- Due times are shown in the device’s local time zone, 24-hour, `dd/MM HH:mm`.
- API timestamps are UTC ISO 8601; parse both with and without milliseconds.
- Plurals: “1 unidad / N unidades”, “1 hora / N horas”.

### 12.6 Copy deck (key strings)

| Key | es | en |
|---|---|---|
| home.title | Préstate Cosas | Lend Things |
| home.lead | Presta o devuelve material del hacklab. | Lend or return hacklab gear. |
| home.lend | Prestar algo | Lend something |
| home.return | Devolver algo | Return something |
| scan.title | Escanea la etiqueta | Scan the sticker |
| scan.hint | Apunta al QR de la etiqueta del artículo. | Point at the item’s QR sticker. |
| scan.manual | Introducir código | Enter code |
| scan.flip | Cambiar cámara | Switch camera |
| scan.torch | Linterna | Torch |
| scan.invalid | Ese QR no es una etiqueta de Cosas. | That QR is not a Cosas sticker. |
| item.shelf | En estantería: %d | On the shelf: %d |
| item.location | Ubicación: %s | Location: %s |
| lend.member | ¿Quién se lo lleva? | Who is taking it? |
| lend.search | Buscar persona | Search person |
| member.inactive | Sin acceso: debe iniciar sesión en Cosas. | No access: sign in to Cosas first. |
| member.not_found | No aparece. Que inicie sesión una vez en Cosas. | Not listed. Ask them to sign in to Cosas once. |
| lend.until | ¿Hasta cuándo? | Until when? |
| lend.qty | Cantidad | Quantity |
| lend.confirm | Prestar | Lend |
| return.open | Préstamos abiertos | Open loans |
| return.none | Este artículo no está prestado. | This item is not on loan. |
| return.confirm | Marcar como devuelto | Mark as returned |
| return.dialog | ¿Devolver «%1$s» de %2$s? | Return “%1$s” from %2$s? |
| result.lent | Prestado | Lent |
| result.returned | Devuelto | Returned |
| result.again | Hacer otra cosa | Do something else |
| result.already | Ya estaba devuelto. | It was already returned. |
| error.unknown | Código desconocido. | Unknown code. |
| error.gone | Este artículo fue eliminado o la etiqueta fue retirada. | This item was deleted or the sticker retired. |
| error.not_leaseable | Este artículo no se puede prestar. | This item cannot be lent. |
| error.no_qty | No quedan unidades en la estantería. | No units left on the shelf. |
| error.network | Sin conexión con Cosas. | No connection to Cosas. |
| error.token | Token no válido o revocado. | Invalid or revoked token. |
| error.server | Cosas no está disponible. | Cosas is unavailable. |
| error.rate | Demasiadas peticiones. Espera un momento. | Too many requests. Wait a moment. |
| settings.title | Ajustes | Settings |
| kiosk.label | Modo kiosco | Kiosk mode |
| pin.title | PIN de personal | Staff PIN |
| pin.wrong | PIN incorrecto. | Wrong PIN. |
| pin.cooldown | Demasiados intentos. Espera %d s. | Too many attempts. Wait %d s. |
| setup.title | Configurar este dispositivo | Set up this device |
| setup.scan | Escanear QR de configuración | Scan setup QR |
| setup.manual | Introducir URL y token | Enter URL and token |
| setup.bad_scope | Este token no es de tipo Tablet. | This is not a Tablet token. |
| setup.old_server | Actualiza Cosas en el servidor. | Update Cosas on the server. |
| kiosk.home_hint | Para que Inicio vuelva a esta app, elígela como pantalla de inicio. | To make Home return here, set this app as the Home app. |

---

## 13. Security and privacy

- Token: `kiosk` scope only; app-private storage; `allowBackup=false`; masked in
  all UI; excluded from logs and crash reports; never sent anywhere except the
  configured `cosas` origin.
- Setup and Settings screens set `FLAG_SECURE` (screenshots/recents preview
  blacked out) because they can reveal the token or PIN.
- Provisioning QR is treated as a secret; it is shown once by the admin, scanned
  physically, and discarded.
- PIN: PBKDF2-HMAC-SHA1 with a per-device random salt and a calibrated iteration
  count (target ~200–400 ms on the tablet); constant-time comparison; cooldown
  persisted across restarts.
- Member data: only `id`, display name, username and `can_borrow` are kept in
  memory; recent members are stored locally as a convenience and cleared on
  re-provisioning. No emails, OIDC subjects or login history.
- Camera frames are decoded in memory and dropped.
- No analytics, telemetry, crash upload or third-party SDK.
- TLS certificate and hostname validation are always on. No user override.
- The kiosk is trust-based: anyone can pick any member. This is accepted; the
  loan book records the choice.

---

## 14. Technical design constraints

Not code, but binding guidance for the implementation.

### 14.1 Dependencies

Allowed / recommended:

- Kotlin (AGP 9 built-in Kotlin support), AndroidX AppCompat, Material Components,
  ConstraintLayout, Lifecycle ViewModel/LiveData (or plain state holders).
- ZXing `core` (pure Java) for QR decoding. No `zxing-android-embedded` if it
  would add a native/scanner dependency; Camera1 preview + ZXing `PlanarYUVLuminanceSource`
  is sufficient.
- OkHttp **3.12.x** (the last line that supports Android 4.x / API 19) + Okio,
  for HTTP and TLS 1.2 configuration. OkHttp 3.13+ requires API 21 and must not
  be used. Alternatively `HttpsURLConnection` with an explicit TLS 1.2
  `SSLContext`.
- Android `org.json` for parsing. No Gson/Moshi required.

Forbidden for v1: Compose, CameraX, ML Kit, Play Services, WorkManager, Room,
Navigation, Hilt/Dagger, Kotlin serialization if it raises the effective minimum,
Firebase, any dependency with native `.so` files or minSdk > 19.

### 14.2 Compatibility rules

- Do not use APIs introduced after 19 without `Build.VERSION.SDK_INT` guards:
  `java.time`, `java.util.stream`, `java.util.function`, `String.join`,
  `List.sort`, `Objects.requireNonNull` is API 19 (allowed), `StandardCharsets`
  is API 19, `Files` is API 26, `Base64` (android.util) is API 8.
- Do not depend on Java 8 default methods/desugaring beyond what the current
  module already enables. Avoid `java.time` entirely; use `SimpleDateFormat` and
  `Calendar`.
- Runtime permissions: request `CAMERA` on API 23+; on API 19 it is granted at
  install. Never request storage.
- Keep the APK free of native libraries so the universal APK runs on x86 and
  ARM tablets.

### 14.3 Runtime shape

- Single `MainActivity` with fragments/screens and a small state holder; process
  death returns to Home (privacy) rather than restoring a half-filled form.
- One background executor for HTTP; one decode thread for the camera; all UI
  updates on the main thread.
- Camera released in `onPause`; reacquired in `onResume`; rotation recreates the
  preview safely.
- In-memory caches: first photo per code (small LRU), member page (5 min),
  connectivity state. No image or response cache on disk.
- Diagnostic ring buffer in memory + optional bounded file? V1 keeps it in
  memory only, capped at 100 entries, no PII.

### 14.4 Manifest expectations

- `INTERNET`, `CAMERA`, `VIBRATE`.
- `uses-feature` camera front optional, not required.
- `allowBackup=false`, `fullBackupContent=false`, `dataExtractionRules` denying
  everything.
- A disabled `activity-alias` for `MAIN`/`HOME`/`DEFAULT`; enabled only by staff.
- `MainActivity` single-task so Home-press returns to the app cleanly when it is
  the launcher.
- Release build: cleartext traffic disabled, no debuggable, minify/optimise on.
- Debug build: cleartext allowed to the local test server only.

---

## 15. Test plan and acceptance criteria

### 15.1 Unit tests (JVM)

- Code normalisation: full URL from any host, raw, pretty, lowercase, dashes,
  spaces, forbidden letters, wrong length, other QR content.
- Setup URI parsing: valid, missing fields, wrong version, http in release,
  non-kiosk token response, malformed percent-encoding.
- Duration presets → hours; quantity bounds; `qty == 1` hides stepper.
- Member filtering: case, accents, duplicate display names, inactive members.
- Error mapping for every status/code in §11.1.
- Timestamp parsing with/without milliseconds; local display; overdue comparison.
- PIN hashing/verification, cooldown arithmetic, persistence.
- Idle/reset and success countdown state transitions.

### 15.2 Instrumentation (API 19 x86 emulator + one real Cloverview tablet)

- First run: no config → wizard; QR and manual setup; wrong scope rejected.
- Lend happy path; non-lendable, zero qty, broken, missing.
- Return: 0, 1 and 2 open loans; inactive member’s loan; already returned.
- Network cut before/after POST: no duplicate loans; reconciliation works.
- Token revoked mid-session: blocked actions, PIN path still works.
- Camera: front/back, torch availability, permission denial, rotation,
  background/foreground.
- Rotate every screen; process death returns Home.
- Kiosk: immersive, keep-awake, back suppression, PIN exit, persistence,
  Home-as-launcher behaviour.
- PIN lockout, re-provision reset, language switch, font scaling.
- 20 consecutive lends/returns: no leak/ANR, camera restarts cleanly.

### 15.3 Acceptance checklist

1. Fresh install → setup → home in under 3 minutes with a provisioning QR.
2. A `read`/`write` token is refused; only `kiosk` is accepted.
3. Scanning a printed production sticker works with the front camera by default,
   and after switching cameras.
4. A lend creates exactly one loan (verified in `cosas`), with the member’s
   display name and selected hours/qty.
5. A return closes the selected open loan and restores shelf quantity.
6. A member inactive for 31 days cannot be lent to; 29 days can; the message is
   clear and the server also refuses a forged request.
7. An item lent from the web/phone can be returned from the tablet.
8. Duplicate taps and lost responses never create two loans; a lost return
   response is reconciled as returned.
9. Unknown/retired/deleted codes, no stock, non-lendable and network failures all
   produce the specified messages and never a crash.
10. Kiosk mode survives reboot, keeps the screen on, blocks Back, and exits only
    with the PIN.
11. Token and PIN never appear in logs, screenshots, backups or the UI after
    setup.
12. All screens work in phone portrait and tablet landscape; language is es/en.
13. The app runs on the actual x86 tablet at API 19 with TLS 1.2 and no GMS.
14. Cold start ≤ 3 s, first preview ≤ 2 s, scan decode ≤ 1 s on the target tablet
    (best effort; not a hard gate if hardware is slower, but no ANR).

### 15.4 Backend tests

The companion document lists the required `cosas` tests (member upsert,
inactivity boundary, kiosk lease read, `member_id` enforcement, setup QR).

---

## 16. Release and operations

- Distribution: signed release APK, sideloaded via adb/file manager; no Play
  Store. Version shown in Settings/About. No auto-update in v1.
- Deployment per tablet:
  1. Install APK.
  2. Scan the setup QR (or enter URL + token).
  3. Set PIN; enable kiosk.
  4. Optionally set r00thouse as the Home app.
  5. Test one lend and one return.
- Token rotation: create a new kiosk token in `cosas`, re-provision each tablet,
  revoke the old token. Revocation takes effect on the next request.
- Lost/stolen tablet: revoke the token in `cosas`; close open loans from
  `/leases`; the app shows “Token no válido” and cannot write.
- Backend prerequisite: deploy the companion `cosas` changes before rolling out
  the app; the app refuses an old server at setup.

---

## 17. Future work (explicitly not v1)

- Phone experience without an API key (OIDC login, browse/lend only).
- Additional smart-hacklab panels on Home.
- Item browsing/search and “what’s in the lab” view.
- Overdue reminders/notifications, reservations, waitlists.
- Partial returns and multi-unit return in one action.
- Member self-service “my loans”.
- DPC/device-owner kiosk, Lock Task on newer tablets, fleet provisioning.
- Admin member management/blocking in `cosas`.
- Photo upload / item editing from the tablet.

---

## 18. Assumptions to confirm during review

1. APK distribution is sideload-only; no store or self-update.
2. “1 month” means 30 rolling days (720 h), evaluated with the server clock.
3. The `cosas` admin page may show a one-time setup QR; this is acceptable scope
   for the backend change.
4. No visitor/guest lending and no staff override of the inactivity rule.
5. A member must have logged in to the `cosas` web app at least once to appear in
   the picker.
6. The tablet deployment allows setting r00thouse as the Home app; if not, kiosk
   is immersive-only and Home exits the app.
7. The front camera is present; if a tablet lacks one, the app falls back to the
   back camera and the preference screen reflects reality.
8. The production certificate chain is RSA and trusted by the tablets (operator
   confirmed TLS 1.2 works).
9. **Admin members page is read-only in v1.** The selected backend option
   included admin member management, but this spec narrows it to a list (name,
   username, last login, `can_borrow`) plus the automatic rows created by OIDC
   login. Manual create/rename/deactivate would need its own decision because a
   manually created row would let someone borrow for 30 days without ever
   logging in, which undermines the rule in D7. If staff need to block a member
   immediately, that is a separate feature (a `deactivated` flag and its UI).
