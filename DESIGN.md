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

<!-- impeccable:design-map -->
Name: r00thouse — El Aguayo
Colors: hilo #f1e9d8, hilo-deep #e6d9ba, hilo-line #d8c9a3, negro #1f1f1f, negro-soft #4a463c, verde #17ef00, verde-deep #0b7700, egreso #ff5a5a, egreso-deep #a82a22, pendiente #ffaa00, pendiente-deep #8a5a00, noche #1f1f1f (+7 more in the frontmatter)
Fonts: JetBrains Mono (display, headline, title, label, data); Archivo (body)
Spacing: xs 4dp, sm 8dp, md 12dp, base 16dp, lg 24dp, xl 32dp, xxl 48dp, xxxl 72dp
Radius: all 0dp
North Star: “El Aguayo — el colectivo tejido”.
Don't:
- Don’t add shadows, elevation, glow, blur, glass or gradients.
- Don’t round corners or use pill-shaped chips, switches or buttons.
- Don’t put phosphor green as small text on hilo; use `verde-deep`.
- Don’t use green as a decorative section background or for long text.
- Don’t use the source’s retired dark panel (`#0A0A0A`, green glow).
- Don’t use default Material purple/teal, circular ripples or circular spinners.
- Don’t import marketing sections, prices, plans, photos or the certificate.
- Don’t mix mono and Archivo inside one line, and don’t set body copy in caps.
- Don’t use all-caps for Spanish prose; it loses accents and reads as shouting.
Do:
- Keep the three-material palette and the green signal rare.
- Keep radius 0, 1–2 dp borders and dashed seams.
- Use JetBrains Mono for titles, labels and data; Archivo for prose.
- Use the hexagon for state, steps and the logo, not as a bullet on every row.
- Use the selvedge at section edges, not as a background pattern.
- Invert pressed states (solid ↔ outline) within 120–200 ms.
- Keep the scanner overlay hilo/ink even in dark mode.
- Put the original logo on a hilo patch in dark mode.
Map: design/fonts/
Map: SPEC.md
Map: design/landing-logo-2022.svg
Map: design/hacklab-mark.svg
Full: .impeccable/design-full.md (read a section when you need its detail)
