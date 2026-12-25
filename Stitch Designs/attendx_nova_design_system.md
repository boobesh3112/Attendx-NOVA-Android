---
name: "AttendX Nova"
description: "Mobile-first native Android attendance-management design system for college class representatives, featuring frosted plum glassmorphism, deep AMOLED-ready dark surfaces, light mode support, and electric purple accents."
---

## Overview

**AttendX Nova** is a native Android application adapted faithfully from the ClassRep Attendance Manager web app for college class representatives. The interface balances high-speed daily utility—marking attendance, checking holiday schedules, and reviewing class reports—with a calm, atmospheric frosted-glass aesthetic.

- **Design Style:** Glassmorphism layered over a deep violet-plum animated gradient atmosphere (or soft lavender mist in light mode), with translucent cards, subtle luminous borders, soft depth shadows, and restrained purple glow.
- **Target Audience:** College class representatives managing daily roll calls, course schedules, and attendance compliance on mobile.
- **Emotional Response:** Focused, reliable, and effortlessly modern—primary actions (like high-contrast white or solid purple CTAs) stand out crisply from decorative atmospheric glow.
- **Theme Polarity:** Supports both **Deep AMOLED Dark** (default, matching the reference web app) and **Light** themes, with purple as the primary accent and selectable user accents (blue, green, orange, pink, teal) in Settings.

## Colors

The palette anchors on **Electric Violet** (`#7C3AED` / `#8D4FFF`) paired with deep plum-obsidian surfaces in dark mode and soft lavender-tinted whites in light mode. Status hues are strictly semantic: green for online/present, teal for API/synced states, amber/orange for late/warning, and rose/crimson for absent/holidays.

- **Primary:** Electric Violet (`#630ED4` light, `#D2BBFF` dark) with `#7C3AED` primary container for active navigation pills and highlights.
- **Glass Surfaces:** Translucent plum layers (`#1A0D2E` / `#24143D` in dark mode, `#FFFFFF` / `#F3EBFA` in light mode) with subtle 1px borders (`outline-variant`).
- **Settings Accents:** Purple (default), Blue, Green, Orange, Pink, and Teal tokens allow theme personalization in Settings without breaking semantic contrast.

```yaml
colors:
  accent-purple: "#8B5CF6"
  accent-blue: "#3B82F6"
  accent-green: "#22C55E"
  accent-orange: "#F97316"
  accent-pink: "#EC4899"
  accent-teal: "#14B8A6"
  success: "#22C55E"
  on-success: "#052E16"
  warning: "#F59E0B"
  on-warning: "#451A03"
  info: "#38BDF8"
  on-info: "#082F49"
  holiday: "#F43F5E"
  on-holiday: "#1E1E1E"
  light:
    primary: "#630ED4"
    on-primary: "#FFFFFF"
    primary-container: "#7C3AED"
    on-primary-container: "#EDE0FF"
    secondary: "#6A4FA0"
    on-secondary: "#FFFFFF"
    secondary-container: "#EADDFF"
    on-secondary-container: "#3B1E6F"
    tertiary: "#0D9488"
    on-tertiary: "#1D1D1D"
    tertiary-container: "#CCFBF1"
    on-tertiary-container: "#115E59"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F7F2FC"
    on-background: "#1D1A24"
    surface: "#FEF7FF"
    surface-dim: "#DFD7E6"
    surface-bright: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F9F1FF"
    surface-container: "#F3EBFA"
    surface-container-high: "#EDE5F4"
    surface-container-highest: "#E8DFEE"
    on-surface: "#1D1A24"
    surface-variant: "#E9DEF4"
    on-surface-variant: "#4A4455"
    outline: "#7B7487"
    outline-variant: "#CCC3D8"
    inverse-surface: "#332F39"
    inverse-on-surface: "#F6EEFC"
    inverse-primary: "#D2BBFF"
  dark:
    primary: "#D2BBFF"
    on-primary: "#25005A"
    primary-container: "#7C3AED"
    on-primary-container: "#F7EDFF"
    secondary: "#D2BBFF"
    on-secondary: "#3B1E6F"
    secondary-container: "#3B1E6F"
    on-secondary-container: "#EADDFF"
    tertiary: "#2DD4BF"
    on-tertiary: "#042F2E"
    tertiary-container: "#115E59"
    on-tertiary-container: "#CCFBF1"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#0B0612"
    on-background: "#F5F0FF"
    surface: "#12091E"
    surface-dim: "#09050F"
    surface-bright: "#2A1845"
    surface-container-lowest: "#09050F"
    surface-container-low: "#180D29"
    surface-container: "#211236"
    surface-container-high: "#2C1947"
    surface-container-highest: "#382257"
    on-surface: "#F5F0FF"
    surface-variant: "#33204D"
    on-surface-variant: "#CBC0DE"
    outline: "#958DA1"
    outline-variant: "#4A3569"
    inverse-surface: "#FFFFFF"
    inverse-on-surface: "#5A00C6"
    inverse-primary: "#630ED4"
```

