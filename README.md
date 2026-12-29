# SandeshKosh (संदेशकोश)

[![Latest Release](https://img.shields.io/github/v/release/harkare-sarang/sandeshkosh)](https://github.com/harkare-sarang/sandeshkosh/releases/latest)
[![PR Quality Gate](https://github.com/harkare-sarang/sandeshkosh/actions/workflows/pr-checks.yml/badge.svg)](https://github.com/harkare-sarang/sandeshkosh/actions/workflows/pr-checks.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?logo=android&logoColor=white)
![Zero Internet Permission](https://img.shields.io/badge/INTERNET_Permission-None-15803D)

A 100% offline, open-source alternative to Microsoft SMS Organizer for India — automatic UPI/bank finance passbook, deduplicated bill reminders, and an optional on-device AI assistant, with zero `INTERNET` permission in the APK. Your SMS messages, OTPs, bank balances, and reminders never leave your phone.

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/dark/01-inbox-all.png" alt="SandeshKosh Smart Inbox in Matte Dark theme" width="230" /><br />
      <sub><b>Smart Inbox</b> (Matte Dark)</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/light/05-finance-accounts.png" alt="SandeshKosh Finance Passbook in Matte Light theme" width="230" /><br />
      <sub><b>Finance Passbook</b> (Matte Light)</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/amoled/07-reminders.png" alt="SandeshKosh Deduplicated Bill and Travel Reminders in AMOLED theme" width="230" /><br />
      <sub><b>Deduplicated Reminders</b> (AMOLED)</sub>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/dark/06-account-ledger.png" alt="SandeshKosh Per-Account Transaction Ledger in Matte Dark theme" width="230" /><br />
      <sub><b>Account Ledger</b> (Matte Dark)</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/amoled/10-ask-ai-spend-summary.png" alt="Ask SandeshKosh On-Device AI Spend Summary in AMOLED theme" width="230" /><br />
      <sub><b>Ask SandeshKosh AI</b> (AMOLED)</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/light/12-settings.png" alt="SandeshKosh Settings and 10 Indian Languages in Matte Light theme" width="230" /><br />
      <sub><b>Settings &amp; Languages</b> (Matte Light)</sub>
    </td>
  </tr>
</table>

### Minimal OTP &amp; Color-Coded Transaction Notifications

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/light/13-notifications.jpg" alt="SandeshKosh Minimal OTP and Color-Coded Transaction Notifications in Light mode" width="350" /><br />
      <sub><b>Minimal Notifications</b> (Light)</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/dark/13-notifications.jpg" alt="SandeshKosh Minimal OTP and Color-Coded Transaction Notifications in Dark mode" width="350" /><br />
      <sub><b>Minimal Notifications</b> (Dark)</sub>
    </td>
  </tr>
</table>

> Browse all generated screenshots in [`docs/screenshots/`](docs/screenshots) or see [`docs/SCREENSHOTS.md`](docs/SCREENSHOTS.md).

---

## Key Features
- **Strict Zero-Internet APK:** Declares zero network permissions (`INTERNET` and `ACCESS_NETWORK_STATE` are stripped at manifest merge time). Zero ads, zero telemetry, zero cloud uploads.
- **Smart DLT Categorization:** Automatically organizes messages into **Personal**, **Transactions**, **Promotions**, and **Starred** using Indian TRAI DLT sender rules.
- **Instant OTP Cards & Minimal Notifications:** 1-tap **Copy OTP**, **Mark Read**, and **Delete** directly from notifications or the thread header.
- **Deduplicated Bill & Travel Reminders:** Consolidates duplicate alerts across BBPS aggregators (Airtel, Amazon Pay, Tata Neu, CRED) into a single reminder card and auto-marks bills paid on confirmation SMS.
- **Fingerprint-Gated Finance Passbook:** Auto-discovers Accounts (including EPFO), Credit Cards, Debit Cards, and Wallets with masked `*****` balances by default and per-account Month/Year transaction ledgers.
- **On-Device Offline AI ("Ask SandeshKosh"):** Optional local LLM (`Qwen3 1.7B` / LiteRT-LM) for natural-language spend and bill queries that works completely in Airplane Mode.
- **Encrypted `.skvault` Backup & Restore (AES-256-GCM):** Local password-protected backups saved via Android's system file picker (Storage Access Framework) — save to phone storage or personal Drive via Android's system picker while SandeshKosh itself retains zero network access.
- **Customizable Swipe Gestures:** Configure Left and Right inbox swipe actions (`Mark Read/Unread`, `Delete`, `Archive`, `Star/Unstar`, `Pin/Unpin`, `Block`) with 5-second Undo.
- **10 Indian Languages + Zero-Glare Matte UI:** Supports English, हिन्दी, मराठी, ગુજરાતી, தமிழ், తెలుగు, ಕನ್ನಡ, বাংলা, മലയാളം, and ਪੰਜਾਬੀ with System, Matte Dark, Matte Light, and AMOLED themes.
- **Text-SMS-Only Scope (MMS Note):** To preserve the strict zero-`INTERNET` guarantee, SandeshKosh does not download MMS media attachments; incoming MMS pushes record a safe local placeholder (`[MMS received — media download not supported]`).

---

## How SandeshKosh Compares

| Feature | SandeshKosh | Microsoft SMS Organizer | Cloud Expense Trackers |
| :--- | :---: | :---: | :---: |
| **Zero `INTERNET` Permission** | ✅ Yes | ❌ No | ❌ No |
| **Open Source** | ✅ Yes | ❌ No | ❌ No |
| **Indian DLT + UPI/Bank Passbook** | ✅ Yes | ✅ Yes | ⚠️ Partial |
| **Deduplicated BBPS Reminders** | ✅ Yes | ⚠️ Partial | ❌ No |
| **On-Device Local AI** | ✅ Optional (`LiteRT-LM`) | ❌ No | ❌ Cloud-only |
| **Ads / Telemetry** | ✅ None | ⚠️ Telemetry | ❌ Cloud sync / Ads |

---

## Download Latest APK

Get the latest signed release directly from GitHub Releases:

👉 **[Download Latest Release](https://github.com/harkare-sarang/sandeshkosh/releases/latest)**

- **`SandeshKosh-v*-arm64-v8a.apk`** *(Recommended)* — Smaller (~14 MB) build for all modern 64-bit Android phones.
- **`SandeshKosh-v*-universal.apk`** — Larger (~30 MB) fallback build if you are unsure of your device architecture.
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
   Enable Airplane Mode — Inbox, OTP extraction, Finance Passbook, Reminders, Search, Ask SandeshKosh (with a local model), and all 10 Indian UI languages work identically.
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
   > **Why `RECEIVE_MMS`?** Android requires `RECEIVE_MMS` in the manifest for any app to register as a Default SMS Handler (`ROLE_SMS`), while SandeshKosh never downloads MMS media.
4. **Verify Cryptographic Build Provenance (GitHub Attestation):**
   ```bash
   gh attestation verify SandeshKosh-<version>-arm64-v8a.apk --owner harkare-sarang
   ```

---

## Want SandeshKosh on Google Play Store?
Google Play requires **12 opted-in closed testers for 14 consecutive days** before an app can be published publicly. If you'd like to help bring SandeshKosh to the Play Store, open or comment on the tester signup thread in **[GitHub Issues](https://github.com/harkare-sarang/sandeshkosh/issues)**.

---

## Tech Stack & Build from Source
- **Core Stack:** Kotlin, Jetpack Compose (Material 3), Room + FTS, Hilt DI, WorkManager, Paging 3, LiteRT-LM (`minSdk 26`, `targetSdk 35`)

```bash
git clone https://github.com/harkare-sarang/sandeshkosh.git
cd sandeshkosh
./gradlew assembleDebug
./gradlew testDebugUnitTest
./scripts/verify_offline_apk.sh app/build/outputs/apk/release/app-arm64-v8a-release.apk /tmp/audit
```

---

## Feedback & Bank SMS Requests
- **Unparsed Bank / Biller SMS?** Open an issue in **[GitHub Issues](https://github.com/harkare-sarang/sandeshkosh/issues)** with a **redacted** SMS example (replace account numbers, OTPs, and personal details with `XXXX`) and the sender ID (e.g., `AX-HDFCBK-S`).

---

## License
SandeshKosh is licensed under the [GNU General Public License v3.0 (GPL-3.0)](LICENSE). Copyright © 2026 Sarang Harkare.
