---
name: r00thouse — El Aguayo
description: Design system for the r00thouse lending kiosk, imported from the Hacklab membresías system and extended with a dark counterpart.
colors:
  hilo: "#f1e9d8"
  hilo-deep: "#e6d9ba"
  hilo-line: "#d8c9a3"
  negro: "#1f1f1f"
  negro-soft: "#4a463c"
  verde: "#17ef00"
  verde-deep: "#0b7700"
  egreso: "#ff5a5a"
  egreso-deep: "#a82a22"
  pendiente: "#ffaa00"
  pendiente-deep: "#8a5a00"
  noche: "#1f1f1f"
  noche-capa: "#2a2a25"
  noche-capa-alta: "#35352f"
  noche-linea: "#938b7d"
  noche-texto: "#f1e9d8"
  noche-texto-dim: "#bdb3a0"
  noche-verde: "#17ef00"
  noche-verde-presionado: "#0f9a00"
typography:
  display:
    fontFamily: "JetBrains Mono"
    fontWeight: 800
    fontSize: "32sp phone / 44sp tablet"
    lineHeight: 1.05
    letterSpacing: "-0.01em"
  headline:
    fontFamily: "JetBrains Mono"
    fontWeight: 800
    fontSize: "24sp phone / 32sp tablet"
    lineHeight: 1.08
  title:
    fontFamily: "JetBrains Mono"
    fontWeight: 700
    fontSize: "20sp"
    lineHeight: 1.2
  body:
    fontFamily: "Archivo"
    fontWeight: 400
    fontSize: "16sp phone / 18sp tablet"
    lineHeight: 1.55
  label:
    fontFamily: "JetBrains Mono"
    fontWeight: 500
    fontSize: "12sp"
    lineHeight: 1.4
    letterSpacing: "0.08em"
  data:
    fontFamily: "JetBrains Mono"
    fontWeight: 700
    fontSize: "16sp"
    lineHeight: 1.35
rounded:
  all: "0dp"
spacing:
  xs: "4dp"
  sm: "8dp"
  md: "12dp"
  base: "16dp"
  lg: "24dp"
  xl: "32dp"
  xxl: "48dp"
  xxxl: "72dp"
components:
  home-primary:
    backgroundColor: "{colors.verde}"
    textColor: "#000000"
  home-secondary:
    backgroundColor: "{colors.hilo}"
    textColor: "{colors.negro}"
    border: "2dp solid {colors.negro}"
  night-home-secondary:
    backgroundColor: "{colors.noche-capa}"
    textColor: "{colors.noche-texto}"
    border: "2dp solid {colors.noche-linea}"
  panel:
    backgroundColor: "{colors.hilo}"
    textColor: "{colors.negro}"
    border: "2dp solid {colors.negro}"
  night-panel:
    backgroundColor: "{colors.noche-capa}"
    textColor: "{colors.noche-texto}"
    border: "2dp solid {colors.noche-linea}"
---

# Design System: r00thouse — El Aguayo

## Overview

**Creative North Star: “El Aguayo — el colectivo tejido”.**

r00thouse wears the same cloth as the Hacklab’s membership app: a geometric
Andean textile where the warp is ink (`#1F1F1F`), the weft is the 2022 phosphor
green (`#17EF00`) and the ground is undyed thread (`#F1E9D8`). A loan is a thread
that enters the weave and returns to it. The hexagon is the cell of the weave;
the dashed edge is a seam; the diagonal band is the selvedge.

This system is **imported**, not re-invented. Source:
`/home/looper/GitHub/hacklab-membresias` at commit `43a553d` (2026-11-24):
`/home/looper/GitHub/hacklab-membresias/DESIGN.md`, its design metadata and its
public CSS. The user chose the full system, the Hacklab logo, bundled offline
fonts, and **light + dark**.

Two modes, one world:

- **Modo hilo** — the source’s light mode: cream fibre, ink, green signal.
- **Aguayo nocturno** — a new dark counterpart for r00thouse. The source retired
  its old dark panel; this is **not** that panel. It is the same weave after
  dark: ink ground, thread text, phosphor signal. No `#0A0A0A`, no glow, no
  neon halo.

The app is an appliance, not a website. The system is translated to Android
sizes, touch states and typography; the textile logic stays.

**Key characteristics**

- Three committed materials: hilo, ink, green — plus amber (pending) and red
  (fault/overdue).
