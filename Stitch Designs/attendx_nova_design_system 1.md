---
name: "AttendX Nova — Design System"
description: "Shared visual design system for AttendX Nova, a native Android class representative attendance manager with atmospheric dark-purple, light-orchid, and pitch-black AMOLED glassmorphism."
---

## Overview

AttendX Nova is a native Android class representative attendance manager ("Pro CR Suite") adapted faithfully from the AttendX Nova web application. It balances high-frequency, thumb-friendly attendance marking with an expressive, atmospheric **Glassmorphism** aesthetic.

- **Brand Personality:** Confident, fast, and futuristic—built for student leaders who manage live rosters, period timetables, and attendance analytics on the move.
- **Visual Modes (Source of Truth):**
  - **Dark Mode (Default):** Deep cosmic purple and near-black backgrounds (`#170D30` to `#2E1065` atmospheric gradients) with translucent dark glass cards, fine low-contrast violet-tinted borders, subtle starlight ambient particles, white headings, and muted lavender secondary text.
  - **Light Mode:** Vibrant orchid-to-magenta-to-lavender atmospheric gradient backdrop (`#A855F7` → `#EC4899` → `#F5D0FE`) paired with crisp frosted white translucent glass cards (`#FFFFFF` / `#FDF7FF`), dark plum typography (`#1F1538`), and high-contrast violet/magenta active states.
  - **AMOLED Mode:** True `#000000` pitch-black background optimized for OLED displays, ultra-dark translucent surfaces (`#0A0814`), restrained aurora-violet border glow (`#2D2250`), and crisp high-contrast white/lavender text.
- **Android Native Adaptation:** Mobile-first vertical layouts (`390px` base width) with explicit Android status bar (`28px` top inset) and gesture navigation bar (`20px` bottom inset), minimum `48px` touch targets, and a persistent floating glass navigation dock. Desktop hover states are never required; interactions rely on tap ripple, pressed scale, focused rings, and tactile haptics.

## Colors

The color system preserves AttendX Nova's electric violet (`#7C3AED` / `#8B5CF6`) and neon magenta (`#EC4899`) brand accents alongside mode-specific semantic surface/text roles, pitch-black AMOLED tokens, and fixed attendance status colors.

- **Attendance Status Colors (Mode-Agnostic):** Always paired with an icon or text label—never rely on color alone:
  - **Present (`present`):** Emerald Green `#22C55E`
  - **Absent (`absent`):** Crimson Red `#EF4444`
  - **On Duty (`on-duty`):** Azure Blue `#3B82F6`
  - **Leave (`leave`):** Amber Yellow `#F59E0B`
  - **Other (`other`):** Slate Gray `#64748B`
- **Feedback & Brand Accents:** `success` (`#10B981`), `warning` (`#F97316`), `brand-violet` (`#8B5CF6`), and `brand-magenta` (`#EC4899`) power active segmented controls, sliders, overdue badges, and high-emphasis gradient CTAs.
- **AMOLED Overrides:** Use `amoled-background` (`#000000`), `amoled-surface` (`#0A0814`), `amoled-surface-high` (`#141026`), and `amoled-outline` (`#2D2250`) when the user selects AMOLED mode.

