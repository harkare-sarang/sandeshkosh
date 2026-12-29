---
trigger: always_on
description: Core architectural, privacy, Zero-Glare Matte UI, Default SMS contract, localization, and TDD parser rules for SandeshKosh (संदेशकोश)
---

# SandeshKosh (संदेशकोश) Engineering Guidelines

## 1. App Identity & Tech Stack
- **App Name:** `SandeshKosh` (`संदेशकोश`)
- **Application ID / Package:** `com.sandeshkosh.app`
- **Room Database Name:** `sandeshkosh_db`
- **Encrypted Backup Extension:** `.skvault` (AES-256-GCM with PBKDF2/Argon2 key derivation)
- **SDK Targets:** `minSdk = 26` (Android 8.0), `targetSdk = 35` (Android 15), `compileSdk = 37` (required by Haze `2.3.0`)
- **Core Stack:** Kotlin, Jetpack Compose (Material 3), Navigation Compose, Hilt DI, Room, WorkManager, Paging 3, Coroutines & Flow (`StateFlow`), `BiometricPrompt`, ML Kit On-Device Translation.
- **Architecture:** Clean Architecture (`domain`, `data`, `ui`) + MVVM (`StateFlow`). Keep **zero business logic inside Composables**; Composables only observe immutable UI state and emit user intents/events to `ViewModel`s.

## 2. Zero-Glare Matte Design System & Per-App Localization
- **Matte UI Primitives (`ui/components/matte/`):**
  - Prefer flat, accessible, `1dp`-bordered surfaces (`MatteCard`, `MattePill`, `MatteBadge`, `MatteTopBar`, `FloatingPillBottomBar`, `MatteOverflowMenu`, `SandeshKoshSwitch`) across all lists and screens for WCAG AA/AAA readability and 60fps scrolling across 20,000+ SMS threads.
  - **NEVER** apply full-screen mesh blurs or per-row real-time blur effects. Real-time blur (if used on API 31+) may appear ONLY on the single `FloatingPillBottomBar` capsule; fallback cleanly to smoky translucent matte fills on API 26–30 (`Build.VERSION.SDK_INT < Build.VERSION_CODES.S`).
- **4-Mode Theme System (`AppThemeMode`):** `SYSTEM` (tracks `isSystemInDarkTheme()` live), `MATTE_DARK`, `MATTE_LIGHT`, and `AMOLED`. Bind all screens to `LocalMattePalette` tokens and update system status/navigation bar contrast dynamically via `WindowInsetsControllerCompat`.
- **Full Indian Localization (`AppCompatActivity` + `AppCompatDelegate`):**
  - Store all UI copy in `values/strings.xml` and localized `values-<lang>/strings.xml` (`hi`, `mr`, `gu`, `ta`, `te`, `kn`, `bn`, `ml`, `pa`) backed by `res/xml/locales_config.xml`.
  - **Latin Digit Preservation:** Always keep Latin/Western digits (`0-9`) with tabular monospace figures (`fontFeatureSettings = "tnum"`) for OTP codes, PNR numbers, account masks, dates, and `₹` currency amounts across all locales.

## 3. Mandatory Android Default SMS App Contract
Every change to `AndroidManifest.xml` or telephony components **must preserve all 4 required declarations** for `RoleManager.ROLE_SMS` eligibility:
1. `SmsDeliverReceiver`: `<receiver>` with `android.provider.Telephony.SMS_DELIVER` and `android.permission.BROADCAST_SMS`.
2. `MmsDeliverReceiver`: `<receiver>` with `android.provider.Telephony.WAP_PUSH_DELIVER`, `android.permission.BROADCAST_WAP_PUSH`, and `mimeType="application/vnd.wap.mms-message"`.
3. `ComposeSmsActivity`: `<activity>` handling `android.intent.action.SEND` and `android.intent.action.SENDTO` for schemes `sms`, `smsto`, `mms`, `mmsto`.
4. `HeadlessSmsSendService`: `<service>` with `android.intent.action.RESPOND_VIA_MESSAGE`, `android.permission.SEND_RESPOND_VIA_MESSAGE`, and schemes `sms`, `smsto`, `mms`, `mmsto`.

## 4. Strict Offline Privacy Rules
- **100% On-Device Processing:** Never transmit raw SMS bodies, sender addresses, contacts, OTPs, balances, or parsed financial data over the network.
- **Permitted Network Exceptions Only:**
  1. User-explicitly triggered encrypted `.skvault` backup/restore to Google Drive.
  2. Explicit user-initiated ML Kit on-device translation language pack downloads.
- **Data Safety:** Never auto-delete starred/pinned messages (`isStarred == true`), regardless of OTP/Promotional auto-cleanup rules.

## 5. TDD SMS Parsers & Externalized Rules
- Store all classification and extraction rules as JSON assets in `app/src/main/assets/rules/`:
  - `dlt_senders.json`
  - `otp_patterns.json`
  - `bank_patterns.json`
  - `reminder_patterns.json`
- Follow strict TDD (`.agents/skills/sandeshkosh-sms-parser-tdd/SKILL.md`): write JUnit unit tests with realistic Indian SMS samples (TRAI DLT headers like `AX-HDFCBK-S`, `VM-SBIINB-S`, `JD-IRCTCi-S`, HDFC/SBI/ICICI/Axis, UPI, credit cards, IRCTC PNRs, airline bookings, delivery OTPs, false-positive currency/phone guards) **before** wiring parsers into WorkManager or UI.

## 6. Mandatory Phase Verification Gate
Before reporting any implementation phase complete, run and pass both commands with zero errors:
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
Fix all compilation, lint, or unit test failures before finishing.

## 7. Git Branching, On-Device Verification & PR Workflow
- **Never commit directly to `main`.**
- Always create a fresh branch from up-to-date `main` (`feat/<slug>`, `fix/<slug>`, `refactor/<slug>`, or `chore/<slug>`).
- Run `./gradlew lintDebug testDebugUnitTest` locally after implementing any feature or fix.
- **Mandatory Two-Stage Release Gate (NEVER push before phone testing):**
  1. **Pre-build & test on the owner's physical phone first:** Immediately after `lintDebug testDebugUnitTest` passes, build the signed release APK (`./gradlew assembleRelease -PversionCode=<next>` incrementing above the installed build so `adb install -r` preserves user data) so it is ready to install instantly as soon as the phone is connected. Install it via ADB if connected (or prompt the owner to connect and install immediately once connected). Do **NOT** run `git push` or open a Pull Request yet.
  2. **Wait for explicit owner confirmation:** Only after the owner verifies the changes on their phone and explicitly confirms, push the branch and open a Pull Request targeting `main` with a valid Conventional Commit title (e.g., `fix: mark Airtel postpaid bill paid on receipt SMS`) and filled PR template, leaving final review and merge strictly to the repository owner.
- **Screenshots are opt-in:** Follow `.agents/skills/sandeshkosh-screenshots/SKILL.md` — always ask explicit permission before running Roborazzi screenshot generation.