- Radius 0 everywhere. Squareness is the identity.
- JetBrains Mono for titles, labels and data; Archivo for prose.
- Seams: dashed rules, not soft dividers.
- Selvedge: a diagonal green/ink band, used at section edges, never as wallpaper.
- Hexagon cells for state, steps and badges — sparingly.
- No shadows, no glow, no gradients. Depth is tonal and drawn with 1–2 dp lines.
- One motion: the weave. Short, staggered, removable.

---

## 1. What is imported, what is adapted

**Imported**

- Palette, type pairing, radius 0, seam/selvedge/hexagon language.
- Component logic: primary green button, outlined secondary, mono labels,
  square inputs, dashed list separators, flat panels.
- Hacklab wordmark and hexagon mark (`landing-logo-2022.svg`).
- JetBrains Mono and Archivo, bundled for offline use.

**Adapted for Android**

- Sizes in sp/dp, 48 dp touch targets, 56 dp primary controls.
- Touch pressed/focused states instead of hover.
- Material components skinned square; no Material 3 colour roles leaking in.
- A dark mode built for this app.
- No marketing sections, pricing, membership certificate, photography collage
  or Persuade layout from the source.

**Not imported**

- The source’s retired dark panel tokens (`#0A0A0A`, green glow, old
  `style.css`).
- The membership product’s content, prices, plans, photos or copy.
- External brand colours. The only borrowed brand is the Hacklab’s own.

---

## 2. Colour

### 2.1 Light — Modo hilo

| Token | Hex | Use |
|---|---|---|
| `hilo` | `#F1E9D8` | App background, sheets, inputs |
| `hilo-deep` | `#E6D9BA` | Secondary surface, selected row, pressed secondary |
| `hilo-line` | `#D8C9A3` | Decorative seams on hilo; **not** an essential border |
| `negro` | `#1F1F1F` | Primary text, 2 dp panel borders, app bar |
| `negro-soft` | `#4A463C` | Secondary text, placeholders, metadata |
| `verde` | `#17EF00` | Primary fill, active signal, selvedge |
| `verde-deep` | `#0B7700` | Green text/icons on hilo, focus, pressed primary |
| `egreso` | `#FF5A5A` | Danger fill; only with black text |
| `egreso-deep` | `#A82A22` | Danger text/icons on hilo |
| `pendiente` | `#FFAA00` | Pending fill; only with black text |
| `pendiente-deep` | `#8A5A00` | Pending text/icons on hilo |

Measured contrast on `hilo`: `negro-soft` 7.79:1, `verde-deep` 4.76:1,
`pendiente-deep` 4.91:1, `egreso-deep` 5.76:1. Black on `verde` 13.38:1, black
on `egreso` 6.86:1, black on `pendiente` 11.0:1.

**La Regla del Fósforo.** Green means “live or act”. It never decorates body
copy. On hilo, phosphor green is a surface/fill only; small green text uses
`verde-deep`. Aim for roughly 90–95% hilo/ink, with green as the exception.

### 2.2 Dark — Aguayo nocturno

| Token | Hex | Use |
|---|---|---|
| `noche` | `#1F1F1F` | App background; the ink warp, not pure black |
| `noche-capa` | `#2A2A25` | Cards, sheets, secondary surface |
| `noche-capa-alta` | `#35352F` | Pressed/selected surface, input wells |
| `noche-linea` | `#938B7D` | Essential borders and seams (≥3:1 on all night surfaces) |
| `noche-texto` | `#F1E9D8` | Primary text; the same thread |
| `noche-texto-dim` | `#BDB3A0` | Secondary text, metadata (7.94:1 on `noche`) |
| `noche-verde` | `#17EF00` | Signal, focus, active state, primary fill |
| `noche-verde-presionado` | `#0F9A00` | Pressed primary fill; black text 5.64:1 |
| `noche-egreso` | `#FF5A5A` | Danger text and fill (5.39:1 on `noche`) |
| `noche-pendiente` | `#FFAA00` | Pending text (8.64:1 on `noche`) |

On night surfaces, `noche-verde` may be used as small text (10.5:1), but it is
still a signal, not a body colour. Borders use `noche-linea`, never
`negro-soft` (1.75:1 on night, invisible).

### 2.3 Semantic mapping

