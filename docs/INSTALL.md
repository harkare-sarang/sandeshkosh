# SandeshKosh (संदेशकोश) — First-Time Installation Guide

SandeshKosh is distributed directly via GitHub Releases as a **100% offline, zero-internet APK**. Because it is not installed from the Google Play Store and requests Android Default SMS permissions (`READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`), Android shows a few one-time security prompts during your first installation.

---

## Why SandeshKosh Is Safe
- **Zero `INTERNET` Permission:** `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` are stripped at manifest merge time (`tools:node="remove"`).
- **Verifiable on Your Phone:** Open **Settings → Apps → SandeshKosh → Permissions → ⋮ → All permissions** and confirm *"Have full network access"* is absent and **Mobile data & Wi-Fi** stays at **0 B**.
- **Publicly Audited:** Every release attaches `PERMISSIONS.txt`, `SHA256SUMS.txt`, and cryptographic GitHub Build Provenance attestation.

---

## Step 1 — Download the APK
Open the **[Latest Release](https://github.com/harkare-sarang/sandeshkosh/releases/latest)** page on your Android phone:
- **`SandeshKosh-v*-arm64-v8a.apk`** *(Recommended)* — Smaller build for all modern 64-bit Android phones.
- **`SandeshKosh-v*-universal.apk`** — Fallback build if you are unsure of your device architecture.

---

## Step 2 — Temporarily Pause Google Play Protect (First-Time Install Only)
Because SandeshKosh requests SMS permissions and is sideloaded outside the Play Store, **Google Play Protect** may block or warn during installation:

- **Soft warning:** If Play Protect shows *"Unsafe app blocked"* with a **More details** link, tap **More details → Install anyway**.
- **Hard block (`App blocked to protect your device`):** Temporarily pause Play Protect just for the install:
  1. Open the **Google Play Store** app.
  2. Tap your **Profile icon** (top-right) → **Play Protect**.
  3. Tap the **Settings gear icon** (top-right).
  4. Turn **Scan apps with Play Protect** **OFF** temporarily.
- **Samsung Galaxy users:** If Samsung **Auto Blocker** blocks the install, temporarily disable **Settings → Security and privacy → Auto Blocker** until Step 5 is finished.

---

## Step 3 — Install the APK & Turn Play Protect Back ON
1. Tap the downloaded `SandeshKosh-v*.apk` file in your browser or **Files** app.
2. If prompted, enable **Allow from this source** for your browser/file manager.
3. Tap **Install**.
4. **Immediately turn Google Play Protect back ON** (Play Store → Profile → Play Protect → Settings → **Scan apps with Play Protect ON**). *(If you paused Samsung Auto Blocker, re-enable it right after Step 5.)*

---

## Step 4 — Unlock "Restricted Settings" (Android 13, 14, 15 & 16)
Android 13+ locks sensitive SMS permissions for sideloaded APKs until you explicitly unlock them once:

1. **Open SandeshKosh once** and tap the prompt to set it as your **Default SMS App** (Android will show *"App was denied access to be default SMS app"* → tap **Close**). *This triggers Android to reveal the hidden unlock menu.*
2. Open **Settings → Apps → SandeshKosh** *(or long-press the SandeshKosh icon → **ⓘ App info**)*.
3. Tap the **⋮** (three-dot menu, top-right) → **Allow restricted settings** → confirm with your **PIN or fingerprint**.

### If you don't see the `⋮` menu on your phone:
- **Samsung (One UI 7 / 8):** Tap **⋮** / **More** in the top-right of App info, or scroll to the very bottom of App info.
- **Xiaomi / Redmi / POCO (MIUI / HyperOS):** Trigger the denied prompt in Step 4.1 first, then scroll to the bottom of **App info** for **Allow restricted settings**.
- **OnePlus / OPPO / Realme (ColorOS / OxygenOS):** Open **App info → App details → Permissions**, then check the top-right menu.
- **Motorola:** Open **Permissions** inside **App info** first to reveal the **⋮** menu.

---

## Step 5 — Set SandeshKosh as Default SMS App
1. Return to **SandeshKosh** and accept the **Set as Default SMS App** prompt — or go to **Settings → Apps → Choose default apps → SMS app → SandeshKosh**.
2. Verify **Settings → Apps → SandeshKosh → Permissions → SMS** shows **Allowed**.

---

## Troubleshooting & Updating Later
- **Play Protect disabled SandeshKosh later:** Open **Google Play Store → Profile icon → Play Protect → SandeshKosh → Enable app** (or tap **Ignore** if prompted).
- **Updating to a newer version:** Install the new `SandeshKosh-v*.apk` directly over your existing app — your local database, rules, and reminders are preserved. *(On Android 15/16, repeat Step 4 if the OS resets Restricted Settings after an update.)*
- **Automatic updates with Obtainium:** Install **[Obtainium](https://obtainium.imranr.dev/)**, tap **Add App**, enter `https://github.com/harkare-sarang/sandeshkosh`, and Obtainium will track new GitHub Releases and verify the signing key automatically.