## Typography

**Plus Jakarta Sans** anchors headlines, screen titles, and greetings with crisp geometric authority, paired with **Instrument Sans** for compact, legible body copy and **Source Code Pro** for course codes (`AIDS 102`), roll numbers, and attendance percentages (`tabular-nums`).

```yaml
typography:
  display-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 42px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.35px
  headline-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 20px
    fontWeight: 700
    lineHeight: 26px
    letterSpacing: -0.2px
  title-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: -0.1px
  title-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Instrument Sans"
    fontSize: 15px
    fontWeight: 500
    lineHeight: 22px
    letterSpacing: 0px
  body-md:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0.1px
  label-sm:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 14px
    letterSpacing: 0.4px
  mono-md:
    fontFamily: "Source Code Pro"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "Source Code Pro"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.2px
```

## Layout & Spacing

Designed for **Android edge-to-edge mobile layouts** (`390px` viewport), respecting top status bar insets (`24px`–`44px`), bottom gesture navigation clearance (`88px`–`96px` for floating translucent bottom nav), and generous `48px` minimum touch targets on all interactive controls. Uses a single-column fluid stack with `16px` horizontal page margins and a `4px` base spacing grid.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 20px
  section: 24px
  page-margin: 16px
```

## Elevation & Depth

Hierarchy relies on **layered translucent glass surfaces** (`backdrop-blur-xl`), subtle `1px` borders (`outline-variant` at low opacity), and restrained purple-tinted ambient shadows. Avoid heavy opaque drop shadows or unrestrained neon blobs that compete with primary text.

- **Background Layer:** Deep AMOLED-plum radial gradient (`#0B0612` to `#2A124C`) in dark mode; soft lavender-white (`#F7F2FC`) in light mode.
- **Card Layer:** Frosted glass (`surface-container` with `backdrop-blur-xl` and `1px` `outline-variant/40` border).
- **Floating Navigation & CTAs:** Elevated `surface-container-high` pill bar with `backdrop-blur-2xl` and soft purple glow (`shadow-lg shadow-primary-container/20`). Primary CTAs use crisp `inverse-surface` (white with purple text) or solid `primary-container` (`#7C3AED`) for unmistakable legibility.

## Shapes

Generous, friendly rounded corners matching the web app's glass cards and pill badges. Nested inner cards step down by `4px`–`8px` relative to their parent container.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 16px
  lg: 20px
  xl: 24px
  2xl: 28px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, tactile, and respects `prefers-reduced-motion`. Interactive state changes (attendance toggles, chip selections) snap within `120ms`, while bottom sheets and screen transitions decelerate smoothly over `240ms`. Ambient background gradients drift subtly without distracting from data.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 240ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 160ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone:** Clear, concise, and campus-practical—built for a busy class representative between lectures.
- **Capitalisation:** Sentence case for body copy and labels; Title Case for screen titles, course names, and primary CTAs (`Save Attendance`, `View Calendar`, `Export Report`).
- **Numbers & Codes:** All percentages (`87.4%`), roll numbers (`23AI001`), and timestamps (`01:49 PM`) use `tabular-nums` for vertical alignment.
- **States:** Empty states, skeleton loaders, and holiday banners explain what happened and offer one clear next step (e.g., `Classes resume on next working day` + `View Calendar`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Skeleton** → `@components/skeleton.html` — `skeleton-text`, `skeleton-card`