| Semantic | Light | Dark |
|---|---|---|
| Screen background | `hilo` | `noche` |
| Panel/card | `hilo-deep` | `noche-capa` |
| Raised/pressed | `hilo` + ink border | `noche-capa-alta` |
| Essential border | `negro` 1–2 dp | `noche-linea` 1–2 dp |
| Primary text | `negro` | `noche-texto` |
| Secondary text | `negro-soft` | `noche-texto-dim` |
| Primary action fill | `verde` | `noche-verde` |
| Primary action text | black | black |
| Focus | `verde-deep` 2 dp | `noche-verde` 2 dp |
| Active / available | `verde-deep` text; `verde` fill | `noche-verde` |
| Pending / due soon | `pendiente-deep` text | `noche-pendiente` |
| Overdue / broken / missing | `egreso-deep` text | `noche-egreso` |
| Disabled | `negro-soft` at 45% | `noche-texto-dim` at 45% |

Status is never colour-only. The chip always carries a word.

---

## 3. Typography

**JetBrains Mono** — the terminal voice: titles, labels, numbers, codes, buttons.
**Archivo** — the human voice: sentences, descriptions, help.

Bundled weights:

- JetBrains Mono: 400, 500, 700, 800.
- Archivo: 400, 500, 700, 800, 900.

Files live in `design/fonts/`. Android loads them from the app’s asset directory
with `Typeface.createFromAsset`; resource fonts require API 26 and cannot be the
only path on the API 19 floor. Cache the four/six typefaces once; do not
recreate per row.

### 3.1 Roles

| Role | Android | Use |
|---|---|---|
| Display | JBM 800, 32 sp phone / 44 sp tablet, lh 1.05, tracking −0.01 em | Home title, result outcome |
| Headline | JBM 800, 24 sp / 32 sp, lh 1.08 | Screen titles, empty-state headline |
| Title | JBM 700, 20 sp, lh 1.2 | Item name, member name in confirm, dialog title |
| Body | Archivo 400, 16 sp / 18 sp, lh 1.55 | Instructions, descriptions, help, errors |
| Label | JBM 500, 12 sp, uppercase, tracking 0.08 em | Field labels, chips, table headers, button text |
| Data | JBM 700, 16 sp; codes 22–24 sp; tabular figures | Codes, quantities, due times, counters |
| Caption | Archivo 400, 14 sp, `negro-soft` | Metadata, secondary lines |

**La Regla del Prompt.** If it is a label, command or datum → JetBrains Mono,
uppercase where it is a label. If it is prose to read → Archivo. Never mix the
voices inside one line.

### 3.2 Rules

- Body minimum 16 sp; never smaller than 14 sp for secondary text.
- Use `sp` for all text; allow font scale up to 1.3×. Rows wrap and grow; never
  clip.
- Codes use tabular figures and uppercase Crockford characters. Show the pretty
  form `XXXX-XXXX-XXXX-XXXX`, never lowercase.
- Times use 24 h `dd/MM HH:mm`, data voice.
- Spanish is primary; English strings follow the same hierarchy. Do not set
  body text in all caps.

---

## 4. Layout and spacing

Base unit: **4 dp**. Scale: 4 / 8 / 12 / 16 / 24 / 32 / 48 / 72.

- Phone side margin: 24 dp. Tablet: 32 dp; wide kiosk: 48 dp.
- Content max width: 720 dp for reading and forms; 960 dp for the Home action
  pair.
- Gutter between cards: 16 dp phone, 24 dp tablet.
- Section spacing: 32–48 dp; more space above a title than below it.
- Touch target minimum 48 dp; primary actions 56 dp; Home action panels are the
  largest elements on the screen.
- Safe areas: API 19 has no edge-to-edge insets; use `fitsSystemWindows` and keep
  content out of the status/navigation bars. In kiosk immersive mode, maintain
  24 dp inner padding so content never touches the bezel.
- Orientation: both. Home stacks below 600 dp width and splits into two panels at
  or above 600 dp. Scanner is full-bleed. Forms stay single-column at 720 dp.
- Tablet does not get a different information architecture; it gets more air and
  a side-by-side Home.

### 4.1 Screen skeletons

- **Home:** 64 dp top bar; display title; one-line lead; two action panels; a
  short “Escanea el QR del material” label; 8 dp selvedge at the bottom.
- **Scanner:** full-bleed camera; 64 dp instruction bar; centred viewfinder;
  56 dp square torch/flip controls; 64 dp manual-entry bar.
