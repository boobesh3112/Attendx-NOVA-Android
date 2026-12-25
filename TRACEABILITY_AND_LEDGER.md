# AttendX Nova — Traceability Matrix & Verification Ledger

> **Honest Repository & Environment Audit:**
> - `Source_code/Attendx_nova/` (the original React/TypeScript web source referenced in the requirements docs) is **not present** in this imported workspace. Only `Icons/`, `Stitch Designs/`, stale `Android/` build outputs, `debug.keystore`, `PRD_AttendX_Nova_Android.txt`, `TRD_AttendX_Nova_Android.txt`, and `IMPLEMENTATION_PLAN_AttendX_Nova_Android.txt` were supplied.
> - **Release Signing Constraint (BLOCKED in AI Studio):** `app/build.gradle.kts` keeps `release` assigned to `signingConfigs.getByName("debugConfig")` and `debug` tied to `${rootDir}/debug.keystore` because AI Studio build-environment rules forbid modifying `signingConfigs`, `signingConfig` assignments, or `debug.keystore*`. A clean checkout *outside* AI Studio will fail `debug` without `debug.keystore` until you apply the external patch documented below.
> - **Runtime Environment Limit:** **No Android Emulator or ADB is available.** Therefore, emulator UI runs, screenshots, physical camera QR/barcode scanning, PDF visual inspection, share-sheet target verification, and TalkBack checks are **NOT RUN**.
> - **Automated Tests Executed & Passed (25/25):**
>   - `AttendXCoreTest` (9/9, pure JVM)
>   - `BackupCodecAndExportTest` (7/7, pure JVM)
>   - `StudentCodeEncoderTest` (5/5, ZXing independent `QRCodeReader` + `Code128Reader` decode verification)
>   - `AttendXRepositoryPersistenceTest` (4/4, Robolectric 4.16.1 SDK 36 real Android `SharedPreferences`)

---

## Traceability Matrix

Status vocabulary: `implemented` | `partial` | `missing` | `deferred` | `unverified`