```yaml
colors:
  brand-violet: "#8B5CF6"
  brand-magenta: "#EC4899"
  present: "#22C55E"
  absent: "#EF4444"
  on-duty: "#3B82F6"
  leave: "#F59E0B"
  other: "#64748B"
  success: "#10B981"
  warning: "#F97316"
  amoled-background: "#000000"
  amoled-surface: "#0A0814"
  amoled-surface-high: "#141026"
  amoled-outline: "#2D2250"
  light:
    primary: "#630ED4"
    on-primary: "#FFFFFF"
    primary-container: "#7C3AED"
    on-primary-container: "#EDE0FF"
    secondary: "#B4136D"
    on-secondary: "#FFFFFF"
    secondary-container: "#FD56A7"
    on-secondary-container: "#600037"
    tertiary: "#004BA4"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#0062D2"
    on-tertiary-container: "#DCE5FF"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#FDF7FF"
    on-background: "#1F1538"
    surface: "#FDF7FF"
    surface-dim: "#E1D3FF"
    surface-bright: "#FDF7FF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F8F1FF"
    surface-container: "#F3EAFF"
    surface-container-high: "#EEE4FF"
    surface-container-highest: "#E9DDFF"
    on-surface: "#1F1538"
    surface-variant: "#E9DEF4"
    on-surface-variant: "#4A4455"
    outline: "#7B7487"
    outline-variant: "#CCC3D8"
    inverse-surface: "#342A4F"
    inverse-on-surface: "#F6EEFF"
    inverse-primary: "#D2BBFF"
    shadow: "#000000"
    scrim: "#000000"
  dark:
    primary: "#D2BBFF"
    on-primary: "#3F008E"
    primary-container: "#7C3AED"
    on-primary-container: "#EDE0FF"
    secondary: "#FFB0CD"
    on-secondary: "#640039"
    secondary-container: "#AA0266"
    on-secondary-container: "#FFBAD3"
    tertiary: "#ADC6FF"
    on-tertiary: "#002E6A"
    tertiary-container: "#0062D2"
    on-tertiary-container: "#DCE5FF"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#170D30"
    on-background: "#E9DDFF"
    surface: "#170D30"
    surface-dim: "#170D30"
    surface-bright: "#3D3358"
    surface-container-lowest: "#11072A"
    surface-container-low: "#1F1538"
    surface-container: "#23193D"
    surface-container-high: "#2E2448"
    surface-container-highest: "#392F53"
    on-surface: "#E9DDFF"
    surface-variant: "#4A4455"
    on-surface-variant: "#CCC3D8"
    outline: "#958DA1"
    outline-variant: "#4A4455"
    inverse-surface: "#E9DDFF"
    inverse-on-surface: "#342A4F"
    inverse-primary: "#732EE4"
    shadow: "#000000"
    scrim: "#000000"
```

## Typography

A crisp geometric/neo-grotesque pairing keeps dense student rosters, settings lists, and analytics readable on mobile screens while giving headings distinct character. **Alata** anchors display and screen titles, **Instrument Sans** handles all UI body, settings descriptions, and action labels, and **Source Code Pro** formats roll numbers, percentages, timestamps, and `.atbx` backup filenames.

Icons use **Material Symbols Outlined** (`20px` inside compact badges/list rows, `24px` in navigation docks and headers) with clean outline strokes.

```yaml
typography:
  display-lg:
    fontFamily: "Alata"
    fontSize: 36px
    fontWeight: 400
    lineHeight: 42px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Alata"
    fontSize: 28px
    fontWeight: 400
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Alata"
    fontSize: 24px
    fontWeight: 400
    lineHeight: 30px
    letterSpacing: -0.2px
  headline-md:
    fontFamily: "Alata"
    fontSize: 20px
    fontWeight: 400
    lineHeight: 26px
    letterSpacing: 0px
  title-md:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 600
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
    fontWeight: 400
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
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0px
```

## Layout & Spacing

AttendX Nova uses a **Mobile-First Fluid Vertical Grid** (`390px` reference viewport) built on a `4px` micro-step and `8px` primary rhythm.

- **Android System Insets:** Reserve `28px` at the top for the Android status bar and `20px` at the bottom for the gesture navigation pill, plus `88px` bottom scroll clearance when the persistent floating navigation dock is visible.
- **Touch Targets:** Every interactive row, segmented option, status chip, and icon button must have at least a `48px` minimum touch target height/width.
- **Responsive Reflow:** On tablet (`>= 768px`) and desktop (`>= 1024px`), settings and roster lists expand into a 2-column grid with a `72px` collapsed or `240px` expanded left rail matching the web app.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 16px
```

## Elevation & Depth

Hierarchy is expressed through **Translucent Glassmorphism**, subtle border luminance, and restrained purple glow rather than heavy drop shadows:

- **Glass Cards (Dark & AMOLED):** Semi-transparent surface (`rgba(23, 13, 48, 0.62)` in Dark; `rgba(10, 8, 20, 0.85)` in AMOLED) with `backdrop-filter: blur(16px)` and a crisp `1px` low-contrast border (`rgba(255, 255, 255, 0.10)`).
- **Glass Cards (Light):** Frosted white surface (`rgba(255, 255, 255, 0.72)`) with `backdrop-filter: blur(16px)` and a `1px` luminous border (`rgba(255, 255, 255, 0.55)`).
- **Floating Navigation Dock & Bottom Sheets:** Elevated glass surface (`blur(24px)`) with a soft violet ambient shadow (`0 12px 32px -8px rgba(124, 58, 237, 0.35)`).
- **State Indicators:**
  - **Focused:** `2px` solid outer ring in `primary` (`#D2BBFF` dark / `#630ED4` light) with `2px` offset.
  - **Selected:** Gradient fill (`#8B5CF6` → `#EC4899`) or tinted primary container with crisp high-contrast label and checkmark/dot indicator.
  - **Pressed:** `scale(0.97)` tactile compression with radial tap ripple.
  - **Disabled:** `40%` opacity with non-interactive pointer state.