- **Lend:** step markers (1 Escanear · 2 Quién · 3 Confirmar); item card; member
  search and picked member; duration segments; quantity only when `qty > 1`;
  primary confirm at the bottom of the scroll or pinned above the nav bar.
- **Return:** open-loan list; each row item + borrower + due; selection; confirm.
- **Result:** full-screen outcome; 8 dp selvedge; hexagon stamp; detail lines;
  5 s countdown rule; secondary “Hacer otra cosa”.
- **Setup:** three steps (Conectar · PIN · Kiosk) with hexagon markers joined by a
  dashed seam.
- **Settings:** sectioned list, 56 dp rows, dashed separators.

---

## 5. Shape and material

- **Radius 0** on buttons, cards, inputs, dialogs, chips, images, switches.
- Panel borders: 2 dp ink (`negro`) in light; 2 dp `noche-linea` in dark.
- Row/input borders: 1 dp. Never rely on a shadow to separate surfaces.
- **Seams:** dashed 1 dp line, 6 dp dash / 4 dp gap, `hilo-line` on hilo and
  `noche-linea` on night. Use for section joins, selected-row inner frame and
  table row separators. Do not outline every box.
- **Selvedge:** 8 dp high, 45° stripes of `verde` and `negro`, 6 dp per stripe.
  On dark, `verde` and `noche`. Use at the top/bottom of Home and Result, and as
  a section marker in Setup. Never behind text.
- **Hexagon:** pointy-top cell derived from the logo
  (`50% 0, 100% 25%, 100% 75%, 50% 100%, 0 75%, 0 25%`). Use for status stamps,
  step markers and the logo. Not for every bullet.
- **Photo frame:** 2 dp ink border + 1 dp dashed inner seam, 4 dp inset. On dark,
  2 dp `noche-linea` + dashed `noche-linea`.
- **Elevation:** 0. Set `android:elevation="0dp"` and remove state list
  animators on skinned Material views. Depth comes from tonal layers.
- **No gradients**, except the hard-stop diagonal selvedge. No blur, no glass, no
  translucent cards.

---

## 6. Motion

- Easing: `cubic-bezier(0.22, 1, 0.36, 1)` (“ease-weave”).
- Standard transition: 200 ms. Pressed state: 120 ms. No scale, no bounce.
- **The weave:** on first Home load only, panels enter with opacity 0→1 and
  translateY 12 dp→0, 550 ms, staggered 70 ms. Nothing else on Home animates.
- Scanner: no decorative motion. A successful decode uses a 120 ms green frame
  flash plus tone/vibration.
- Result: stamp 180 ms, then static. Countdown bar is a 2 dp rule that shrinks
  linearly; it is information, not decoration.
- Respect “remove animations”: read `Settings.Global.ANIMATOR_DURATION_SCALE`
  (API 17+) and skip the weave/transition when it is 0. No infinite loops.
- Screen changes: 150 ms fade or instant. No slide, no shared-element hero.

---

## 7. Components

### 7.1 Top bar

- 64 dp. Light: `hilo` background, 1 dp `negro` bottom. Dark: `noche`
  background, 1 dp `noche-linea` bottom.
- Left: hexagon mark 32 dp + `r00thouse` in JBM 800, 20 sp, lowercase.
- Optional screen title in JBM 700, 20 sp. No gear icon in kiosk; the title is the
  long-press target (behaviour in `SPEC.md`).
- No elevation, no blur, no translucent bar.

### 7.2 Home action panels

Two panels; the largest elements in the app.

- **Prestar** — primary: `verde` fill, black text, 2 dp `verde` border, 48 dp
  line icon, label JBM 800 24 sp uppercase, subtitle Archivo 16 sp.
- **Devolver** — secondary: `hilo` fill, `negro` text, 2 dp `negro` border. Dark:
  `noche-capa` fill, `noche-texto`, 2 dp `noche-linea`.
- Min height 160 dp phone / 200 dp tablet. Full width in a stack; equal columns at
  ≥600 dp.
- Pressed: Prestar → `verde-deep` fill + `hilo` text; Devolver → `negro` fill +
  `hilo` text (dark: `hilo` fill + `negro` text). Rectangular state only.
- Focus: 2 dp `verde-deep` (dark: `noche-verde`) outline, 2 dp offset.
- The panel is one target; the whole surface is tappable.

