# AttendX Nova — Traceability Matrix & Progress Ledger

> **Honest Repository Audit Note:**
> - `Source_code/Attendx_nova/` (the original React/TypeScript web source referenced in the requirements documents) was **not present** in this imported workspace. Only `Icons/`, `Stitch Designs/`, `Android/` (early starter, migrated to root and removed after Turn 1 build verification), `debug.keystore`, `PRD_AttendX_Nova_Android.txt`, `TRD_AttendX_Nova_Android.txt`, and `IMPLEMENTATION_PLAN_AttendX_Nova_Android.txt` were supplied.
> - All screens and workflows below were built natively in Kotlin and Jetpack Compose using the Stitch visual references, PRD/TRD/Implementation Plan, and preserved prototype data model (`attendx_native` migration).
> - **Runtime Environment Limit:** No Android Emulator or ADB is available in this build environment. Compilation and JVM unit tests are verified locally; visual pixel parity and real-device interactions (intents, haptics, share sheet, PDF viewer, talkback) require testing on a physical device or emulator.

---

## Traceability Matrix

| Feature / Screen | Web Source Reference | Stitch Design Reference | Android Implementation | Status | Tests | Open Decisions |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| Launch Intro & Splash | Missing from workspace | `Stitch Designs/launch_splash/` | `ui/screens/LaunchAndOnboarding.kt` | Done (unverified on device) | Build verified | — |
| Onboarding Wizard | Missing from workspace | `Stitch Designs/onboarding/` | `ui/screens/LaunchAndOnboarding.kt` | Done (unverified on device) | Build verified | Confirm optional sample class prompt copy |
| Home Dashboard (+ Day Progress, Daily Quote, Smart Insights) | Missing from workspace | `Stitch Designs/home_dashboard/` | `ui/screens/HomeDashboardScreen.kt` | Done | Build verified | Real-time widget parity vs web app unconfirmed |
| Mark Attendance (Date + Period Selector, Bulk Mark, Lock/Unlock, Sort, Quick Export) | Missing from workspace | `Stitch Designs/mark_attendance/` | `ui/screens/MarkAttendanceScreen.kt` | Done | Unit tested via `AttendanceAnalytics` | Confirm official formula (daily vs period weighting) |
| Students Directory (Search, Filter, Sort, Add/Edit/Delete) | Missing from workspace | `Stitch Designs/students_directory/` | `ui/screens/StudentsScreen.kt` | Done | Unit tested (`Student`, stats) | — |
| Student Profile Modal Sheet (`Details` \| `QR Code` \| `Barcode`, intents) | Missing from workspace | `Stitch Designs/student_profile/` | `ui/screens/StudentProfileSheet.kt`, `ui/components/CodeVisuals.kt` | Done | Build verified | QR/Barcode are deterministic visual Canvas patterns (confirm if scannable ZXing standard is required) |
| Timetable / Schedule | Missing from workspace | `Stitch Designs/timetable/` | `ui/screens/TimetableScreen.kt` | Done | Unit tested (`Period` timing/progress) | — |
| Faculty Directory | Missing from workspace | `Stitch Designs/faculty_directory/` | `ui/screens/FacultyScreen.kt` | Done | Build verified | — |
| Attendance Calendar | Missing from workspace | `Stitch Designs/calendar/` | `ui/screens/CalendarAndHolidaysScreen.kt` | Done | Build verified | — |
| Holiday Calendar (TN 2026 refs + Custom + Undo Delete) | Missing from workspace | `Stitch Designs/holiday_calendar/` | `ui/screens/CalendarAndHolidaysScreen.kt`, `data/AttendXDefaults.kt` | Done | Build verified | — |
| Analytics & Reports (KPIs, Trend, Weekday Bars, Radar, Faculty Dist., Monthly Heatmap) | Missing from workspace | `Stitch Designs/analytics_reports/` | `ui/screens/ReportsAnalyticsScreen.kt`, `ui/components/Charts.kt` | Done | Unit tested (`AttendanceAnalytics`) | Confirm OD/Leave/Other weighting rules |
| Export Center (PDF, CSV, Markdown, JSON, TXT + FileProvider Share) | Missing from workspace | `Stitch Designs/export_center/` | `ui/screens/ExportCenterScreen.kt`, `data/ReportExporter.kt` | Done | Unit tested (CSV injection, JSON/MD/TXT totals) | XLSX & PNG exports deferred |
| Settings (Theme, 6 Accents, Animation Levels, Threshold, Alerts, Backup/Restore, Reset) | Missing from workspace | `Stitch Designs/profile_settings/` | `ui/screens/SettingsScreen.kt` | Done | Build verified | Voice alert TTS playback & chime audio deferred |
| Privacy Policy & Terms & Conditions | Missing from workspace | `Stitch Designs/legal_privacy_policy/`, `legal_terms_conditions/` | `ui/screens/LegalScreens.kt` | Done | Build verified | Legal review before store release |
| Motion System (`High 320/200ms`, `Balanced 220/160ms`, `Off 0ms` + OS reduced-motion) | Missing from workspace | `attendx_nova_design_system.md` | `MainActivity.kt`, `ui/theme/Theme.kt` | Done | Build verified | Device frame-rate check pending |
| Local Persistence & Prototype Migration (`attendx_native` -> `attendx_nova_v2`) | Missing from workspace | — | `data/AttendXRepository.kt` | Done (`SharedPreferences` JSON) | Migration logic reviewed | Room + KSP migration pending toolchain alignment |
| Cloud Sync / Auth (Firestore vs Supabase) | Missing from workspace | — | Not implemented | Deferred / Blocked | N/A | Authoritative backend & auth provider decision required |
| App Lock (Biometric / PIN / Pattern) | Missing from workspace | — | Not implemented | Deferred | N/A | Requires `BiometricPrompt` + Keystore decision |
| AI / Live2D Companion | Missing from workspace | — | Not implemented | Deferred | N/A | Provider & privacy approval required |

