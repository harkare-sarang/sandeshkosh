# SandeshKosh (संदेशकोश)

[![PR Quality Gate](https://github.com/harkare-sarang/sandeshkosh/actions/workflows/pr-checks.yml/badge.svg)](https://github.com/harkare-sarang/sandeshkosh/actions/workflows/pr-checks.yml)

**SandeshKosh (संदेशकोश)** is a 100% offline, zero-internet Android SMS Organizer built with Kotlin, Jetpack Compose, Room, and Hilt. Your SMS messages, OTPs, bank balances, and reminders never leave your phone.

## Key Features
- **Strict Zero-Internet APK:** Declares zero network permissions (`INTERNET` and `ACCESS_NETWORK_STATE` are stripped at manifest merge time). Zero ads, zero telemetry, zero cloud uploads.
- **Smart DLT Categorization:** Automatically organizes messages into **Personal**, **Transactions**, **Promotions**, and **Starred** using Indian TRAI DLT sender rules.
- **Instant OTP Cards & Minimal Notifications:** 1-tap **Copy OTP**, **Mark Read**, and **Delete** directly from notifications or the thread header.
- **Deduplicated Bill & Travel Reminders:** Consolidates duplicate alerts across BBPS aggregators (Airtel, Amazon Pay, Tata Neu, CRED) into a single reminder card and auto-marks bills paid on confirmation SMS.
- **Fingerprint-Gated Finance Passbook:** Auto-discovers Accounts (including EPFO), Credit Cards, Debit Cards, and Wallets with masked `*****` balances by default and per-account Month/Year transaction ledgers.
- **Customizable Swipe Gestures:** Configure Left and Right inbox swipe actions (`Mark Read/Unread`, `Delete`, `Archive`, `Star/Unstar`, `Pin/Unpin`, `Block`) with 5-second Undo.
- **10 Indian Languages + Zero-Glare Matte UI:** Supports English, हिन्दी, मराठी, ગુજરાતી, தமிழ், తెలుగు, ಕನ್ನಡ, বাংলা, മലയാളം, and ਪੰਜਾਬੀ with System, Matte Dark, Matte Light, and AMOLED themes.
- **Text-SMS-Only Scope (MMS Note):** To preserve the strict zero-`INTERNET` guarantee, SandeshKosh does not download MMS media attachments; incoming MMS pushes record a safe local placeholder (`[MMS received — media download not supported]`).

---

## Download Latest APK

Get the latest signed release directly from GitHub Releases:

👉 **[Download Latest Release](https://github.com/harkare-sarang/sandeshkosh/releases/latest)**

- **`SandeshKosh-v*-arm64-v8a.apk`** *(Recommended)* — Smaller (~10 MB) build for all modern 64-bit Android phones.
- **`SandeshKosh-v*-universal.apk`** — Larger fallback build if you are unsure of your device architecture.
- **`SHA256SUMS.txt`** — Checksums to verify APK integrity.

### 5-Step Installation Summary
1. Download `SandeshKosh-v*-arm64-v8a.apk` (or `universal.apk`) from **[Latest Release](https://github.com/harkare-sarang/sandeshkosh/releases/latest)**.
2. If **Google Play Protect** blocks the first-time install, tap **More details → Install anyway** (or pause **Scan apps with Play Protect** temporarily in Play Store → Profile → Play Protect → Settings).
3. Install the APK (allow **"Install unknown apps"** for your browser/Files app) and immediately turn Play Protect back **ON**.
4. On **Android 13–16**, open SandeshKosh once to trigger the Default SMS prompt, then open **Settings → Apps → SandeshKosh → ⋮ → Allow restricted settings**.
5. Set **SandeshKosh** as your **Default SMS App** and verify **SMS** permission is **Allowed**.

👉 **[Full Installation & Troubleshooting Guide (Play Protect & Restricted Settings)](docs/INSTALL.md)**

### Automatic Updates with Obtainium
You can receive automatic update notifications directly from GitHub Releases using **[Obtainium](https://obtainium.imranr.dev/)**:
- Add App → Source URL: `https://github.com/harkare-sarang/sandeshkosh`
- Obtainium will automatically track new `v*.*.*` releases and verify the signing key on updates.

---

## 100% Offline Proof — Verify It Yourself

You don't have to take our word for it — verify that SandeshKosh has zero network access using any of the 4 methods below:

1. **Check on Your Phone (No Tools Needed):**
   Open **Settings → Apps → SandeshKosh → Permissions → ⋮ → All permissions** and verify **"Have full network access"** is completely absent, and **Mobile data & Wi-Fi** stays permanently at **0 B**.
2. **Airplane Mode Test:**
   Enable Airplane Mode — Inbox, OTP extraction, Finance Passbook, Reminders, Search, and all 10 Indian UI languages work identically.
3. **Inspect the APK Permissions Yourself:**
   ```bash
   aapt2 dump permissions SandeshKosh-<version>-arm64-v8a.apk
   ```
   Expected `PERMISSIONS.txt` output:
   ```text
   package: com.sandeshkosh.app
   uses-permission: name='android.permission.READ_SMS'
   uses-permission: name='android.permission.SEND_SMS'
   uses-permission: name='android.permission.RECEIVE_SMS'
   uses-permission: name='android.permission.RECEIVE_MMS'
   uses-permission: name='android.permission.READ_PHONE_STATE'
   uses-permission: name='android.permission.READ_CONTACTS'
   uses-permission: name='android.permission.POST_NOTIFICATIONS'
   uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'
   uses-permission: name='android.permission.USE_BIOMETRIC'
   uses-permission: name='android.permission.USE_FINGERPRINT'
   uses-permission: name='android.permission.WAKE_LOCK'
   uses-permission: name='android.permission.FOREGROUND_SERVICE'
   permission: com.sandeshkosh.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
   uses-permission: name='com.sandeshkosh.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
   ```
4. **Verify Cryptographic Build Provenance (GitHub Attestation):**
   ```bash
   gh attestation verify SandeshKosh-<version>-arm64-v8a.apk --owner harkare-sarang
   ```