### 7.3 Buttons

- Height 56 dp; padding 16 dp horizontal; JBM 500 14 sp uppercase, 0.09 em.
- **Primary:** `verde` fill, black text, 2 dp border. Pressed: `verde-deep` fill,
  `hilo` text, plus a 1 dp dashed inner frame at 4 dp inset (the “stitch”).
  Dark: `noche-verde` fill; pressed `noche-verde-presionado`.
- **Secondary:** transparent, 2 dp `negro` border, `negro` text. Pressed: `negro`
  fill, `hilo` text. Dark: `noche-linea` border, `noche-texto`; pressed `hilo`
  fill, `negro` text.
- **Danger:** `egreso` fill, black text; only for destructive settings actions.
  Never for “Devolver”.
- **Disabled:** 45% opacity, 1 dp dashed border, no fill. Never green.
- Full-width on phones; max 320 dp on tablet forms.
- No uppercase body text inside buttons; labels only.

### 7.4 Scanner

Camera chrome is **always hilo/ink**, independent of light/dark, because the
camera image is the surface. The rest of the app still follows the theme.

- Camera preview fills the screen; status/navigation bars hidden in kiosk.
- Instruction bar: `hilo` panel, 2 dp `negro` border, JBM 500 14 sp uppercase:
  “Apunta al QR del material”.
- Viewfinder: square, min(70% width, 360 dp); 2 dp `hilo` frame + 1 dp dashed
  `verde-deep` inset at 6 dp; four 16 dp corner ticks in `verde-deep`. No rounded
  corners.
- Torch and flip: 56 dp squares, `hilo` fill, 2 dp `negro` border, 2 dp line
  icons; pressed `negro` fill + `hilo` icon. Disabled torch at 45%.
- Bottom bar: 64 dp `hilo`, 2 dp top border, “Ingresar código” in JBM 500 14 sp
  uppercase, with keypad icon.
- Decode flash: 120 ms `verde` frame; no full-screen white flash.
- Error banner: `egreso` 8% wash, 2 dp `egreso-deep` border, `egreso-deep` text.

### 7.5 Item card

- `hilo-deep` panel (dark: `noche-capa`), 2 dp border; 16 dp padding.
- Photo 96 dp square at the start if available; 2 dp border + dashed inner seam.
  If not, a 48 dp hexagon placeholder in `verde-deep`/`noche-verde` on `hilo`.
- Name: JBM 700 20 sp, max 2 lines. Code: JBM 500 12 sp uppercase, `negro-soft`
  (dark: `noche-texto-dim`). Location: Archivo 14 sp. Status chip trailing or
  below the name.
- `qty` shown as data only when > 1: “3 en estante”.
- No photo carousel in v1; first photo only.

### 7.6 Status chips

- 28 dp high, 8 dp horizontal padding, 1 dp border, JBM 500 12 sp uppercase.
- Available: `verde-deep` text, transparent fill, `hilo-line` border (light);
  `noche-verde` text, `noche-capa` fill, `noche-linea` border (dark).
- In use: `verde` fill, black text (light); `noche-verde` fill, black text (dark).
- Pending/overdue: `pendiente` fill, black text; or `pendiente-deep` text on
  transparent when the chip sits on hilo.
- Broken/missing/overdue: `egreso` fill, black text; `egreso-deep` text on hilo.
- Always include the word: “Vencido”, “Roto”, “Perdido”, “En uso”.

### 7.7 Member picker

- Search field 56 dp, 1 dp `negro` border, `hilo` fill; focus 2 dp `verde-deep`.
  Dark: `noche-capa-alta`, `noche-linea`, focus `noche-verde`.
- Recent chips: square, 40 dp high, 1 dp border, JBM 500 12 sp; selected =
  `verde` fill + black text. Max 12, horizontally scrollable.
- Rows: 64 dp min, 16 dp padding, name Archivo 700 18 sp, `@username` JBM 500
  12 sp dim. Dashed 1 dp separator between rows.
- Selected row: `hilo-deep` background + 2 dp `verde-deep` left rule (dark:
  `noche-capa-alta` + `noche-verde`). No check circle; use a 12 dp hexagon.
- Inactive: 45% opacity, amber “Sin acceso” label, row not tappable. The reason
  stays visible, not only in a toast.