---

## Architecture & Honest Constraints

1. **Persistence Choice:** Because the imported Gradle template pins AGP `9.1.1` and Kotlin Compose `2.4.21` without KSP/Room configured, local storage currently uses atomic `SharedPreferences("attendx_nova_v2")` JSON serialization behind `AttendXRepository`, with idempotent non-destructive migration from `attendx_native`. All backup/restore payloads are validated before preview and apply. Migrating `AttendXRepository` to Room or a confirmed cloud backend later will not require rewriting UI screens.
2. **Security & Hygiene:** `.gitignore` added for build caches, APKs/AABs, keystores, `.env`, and backups. CSV exports neutralize spreadsheet formula injection (`=`, `+`, `-`, `@`, tab, CR). No hardcoded API keys or fake cloud/auth endpoints exist in the codebase.
3. **Icons & Fonts:** Adaptive launcher icons use the supplied `Icons/Dark/android/res/mipmap-*` assets plus circular `ic_launcher_round`. Typography uses locally bundled `Plus Jakarta Sans`, `Instrument Sans`, and `Source Code Pro` (`res/font/*.ttf`).
4. **Open Product Decisions Needed Before Next Milestone:**
   - **Backend Authority:** Should production sync target **Firebase Firestore**, **Supabase**, or remain **local-only**?
   - **Attendance Formula:** Confirm whether `On Duty` counts as present and whether `Leave` / `Other` stay in the denominator, and whether semester percentages should weight daily sessions or period-level sessions.
   - **Code Visuals:** Confirm whether `QR Code` / `Barcode` tabs in Student Profile must be machine-scannable (e.g., ZXing) or remain deterministic visual ID badges.
   - **Security Lock:** Confirm whether Biometric + PIN/Pattern lock should be implemented next.
   - **Extra Formats:** Confirm if XLSX or PNG chart image exports are needed.
