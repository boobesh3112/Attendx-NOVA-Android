# AttendX Nova — Android

Native Kotlin + Jetpack Compose + Material 3 attendance manager for college class representatives.

## Implemented Features
- **Launch Intro & 7-Stage Onboarding Wizard**: Animated AttendX Nova emblem intro (skippable, honors reduced motion), 7-stage numbered setup stepper (`Welcome` with Terms/Privacy consent & inline modal readers + opt-in **Load Sample Class**, `Academic`, `Security` honestly marked local-only, `Timetable` with selectable `08:40–16:40` 8-period Mon–Sat template, `Preferences` with theme/accent/motion/feedback/threshold, `Review` with Edit jump links, and `Done` with animated checkmark ring & replay).
- **Home Dashboard**: Glassmorphic dark/AMOLED/light dashboard with greeting, live ticking clock status card, clickable Local-Only storage & connectivity dialog, Current Class Details bottom sheet (with faculty Call/Message intents and Mark Period CTA), Today's Schedule card, 2x2 KPIs with 30-Day target progress bar, Weekly vs Monthly split cards, Monthly Timeline card, honest Local Security Readiness card, logging streak, distribution donut chart, quick actions, low-attendance alerts, recent activity, notifications, and edit profile modal.
- **Mark Attendance**: Date + period selector, draft & lock/unlock workflow, live counts (`Present`, `Absent`, `On Duty`, `Marked`), bulk mark with overwrite confirmation, search, sort & status filters, quick export, and 5-status tactile buttons (`P`, `A`, `OD`, `L`, `O`).
- **Students Directory**: Search, status/favorite filters, sort chip, add/edit form with validation & duplicate roll-number checks, profile modal sheet (`Details | QR Code | Barcode` with real **ZXing** ISO/IEC 18004 QR Code + Code 128 barcode using minimal non-PII payloads), attendance breakdown, delete confirmation, and real Call/Email Android intents.
- **Timetable & Faculty**: Mon–Sat day selector, live active-period highlight & break chips, overlap-validated add/edit period dialog, and full Faculty Directory with subjects, favorites, status filters, and Call/Email intents.
- **Analytics, Calendar & Holidays**: Time-filtered KPIs, custom Compose Canvas trend line, weekday breakdown bars, radar chart, faculty distribution, monthly heatmap, top performers, low-attendance alerts, month attendance calendar (aligned with `AttendanceAnalytics.computeDaySeries` for multi-period dates), and editable 2026 Tamil Nadu reference holiday calendar with undo snackbar.
- **Export Center & Backup/Restore**: Real **PDF**, **CSV** (formula-injection safe for `=`, `+`, `-`, `@`, `\t`, `\r`), **Markdown**, **JSON**, and **TXT** report generation with live preview, clipboard copy, and Android Share Sheet (`FileProvider`), plus validated portable JSON backup & atomic restore (`BackupCodec`).
- **Appearance & Settings**: Dark, Light, and AMOLED themes, 6 selectable accent colors, High/Balanced/Off animation levels (honoring OS reduced-motion), feedback toggles, low-attendance threshold slider, and end-semester session reset.

## Architecture & Persistence
- Package / Application ID: `com.attendx.nova`
- SDK: `minSdk 26`, `compileSdk 36`, `targetSdk 36`, Gradle Wrapper `9.3.1` (`gradle/wrapper/gradle-wrapper.jar` + `validateDistributionUrl=true`)
- Offline-first local persistence in `AttendXRepository` (`attendx_nova_v2`) backed by pure-JVM `BackupCodec` (strict schema validation, >5 MB limit, ID/session deduplication, atomic `.commit()` restore, and atomic/corrupt-guarded non-destructive migration from legacy `attendx_native`).
- Real scannable student codes in `StudentCodeEncoder` powered by `com.google.zxing:core:3.5.3` (QR: UTF-8, ECC-M, 4-module quiet zone; Code 128: printable ASCII, 10-module quiet zone).
- Android Auto Backup & device-transfer rules (`res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`) are scoped strictly to `attendx_nova_v2.xml` (excluding legacy `attendx_native.xml`).
- `FileProvider` (`res/xml/file_paths.xml`) exposes only `cache/exports/`.
- Custom fonts bundled locally in `app/src/main/res/font/` (`Plus Jakarta Sans`, `Instrument Sans`, `Source Code Pro`).
- Adaptive launcher icons from the repository's `Icons/Dark/android/res/` assets with generated circular `ic_launcher_round.png`.

## Not Yet Implemented / Deferred & Release Notes
- Cloud backend sync & multi-device authentication (deferred; no backend is bound).
- Device biometrics / PIN / pattern lock screens (deferred until security authority and key policy are finalized).
- XLSX and PNG chart export (PDF, CSV, Markdown, JSON, and TXT are implemented).
- AI companion / Live2D characters (deferred).
- **Release Signing (Blocked in AI Studio):** `app/build.gradle.kts` keeps `release` wired to `debugConfig` because AI Studio build rules prohibit modifying `signingConfigs` / `signingConfig` assignments. Outside AI Studio, update `debug` to use Android's default debug key (removing the `${rootDir}/debug.keystore` requirement for clean checkouts) and leave `release` unsigned or wired to external environment-variable credentials before publishing any APK/AAB.
- **Verification Scope:** Compilation, `assembleDebug`, 16 pure-JVM tests (`AttendXCoreTest`, `BackupCodecAndExportTest`), 5 ZXing independent encode/decode tests (`StudentCodeEncoderTest`), and 4 Robolectric `SharedPreferences` persistence integration tests (`AttendXRepositoryPersistenceTest`) pass locally (**25/25**). Physical camera QR/barcode scanning, emulator UI/screenshot checks, visual PDF inspection, share-sheet targets, and on-device TalkBack verification are **NOT RUN** in this container and require Android Studio / an emulator / a physical device.