- Empty result: dashed 1 dp panel, JBM 700 16 sp “Sin coincidencias”, Archivo 14
  sp “Debe iniciar sesión en Cosas al menos una vez.”

### 7.8 Duration and quantity

- Duration: four equal square segments, 56 dp high, 1 dp `negro` dividers, no
  radius. Labels `1 H`, `4 H`, `24 H`, `1 SEM` in JBM 500 14 sp uppercase.
  Selected: `verde` fill, black text. Unselected: `hilo`; dark `noche-capa`.
  Default 24 H.
- Quantity: row label “Cantidad” + stepper. Buttons 48 dp square, 1 dp border,
  `−`/`+` in JBM 700 20 sp; value 56 dp wide, JBM 700 20 sp, tabular. Disabled
  minus at 1. Only rendered when shelf `qty > 1`.

### 7.9 Confirmation

- Not a dialog. A panel with the item, member, duration and quantity.
- Rows: label JBM 500 12 sp uppercase dim on the left; value Archivo 16 sp or JBM
  700 for data on the right; 1 dp dashed separators.
- Primary action pinned at the bottom of the panel: “Prestar” / “Devolver”.
- Secondary “Cancelar” as a text button, JBM 500 14 sp, `negro-soft`; no border.
- No “Are you sure?” after this screen; this screen is the confirmation.

### 7.10 Return list

- One row per open loan: item name (JBM 700 18 sp), borrower (Archivo 14 sp),
  due (JBM 500 12 sp; `egreso-deep` if overdue), quantity if > 1.
- Row 72 dp min; 1 dp dashed separator; selected row gets a 2 dp `verde-deep`
  left rule and `hilo-deep` background.
- A single “Devolver” primary button at the bottom, disabled until a row is
  selected. No per-row buttons.
- Empty: “No hay préstamos abiertos de este material.” with a dashed frame.

### 7.11 Result

- Full-screen, no top bar. 8 dp selvedge at the top.
- Hexagon stamp 72 dp: success `verde` fill with black check; error `egreso`
  fill with black alert mark.
- Outcome: JBM 800 32 sp/44 sp, black on hilo (dark: hilo on night).
- Detail lines: item, member, due/returned time, quantity.
- 5 s countdown: 2 dp rule under the content, `verde-deep` on `hilo-line`
  (dark: `noche-verde` on `noche-linea`).
- Secondary “Hacer otra cosa” at the bottom; no primary button.
- Error: same layout with `egreso` selvedge and a “Reintentar” secondary; never a
  red screen.

### 7.12 PIN dialog and keypad

- Scrim: `negro` at 60%. Panel: `hilo`, 2 dp `negro` border, max width 360 dp,
  zero radius, no shadow. Dark: `noche-capa`, 2 dp `noche-linea`.
- Title JBM 700 20 sp; one line of Archivo 14 sp help.
- PIN cells: 6 squares 24×28 dp, 1 dp `negro` border, filled `negro` when typed;
  error state 2 dp `egreso-deep` and a text message. Never dots-only: show a label
  “PIN”.
- Keypad 3×4, 64 dp square keys, 1 dp separators, JBM 700 20 sp; bottom row
  cancel/backspace. Pressed `hilo-deep` (dark: `noche-capa-alta`).
- Cooldown: a 2 dp amber rule and text “Espera 30 s”; keypad disabled.

### 7.13 Settings list

- Section heading: JBM 500 12 sp uppercase, `verde-deep` (dark: `noche-verde`),
  with an 8 dp selvedge tick above.
- Row 56 dp min: label JBM 500 14 sp; value Archivo 14 sp dim; chevron 16 dp.
- 1 dp dashed separators. Pressed `hilo-deep` (dark: `noche-capa-alta`).
- Switch: 48×28 dp square track, 2 dp border, 20 dp square thumb; off = `hilo`
  track + `negro` thumb; on = `verde` track + `negro` thumb. Dark: `noche-capa`
  track, `noche-linea` border, `noche-verde` on. No pill, no circular thumb.
- No grouped white cards; sections are separated by seams, not elevation.

### 7.14 Inputs

- 56 dp high, `hilo` fill, 1 dp `negro` border, 14 dp horizontal padding, JBM 400
  16 sp (data) or Archivo 16 sp (prose).
- Focus: 2 dp `verde-deep`; no glow. Error: 2 dp `egreso-deep` + Archivo 14 sp
  message below. Disabled: 45% opacity + dashed border.