| Original Web / PRD Feature | Stitch Design Reference | Current Android Implementation | Status | Evidence & Source Files | Required Tests / Device Checks |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Launch Intro & Splash | `Stitch Designs/launch_splash/` | Animated emblem splash (skippable, honors `AnimationMode.OFF`) | `unverified` | `ui/screens/LaunchAndOnboarding.kt` | Build passed; visual & reduced-motion check on emulator (**NOT RUN**) |
| 7-Stage Onboarding Wizard | `setup_wizard_step_1_welcome` .. `step_7_done` | 7-stage numbered stepper (`Welcome`, `Academic`, `Security` [local-only], `Timetable` [`08:40–16:40` 8-period template or skip], `Preferences`, `Review`, `Done`) | `implemented` (UI `unverified`) | `ui/screens/LaunchAndOnboarding.kt`, `data/AttendXDefaults.kt` | `defaultEightPeriodTimetable_spans0840To1640WithoutOverlaps`; emulator walk-through (**NOT RUN**) |
| Navigation Shell (6-tab web vs 5-tab mobile) | `Stitch Designs/home_dashboard/screen.png` | 5-tab bottom dock (`Home`, `Mark`, `Schedule`, `Reports`, `Settings`). `Students` accessible from Home (empty-roster CTA, Total Students tile, Quick Actions), Mark Attendance, and Settings. `Faculty` accessible from Home Quick Actions, Schedule, and Settings. | `partial` (5-tab mobile parity; owner decision pending on 5 vs 6 tabs) | `MainActivity.kt`, `GlassComponents.kt`, `HomeDashboardScreen.kt`, `MarkAttendanceScreen.kt`, `TimetableScreen.kt`, `SettingsScreen.kt` | Emulator tab switching, back stack, rotation & TalkBack (**NOT RUN**) |
| Home Dashboard Widgets | `home_dashboard/`, `dashboard_current_class_details/`, `dashboard_network_status/` | Greeting, live ticking clock, Local-Only status dialog, Current Class Details sheet (Call/Message + Mark Period), Today's Schedule, 2x2 KPIs + 30-day progress bar, Weekly vs Monthly cards, Monthly Timeline, Local Security Readiness card, donut chart, streak, insights, quick actions, alerts, activity | `implemented` (UI `unverified`) | `ui/screens/HomeDashboardScreen.kt` | Note: Today's Summary tiles read `daily` session while rolling averages use `computeDaySeries`; emulator visual check (**NOT RUN**) |
| Mark Attendance | `Stitch Designs/mark_attendance/` | Date & period selector, draft/save/lock/unlock, 5 statuses (`P`, `A`, `OD`, `L`, `O`), bulk mark + overwrite confirm, search/sort/filter, quick export | `implemented` (UI `unverified`) | `ui/screens/MarkAttendanceScreen.kt`, `viewmodel/AttendXViewModel.kt` | Unit tested formulas; emulator draft/lock/unlock & process death (**NOT RUN**) |
| Students Directory & Scannable QR / Barcode | `students_directory/`, `student_profile/` | Search, filter, sort, add/edit/favorite/delete, profile sheet (`Details \| QR Code \| Barcode`) with **ZXing Core 3.5.3** QR (ISO/IEC 18004, UTF-8, ECC-M, 4-module quiet zone) & Code 128 (printable ASCII, 10-module quiet zone), minimal non-PII payloads, explicit error fallbacks, `48.dp` tabs | `implemented` (camera scan `unverified`) | `data/StudentCodeEncoder.kt`, `ui/components/CodeVisuals.kt`, `ui/screens/StudentProfileSheet.kt`, `ui/screens/StudentsScreen.kt` | **5/5 ZXing encode/decode tests passed** (`StudentCodeEncoderTest`); physical camera scan (**NOT RUN**) |
| Timetable / Schedule | `Stitch Designs/timetable/` | Mon–Sat selector, active-period highlight, breaks, overlap validation, 8-period onboarding template | `implemented` | `ui/screens/TimetableScreen.kt`, `data/AttendXDefaults.kt` | Unit tested `Period` timing & 8-period template non-overlap |
| Faculty Directory | `Stitch Designs/faculty_directory/` | Add/edit/delete, favorites, status filter, subjects, Call/Email intents | `implemented` (UI `unverified`) | `ui/screens/FacultyScreen.kt` | Emulator CRUD & intents (**NOT RUN**) |
| Attendance Calendar | `Stitch Designs/calendar/` | Monthly grid colored via `AttendanceAnalytics.computeDaySeries` (multi-period consistent), aggregated summary line (`% • P • OD • A • L • O`), day detail, jump to Mark Attendance | `implemented` (UI `unverified`) | `ui/screens/CalendarAndHolidaysScreen.kt` | Aligned with shared analytics helper; emulator check (**NOT RUN**) |
| Holiday Calendar | `Stitch Designs/holiday_calendar/` | 2026 TN reference holidays + add/edit/delete + Undo snackbar | `implemented` (UI `unverified`) | `ui/screens/CalendarAndHolidaysScreen.kt`, `data/AttendXDefaults.kt` | Emulator add/edit/delete + Undo (**NOT RUN**) |
| Analytics & Reports | `Stitch Designs/analytics_reports/` | Time-filtered KPIs, trend line, weekday bars, radar chart, faculty distribution, monthly heatmap, top performers, low-attendance alerts | `implemented` | `ui/screens/ReportsAnalyticsScreen.kt`, `ui/components/Charts.kt`, `data/AttendanceAnalytics.kt` | Unit tested formulas; owner confirmation pending on `Leave`/`Other` denominator rule |
| Export Center (PDF, CSV, MD, JSON, TXT) | `Stitch Designs/export_center/` | Live preview, clipboard copy, `FileProvider` share sheet (`cache/exports/`), CSV formula neutralization | `implemented` (XLSX/PNG `deferred`) | `ui/screens/ExportCenterScreen.kt`, `data/ReportExporter.kt`, `res/xml/file_paths.xml` | Unit tested CSV injection, empty ranges, Unicode, deterministic `today`, 200×60 dataset; PDF viewer & share-sheet (**NOT RUN**) |
| Local Persistence, Backup & Atomic Migration | — | `SharedPreferences("attendx_nova_v2")` + `BackupCodec` + single atomic `.commit()` for both restore and legacy `attendx_native` migration + corrupt existing JSON guard + scoped Auto Backup XML | `implemented` | `data/AttendXRepository.kt`, `data/BackupCodec.kt`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml` | **7/7 pure-JVM** (`BackupCodecAndExportTest`) + **4/4 Robolectric real `SharedPreferences`** (`AttendXRepositoryPersistenceTest`) passed; real-device process-death test (**NOT RUN**) |
| Settings, Legal & Motion System | `profile_settings/`, `legal_privacy_policy/`, `legal_terms_conditions/` | Dark/Light/AMOLED themes, 6 accents, High/Balanced/Off animation + OS reduced motion, threshold slider, backup/restore preview, end-semester reset, Privacy & Terms screens | `implemented` (TTS/chime audio `deferred`) | `ui/screens/SettingsScreen.kt`, `ui/screens/LegalScreens.kt`, `MainActivity.kt` | Emulator theme/motion/backup/restore checks (**NOT RUN**) |
| Cloud Sync / Auth | PRD OPEN | Not implemented (no backend connected) | `deferred` | — | Confirm backend provider before implementing |
| App Lock (PIN / Pattern / Biometric) | PRD OPEN | Not implemented (labeled Deferred in UI) | `deferred` | — | Confirm Keystore + `BiometricPrompt` policy |
| XLSX & PNG Chart Exports | PRD OPEN | Not implemented | `deferred` | — | Confirm if required after PDF/CSV/MD/JSON/TXT |
| AI / Live2D Companion | PRD OPEN | Not implemented (labeled Deferred in UI) | `deferred` | — | Confirm privacy & provider policy |

---

## Attendance Formula Semantics (Pending Owner Decision)
Current formula applied consistently via `AttendanceAnalytics` across **Dashboard rolling averages**, **Analytics**, **Calendar day colors/totals**, **Student Profile**, and **Exports** (note: `HomeDashboardScreen`'s Today's Summary tiles read the `"daily"` session directly when present):
- **Attended (`attended`):** `PRESENT (P)` + `ON_DUTY (OD)`
- **Denominator (`totalMarked`):** `PRESENT (P)` + `ABSENT (A)` + `ON_DUTY (OD)` + `LEAVE (L)` + `OTHER (O)`
- **Excluded:** `UNMARKED (—)` and empty sessions (`markedCount == 0`)
- **Comparison note:** Original web source (`Source_code/Attendx_nova/`) is **not present** in this workspace, so web formula parity could not be directly diffed.
- **Concrete example:** 10 sessions = `6 Present`, `1 On Duty`, `1 Absent`, `1 Leave`, `1 Other`:
  - Current rule (`Leave` + `Other` in denominator): `(6 + 1) / (6 + 1 + 1 + 1 + 1) = 7 / 10 = 70.0%` (triggers `< 75%` alert).
  - Alternative (`Leave` + `Other` excluded from denominator): `(6 + 1) / (6 + 1 + 1) = 7 / 8 = 87.5%`.
- **Owner decision needed:** Confirm whether `LEAVE` and `OTHER` should remain in the denominator or be excluded before any formula change is made.

---

## Student Code Payload & Standard
- **QR Code (ISO/IEC 18004, ZXing Core 3.5.3):** UTF-8, Error Correction Level M, 4-module white quiet zone. Minimal payload: `rollNumber|registerNumber` (omitting blank parts; falls back to `student.id`). **Zero PII** (no name, phone, email, gender, or accommodation).
- **Barcode (Code 128, ZXing Core 3.5.3):** Printable ASCII (`0x20..0x7E`), max 48 chars, 10-module quiet zone. Minimal payload: `registerNumber` → fallback `rollNumber` → fallback `student.id`. Rejects Unicode/control chars with an explicit inline message.