## Shapes

Generous, friendly corner radii soften dense academic data and align with modern Android Material 3 proportions.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 16px
  lg: 20px
  xl: 24px
  full: 9999px
```

- **Buttons & Segmented Controls:** Squircle geometry (`corner-shape: squircle`) with `20px` (`lg`) radius for standard action buttons, secondary/destructive buttons, and `48px` icon buttons, and `16px` (`md`) for compact segmented pills and filter buttons; `9999px` (`full`) remains reserved for switches, status badges, and floating navigation dock pills.
- **Glass Cards & List Rows:** `16px` (`md`) for standalone cards and stacked setting rows.
- **Bottom Sheets & Modals:** `24px` (`xl`) top corners on mobile bottom sheets with a centered `36px × 4px` drag handle pill.

## Motion & Micro-interaction

Motion is fluid, responsive, and strictly respects Android's reduced-motion accessibility settings (`prefers-reduced-motion: reduce`). Only `transform` and `opacity` are animated.

- **Tactile Feedback:** Buttons and attendance status chips compress slightly (`scale(0.97)`) on press with a `100ms` ripple.
- **Glass Card Entrances:** Cards stagger in with a gentle `12px` upward translation and opacity fade (`240ms`).
- **Bottom Sheets & Drawers:** Slide up smoothly with an emphasized decelerating curve (`300ms`).
- **Skeleton Shimmer & Counters:** Loading states use a diagonal violet-tinted shimmer (`1400ms` loop); attendance percentages and progress bars animate smoothly on data load.
- **Error Shake & Success Feedback:** Invalid actions trigger a horizontal `4px` micro-shake (`320ms`); saved attendance or mode switches show a crisp top-center toast pill (`200ms`).
- **Reduced Motion Alternative:** When `prefers-reduced-motion: reduce` is active (or Animation Mode is set to `Off`), disable floating ambient particles, card translations, shimmer sweeps, and error shakes—replacing them with instant `120ms` opacity crossfades and static status indicators.

```yaml
motion:
  state-change:
    duration: 100ms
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
  sheet-slide:
    duration: 300ms
    delay: 0ms
    timingFunction: cubic-bezier(0.05, 0.7, 0.1, 1)
  error-shake:
    duration: 320ms
    delay: 0ms
    timingFunction: cubic-bezier(0.36, 0.07, 0.19, 0.97)
  shimmer:
    duration: 1400ms
    delay: 0ms
    timingFunction: ease-in-out
```

## Voice & Content Strategy

- **Tone of Voice:** Direct, encouraging, and concise. Speak like a reliable co-pilot for a busy class representative—clear labels, zero fluff.
  - *Example:* "5 students marked absent today" instead of "There are currently 5 students who have been recorded as absent for today's sessions."
- **Capitalisation:** Title Case for screen headers, navigation items, and primary action buttons (`Mark Attendance`, `Backup Data`, `End Semester`); Sentence case for helper subtitles, descriptions, and empty/error messages (`Update your 4-digit login PIN`, `No backups recorded yet.`).
- **Terminology:** Use **Present**, **Absent**, **On Duty**, **Leave**, and **Other** consistently (never mix "Excused" or "OD" without full context). Use **Period** for class slots and **Semester** for term archives.
- **Action Labels:** Use specific verb-object phrases (`Download Backup`, `Select Backup File`, `Snooze 24h`, `Log Out`) rather than generic "OK" or "Submit".
- **Empty, Loading, & Error States:**
  - *Empty:* State what is missing clearly (`No backups recorded yet.`) with a single primary next action.
  - *Loading:* Show glass skeleton placeholders matching the exact card geometry.
  - *Error:* State what failed and offer an immediate retry action (`Couldn't sync attendance. Tap to retry.`).
- **Numbers & Dates:** Use `Source Code Pro` for roll numbers, counts, and percentages (`78%`, `30 Students`), `dd MMM yyyy` for dates (`24 Dec 2026`), and compact relative times (`3h ago`, `5m`, `24h`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Loading** → `@components/loading.html` — `loading-linear`, `loading-linear-2`, `loading-circular`, `loading-circular-2`, `loading-meter`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