- Dark: `noche-capa-alta` fill, `noche-linea` border, `noche-texto`; focus
  `noche-verde`.
- Placeholder `negro-soft` (dark: `noche-texto-dim`), never green.

### 7.15 Loading and empty states

- Loading: a 2 dp horizontal rule with three `verde-deep` segments that advance
  in 600 ms steps, or a static “Cargando…” label. No circular spinner: circles
  fight the square system. Skip motion when animations are removed.
- Empty: dashed 1 dp frame, 24 dp padding, JBM 700 18 sp headline, Archivo 14 sp
  help, optional secondary action. No illustrations, no emoji.
- Skeleton rows: `hilo-deep` blocks, no shimmer.

---

## 8. Dark mode behaviour

- Name: **Aguayo nocturno**. It is a counterpart, not a tint.
- Default: follow the system when it reports night mode; on API 19–28 the system
  rarely does, so the practical default is **light**. Staff can force Claro /
  Oscuro / Automático in settings; the choice persists.
- Kiosk default: **Claro**, regardless of system, unless staff choose otherwise.
  A fixed kiosk should not flip at sunset; the setting is explicit.
- In dark, the app bar and scanner chrome stay dark except the camera overlay,
  which stays hilo/ink for legibility over the camera image.
- The full-colour logo has a black hexagon: on night it would disappear. Place
  the original lockup on a `hilo` patch (a sewn label, 0 radius, 8 dp padding)
  rather than recolouring the brand. The hexagon mark alone may use a `hilo`
  outline on night.
- Launcher icon is always the light lockup: `hilo` square background, original
  hexagon/wordmark. Launchers on API 19 do not theme icons.
- Dark surfaces never use pure black. Shadows are still forbidden; separation is
  `noche` → `noche-capa` → `noche-capa-alta` plus `noche-linea`.
- Green text is allowed on night at 10.5:1, but the signal rule still applies:
  use it for state and action, not paragraphs.

---

## 9. Logo, icon and imagery

### 9.1 Logo

- Source: `design/landing-logo-2022.svg` (full lockup, 989×240.52),
  downloaded from `https://membresias.hacklab.org.bo/images/landing-logo-2022.svg`.
  SHA-256 `068cce0238d30f5e11fc2ee0df787a20ddfdf185ef5aa004b139da095477af96`.
- Mark: `design/hacklab-mark.svg` (hexagon only, 276×240.52), derived by
  clipping the same artwork. Use for the top bar, empty states and the app icon.
- Full lockup: Setup/About and the launcher icon source; do not stretch, recolour
  or add effects.
- Minimum size: mark 24 dp; full lockup 96 dp wide. Clear space: one hexagon
  cell (8 dp) on all sides.
- On dark: hilo patch, as above.

### 9.2 Launcher icon

API 19 has no adaptive icons. Ship legacy PNGs:

- mdpi 48, hdpi 72, xhdpi 96, xxhdpi 144, xxxhdpi 192.
- `hilo` background; 2 dp `negro` inset frame at 4 dp; hexagon mark centred at
  72% of the icon; original green/ink.
- No rounded square mask; the launcher may mask it, but the artwork is square.
- Optional API 26 adaptive icon later: same foreground, `hilo` background.

### 9.3 Iconography

- 2 dp stroke, square caps, 24 dp grid; 20 dp inside buttons.
- Draw only the icons the app needs: scan frame, box/loan, return arrow, camera
  flip, torch, keypad, gear, check, alert, clock, user, hexagon, chevron.
- No Material filled icons, no rounded icon set, no emoji.
- Every icon has a content description unless it sits beside a text label that
  already names the action.

### 9.4 Item photos

Photos come from the API, not stock. Frame them as evidence: 2 dp ink border,
1 dp dashed inner seam, 0 radius. No duotone, no green overlay, no crop that
hides the object. If there is no photo, use the hexagon placeholder, not a
generic camera glyph.

---

## 10. Accessibility

- WCAG AA: body text ≥4.5:1; large text ≥3:1; essential controls ≥3:1.
  Measured key pairs are in §2.1 and §2.2.
- Touch targets ≥48 dp; primary ≥56 dp; Home panels ≥160 dp.
- Text scales with system font size; no fixed-height text containers; allow
  wrapping. Test at 1.3×.
