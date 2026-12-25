# AttendX Nova — Android

Native Kotlin + Jetpack Compose + Material 3 attendance manager for college class representatives.

## Implemented Features
- **Launch Intro & Onboarding Wizard**: Animated AttendX Nova emblem intro (skippable, honors reduced motion), 3-step class setup wizard, and opt-in **Load Sample Class** preview.
- **Home Dashboard**: Glassmorphic dark/AMOLED/light dashboard with greeting, current class live progress / holiday banner, today's summary KPIs, logging streak, distribution donut chart, quick actions, low-attendance alerts, recent activity, notifications, and edit profile modal.
- **Mark Attendance**: Date switcher, draft & lock/unlock workflow, live counts (Present, Absent, On Duty, Marked), bulk mark with overwrite confirmation, search & status filters, and 5-status tactile buttons (`P`, `A`, `OD`, `L`, `O`).
- **Students Directory**: Search, status/favorite filters, add/edit form with validation & duplicate roll-number checks, attendance breakdown, delete confirmation, and real Call/Email Android intents.
- **Timetable & Faculty**: Mon–Sat day selector, live active-period highlight & break chips, overlap-validated add/edit period dialog, and full Faculty Directory with subjects, favorites, status filters, and Call/Email intents.
- **Analytics, Calendar & Holidays**: Time-filtered KPIs, custom Compose Canvas trend line, weekday breakdown bars, radar chart, top performers, low-attendance alerts, month attendance calendar, and editable 2026 Tamil Nadu reference holiday calendar with undo snackbar.
- **Export Center & Backup/Restore**: Real **PDF**, **CSV** (formula-injection safe), **Markdown**, **JSON**, and **TXT** report generation with live preview, clipboard copy, and Android Share Sheet (`FileProvider`), plus validated portable JSON backup & restore.
- **Appearance & Settings**: Dark, Light, and AMOLED themes, 6 selectable accent colors, High/Balanced/Off animation levels, feedback toggles, low-attendance threshold slider, and end-semester session reset.

## Architecture & Persistence
- Package / Application ID: `com.attendx.nova`
- SDK: `minSdk 26`, `compileSdk 36`, `targetSdk 36`
- Offline-first local persistence in `AttendXRepository` (`attendx_nova_v2`), with automatic, idempotent, non-destructive migration from the original starter `attendx_native` preferences.
- Custom fonts bundled locally in `app/src/main/res/font/` (`Plus Jakarta Sans`, `Instrument Sans`, `Source Code Pro`).
- Adaptive launcher icons from the repository's `Icons/Dark/android/res/` assets with generated circular `ic_launcher_round.png`.

## Not Yet Implemented / Deferred
- Cloud backend sync & multi-device authentication (marked OPEN in PRD/TRD; no external backend is bound).
- Device biometrics / PIN / pattern lock screens (deferred until security authority and key policy are finalized).
- XLSX and PNG chart export (PDF, CSV, Markdown, JSON, and TXT are fully implemented).
- AI companion / Live2D characters (deferred).
