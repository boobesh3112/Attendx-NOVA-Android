# AttendX Nova — Android

Native Kotlin + Jetpack Compose + Material 3 attendance manager for college class representatives.

## Implemented Features
- **Launch Intro & 7-Stage Onboarding Wizard**: Animated AttendX Nova emblem intro (skippable, honors reduced motion), 7-stage numbered setup stepper (`Welcome` with Terms/Privacy consent & inline modal readers + opt-in **Load Sample Class**, `Academic`, `Security` honestly marked local-only, `Timetable` with selectable `08:40–16:40` 8-period Mon–Sat template, `Preferences` with theme/accent/motion/feedback/threshold, `Review` with Edit jump links, and `Done` with animated checkmark ring & replay).
- **Home Dashboard**: Glassmorphic dark/AMOLED/light dashboard with greeting, live ticking clock status card, clickable Local-Only storage & connectivity dialog, Current Class Details bottom sheet (with faculty Call/Message intents and Mark Period CTA), Today's Schedule card, 2x2 KPIs with 30-Day target progress bar, Weekly vs Monthly split cards, Monthly Timeline card, honest Local Security Readiness card, logging streak, distribution donut chart, quick actions, low-attendance alerts, recent activity, notifications, and edit profile modal.
- **Mark Attendance**: Date + period selector, draft & lock/unlock workflow, live counts (`Present`, `Absent`, `On Duty`, `Marked`), bulk mark with overwrite confirmation, search, sort & status filters, quick export, and 5-status tactile buttons (`P`, `A`, `OD`, `L`, `O`).
- **Students Directory**: Search, status/favorite filters, sort chip, add/edit form with validation & duplicate roll-number checks, profile modal sheet (`Details | QR Code | Barcode`), attendance breakdown, delete confirmation, and real Call/Email Android intents.
- **Timetable & Faculty**: Mon–Sat day selector, live active-period highlight & break chips, overlap-validated add/edit period dialog, and full Faculty Directory with subjects, favorites, status filters, and Call/Email intents.
- **Analytics, Calendar & Holidays**: Time-filtered KPIs, custom Compose Canvas trend line, weekday breakdown bars, radar chart, faculty distribution, monthly heatmap, top performers, low-attendance alerts, month attendance calendar, and editable 2026 Tamil Nadu reference holiday calendar with undo snackbar.
- **Export Center & Backup/Restore**: Real **PDF**, **CSV** (formula-injection safe for `=`, `+`, `-`, `@`, `\t`, `\r`), **Markdown**, **JSON**, and **TXT** report generation with live preview, clipboard copy, and Android Share Sheet (`FileProvider`), plus validated portable JSON backup & atomic restore (`BackupCodec`).
- **Appearance & Settings**: Dark, Light, and AMOLED themes, 6 selectable accent colors, High/Balanced/Off animation levels (honoring OS reduced-motion), feedback toggles, low-attendance threshold slider, and end-semester session reset.

## Architecture & Persistence
- Package / Application ID: `com.attendx.nova`
- SDK: `minSdk 26`, `compileSdk 36`, `targetSdk 36`
- Offline-first local persistence in `AttendXRepository` (`attendx_nova_v2`) backed by pure-JVM `BackupCodec` (strict schema validation, >5 MB limit, ID/session deduplication, atomic `.commit()` restore, and idempotent non-destructive migration from legacy `attendx_native`).
- Android Auto Backup & device-transfer rules (`res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`) are scoped strictly to `attendx_nova_v2.xml` (excluding legacy `attendx_native.xml`).
- `FileProvider` (`res/xml/file_paths.xml`) exposes only `cache/exports/`.
- Custom fonts bundled locally in `app/src/main/res/font/` (`Plus Jakarta Sans`, `Instrument Sans`, `Source Code Pro`).
- Adaptive launcher icons from the repository's `Icons/Dark/android/res/` assets with generated circular `ic_launcher_round.png`.

## Not Yet Implemented / Deferred & Release Notes
- Cloud backend sync & multi-device authentication (deferred; no backend is bound).
- Device biometrics / PIN / pattern lock screens (deferred until security authority and key policy are finalized).
- XLSX and PNG chart export (PDF, CSV, Markdown, JSON, and TXT are implemented).
- AI companion / Live2D characters (deferred).
- **Release Signing:** In the AI Studio container, `app/build.gradle.kts` keeps `release` wired to `debugConfig` due to platform build-config rules. Configure external release signing (keystore outside Git) before publishing any release artifact.
- **Verification Scope:** Compilation and JVM unit tests (`AttendXCoreTest`, `BackupCodecAndExportTest`) pass locally; Android emulator / physical-device runtime verification and screenshots require an emulator or device outside this container.