- TalkBack: visual order = focus order; the item card reads name, code, status,
  location, quantity; the scanner announces “Escáner activo” and the torch state.
- Status uses text + colour; never colour alone.
- Scanner feedback uses tone + vibration + visible flash, not only one channel.
- No audio on Home. No sound or vibration that cannot be muted by device volume.
- Motion respects animator duration scale 0; no flashing above 3 Hz.
- PIN errors are text, not a shake; focus moves to the error message.

---

## 11. Do and don’t

### Do

- Keep the three-material palette and the green signal rare.
- Keep radius 0, 1–2 dp borders and dashed seams.
- Use JetBrains Mono for titles, labels and data; Archivo for prose.
- Use the hexagon for state, steps and the logo, not as a bullet on every row.
- Use the selvedge at section edges, not as a background pattern.
- Invert pressed states (solid ↔ outline) within 120–200 ms.
- Keep the scanner overlay hilo/ink even in dark mode.
- Put the original logo on a hilo patch in dark mode.

### Don’t

- Don’t add shadows, elevation, glow, blur, glass or gradients.
- Don’t round corners or use pill-shaped chips, switches or buttons.
- Don’t put phosphor green as small text on hilo; use `verde-deep`.
- Don’t use green as a decorative section background or for long text.
- Don’t use the source’s retired dark panel (`#0A0A0A`, green glow).
- Don’t use default Material purple/teal, circular ripples or circular spinners.
- Don’t import marketing sections, prices, plans, photos or the certificate.
- Don’t mix mono and Archivo inside one line, and don’t set body copy in caps.
- Don’t use all-caps for Spanish prose; it loses accents and reads as shouting.

---

## 12. Android implementation notes

These are constraints for the later build, not code.

- **Fonts:** copy the bundled `design/fonts/*.ttf` into the app’s Android asset
  directory at build time; load with `Typeface.createFromAsset`. Android’s
  resource-font mechanism requires API 26 and must not be the only path. Keep the
  OFL licence files with the assets.
- **Colours:** light colour resources for Modo hilo; a `night` resource set for
  Aguayo nocturno. The `night` qualifier works on API 19; system night mode is
  rare there, so the app’s explicit setting drives most cases.
- **Styles:** light and `night` style resources; set the window background to
  hilo/night; no `elevation`; no `stateListAnimator` on skinned Material views.
- **Dashed borders:** shape drawables support `dashWidth`/`dashGap`; use 6 dp/4 dp
  at 1 dp stroke. For the hexagon, use a `VectorDrawable` via AppCompat or a
  custom `Path`; do not ship nine-patch assets for every density.
- **Ripple:** replace circular ripples with rectangular pressed selectors
  (`hilo-deep`/`noche-capa-alta`); the textile has no round splashes.
- **Selvedge:** draw with a tiled 45° bitmap or a custom `Drawable`; 8 dp high.
  Do not bake it into content backgrounds.
- **Type:** `textSize` in sp; `lineSpacingMultiplier` 1.55 for body; letter
  spacing only on labels/buttons (0.08–0.09 em).
- **Camera overlay:** use hilo/ink regardless of theme; do not apply night colours
  over the preview.
- **Launcher:** PNG mipmaps at the five densities; no adaptive icon required for
  API 19. Add an adaptive icon only if it does not raise the floor.
- **Kiosk:** keep 24 dp inner padding when immersive; the system bars are hidden
  but content still needs a bezel margin.

---

## 13. Provenance and assets

| Asset | Path | Origin |
|---|---|---|
| Full logo | `design/landing-logo-2022.svg` | user-supplied URL, SHA-256 above |
| Hexagon mark | `design/hacklab-mark.svg` | derived from the full logo, clipped viewBox |
| JetBrains Mono 400/500/700/800 | `design/fonts/JetBrainsMono-*.ttf` | Google Fonts, OFL |
| Archivo 400/500/700/800/900 | `design/fonts/Archivo-*.ttf` | Google Fonts, OFL |
| Licences | `design/fonts/OFL-*.txt` | SIL Open Font License |

Source design: `/home/looper/GitHub/hacklab-membresias/DESIGN.md` and its
design metadata, commit `43a553d` (2026-11-24). The source’s light
mode is imported faithfully; **Aguayo nocturno** is new work for r00thouse and
is not the retired dark panel.

The logo is the Hacklab’s own mark, supplied by the user for this app. Do not
reuse it for unrelated projects.
