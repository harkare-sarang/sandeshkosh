# SandeshKosh (संदेशकोश) — Architecture Specification

**Package:** `com.sandeshkosh.app`  
**Database:** Room (`sandeshkosh_db`)  
**Min / Target / Compile SDK:** `26` / `35` / `37` *(Haze `2.3.0` requires `compileSdk = 37`)*  
**Architecture:** Clean Architecture (`domain`, `data`, `ui`) + MVVM (`StateFlow`)  
**Privacy Posture:** 100% offline on-device intelligence. Zero telemetry or raw SMS transmission over network (only user-triggered `.skvault` AES-256-GCM Google Drive backup & ML Kit model downloads).

---

## 1. Full `libs.versions.toml` Dependency Catalog

```toml
[versions]
agp = "9.1.1"
kotlin = "2.4.21"
ksp = "2.3.5"
hilt = "2.61"
hiltExt = "1.2.0"

coreKtx = "1.16.0"
lifecycle = "2.8.7"
activityCompose = "1.10.1"
composeBom = "2025.05.00"
navigationCompose = "2.8.9"
haze = "2.3.0"

room = "2.7.0"
work = "2.10.1"
paging = "3.3.6"
datastore = "1.1.7"
biometric = "1.1.0"
coroutines = "1.10.2"
kotlinxSerialization = "1.8.0"
mlkitTranslate = "17.0.3"

junit = "4.13.2"
androidxJunit = "1.2.1"
espresso = "3.6.1"
robolectric = "4.14.1"
truth = "1.4.4"

[libraries]
# Core AndroidX & Lifecycle
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }

# Compose Material 3 + Navigation
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }

# Haze 2 Glassmorphism (Strict 2.3.0)
haze-core = { group = "dev.chrisbanes.haze", name = "haze", version.ref = "haze" }
haze-blur = { group = "dev.chrisbanes.haze", name = "haze-blur", version.ref = "haze" }
haze-glass = { group = "dev.chrisbanes.haze", name = "haze-glass", version.ref = "haze" }
haze-blur-materials = { group = "dev.chrisbanes.haze", name = "haze-blur-materials", version.ref = "haze" }

# Hilt DI & WorkManager Integration
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-compiler", version.ref = "hilt" }
androidx-hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltExt" }
androidx-hilt-work = { group = "androidx.hilt", name = "hilt-work", version.ref = "hiltExt" }
androidx-hilt-compiler = { group = "androidx.hilt", name = "hilt-compiler", version.ref = "hiltExt" }

# Room + Paging 3 + WorkManager + DataStore
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-paging = { group = "androidx.room", name = "room-paging", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
androidx-paging-runtime = { group = "androidx.paging", name = "paging-runtime", version.ref = "paging" }
androidx-paging-compose = { group = "androidx.paging", name = "paging-compose", version.ref = "paging" }
androidx-work-runtime-ktx = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "work" }
androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }

# Security & On-Device ML
androidx-biometric = { group = "androidx.biometric", name = "biometric", version.ref = "biometric" }
mlkit-translate = { group = "com.google.mlkit", name = "translate", version.ref = "mlkitTranslate" }

# Coroutines & Serialization
kotlinx-coroutines-core = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "kotlinxSerialization" }

# Testing
junit = { group = "junit", name = "junit", version.ref = "junit" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
truth = { group = "com.google.truth", name = "truth", version.ref = "truth" }
robolectric = { group = "org.robolectric", name = "robolectric", version.ref = "robolectric" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "androidxJunit" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espresso" }
androidx-room-testing = { group = "androidx.room", name = "room-testing", version.ref = "room" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
google-devtools-ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt-android = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
```

---

## 2. Package Tree (`com.sandeshkosh.app`)

```text
com.sandeshkosh.app/
├── SandeshKoshApp.kt                     # @HiltAndroidApp + WorkManager Configuration.Provider
├── MainActivity.kt                       # Edge-to-edge host, Default SMS role launcher, NavHost
├── di/
│   ├── DatabaseModule.kt                 # Room sandeshkosh_db + DAOs
│   ├── RepositoryModule.kt               # Telephony & App repository bindings
│   ├── ParserModule.kt                   # Asset rule loaders (Phase 2+)
│   └── SecurityModule.kt                 # Biometric + AES-256-GCM Vault (Phase 4/6)
├── data/
│   ├── local/
│   │   ├── SandeshKoshDatabase.kt        # RoomDatabase v1 (sandeshkosh_db)
│   │   ├── Converters.kt                 # Enum & Instant converters
│   │   ├── entity/
│   │   │   ├── SmsThreadEntity.kt
│   │   │   ├── SmsMessageEntity.kt
│   │   │   ├── SenderOverrideEntity.kt
│   │   │   ├── FinancialTransactionEntity.kt
│   │   │   ├── ReminderEntity.kt
│   │   │   └── OfferEntity.kt
│   │   └── dao/
│   │       ├── SmsThreadDao.kt
│   │       ├── SmsMessageDao.kt
│   │       ├── SenderOverrideDao.kt
│   │       ├── FinancialTransactionDao.kt
│   │       ├── ReminderDao.kt
│   │       └── OfferDao.kt
│   ├── preferences/
│   │   └── UserPreferencesDataStore.kt   # Theme, auto-delete days, default SIM, Offers toggle
│   ├── repository/
│   │   ├── TelephonySmsRepository.kt     # ContentProvider sync + Dual-SIM SmsManager send
│   │   ├── FinanceRepository.kt          # Phase 4
│   │   ├── ReminderRepository.kt         # Phase 5
│   │   └── VaultBackupRepository.kt      # Phase 6 (.skvault AES-256-GCM)
│   └── worker/
│       ├── InitialSyncWorker.kt          # Chunked Telephony.Sms -> Room backfill
│       ├── IncrementalSyncWorker.kt      # Delta sync & observer trigger
│       └── AutoDeleteWorker.kt           # Phase 6 (respects isStarred == true)
├── telephony/
│   ├── SmsDeliverReceiver.kt             # Mandatory Default SMS: SMS_DELIVER_ACTION
│   ├── MmsDeliverReceiver.kt             # Mandatory Default SMS: WAP_PUSH_DELIVER_ACTION
│   ├── SmsSentReceiver.kt                # PendingIntent delivery/sent status updater
│   ├── HeadlessSmsSendService.kt         # Mandatory Default SMS: ACTION_RESPOND_VIA_MESSAGE
│   ├── DefaultSmsRoleHelper.kt           # RoleManager.ROLE_SMS (API 29+) + legacy fallback
│   └── SimInfoProvider.kt                # SubscriptionManager active Dual-SIM slot metadata
├── domain/
│   ├── model/
│   │   ├── SmsCategory.kt                # PERSONAL, TRANSACTIONS, PROMOTIONS
│   │   ├── SimSlot.kt                    # SIM_1, SIM_2, UNKNOWN
│   │   ├── SmsThread.kt
│   │   ├── SmsMessage.kt
│   │   └── GlassThemeMode.kt             # DARK_GLASS, LIGHT_FROST, AMOLED
│   └── parser/                           # Pure JVM parsers (TDD, assets/rules/*.json)
│       ├── SmsClassifier.kt              # Phase 2
│       ├── OtpParser.kt                  # Phase 3
│       ├── FinanceParser.kt              # Phase 4
│       └── ReminderParser.kt             # Phase 5
└── ui/
    ├── theme/
    │   ├── Color.kt                      # Obsidian Glass / Light Frost / AMOLED tokens
    │   ├── Type.kt                       # Inter + JetBrains Mono (tnum figures)
    │   ├── Shape.kt                      # 8/12/16/20dp + CircleShape
    │   └── Theme.kt                      # SandeshKoshTheme + LocalGlassColors
    ├── components/
    │   └── glass/
    │       ├── AmbientMeshBackground.kt  # Sapphire, Cyan, Violet diffused orbs
    │       ├── GlassModifiers.kt         # Haze 2.3.0 wrapper + API 26–30 fallback + 1dp specular border
    │       ├── GlassCard.kt              # Standard, Interactive, Holographic variants
    │       ├── GlassPill.kt              # Active/inactive category & filter pills + SIM badge
    │       ├── GlassTopBar.kt            # Search pill & back-header frosted bar
    │       ├── GlassFloatingBottomBar.kt # 4-tab floating frosted capsule
    │       └── GlassOtpCard.kt           # Smart OTP hero card with tnum code & Copy CTA
    ├── navigation/
    │   ├── SandeshKoshRoutes.kt          # Typed navigation routes
    │   └── SandeshKoshNavHost.kt         # Onboarding + 4-tab shell + detail routes
    └── screens/
        ├── onboarding/                   # Onboarding & Default SMS role gate
        ├── inbox/                        # Smart Inbox (Home) + thread cards
        ├── thread/                       # Conversation Thread & Dual-SIM composer (Phase 1 basic, Phase 3 full)
        ├── reminders/                    # Reminders & Travel Assist (Phase 1 shell, Phase 5 full)
        ├── finance/                      # Finance Passbook + Biometric Lock (Phase 1 shell, Phase 4 full)
        ├── offers/                       # Offers & Coupons (Phase 1 shell, Phase 5 full)
        ├── search/                       # Global Smart Search (Phase 2)
        ├── settings/                     # Settings & Auto-Delete Rules (Phase 6)
        └── backup/                       # Encrypted .skvault Backup & Restore (Phase 6)
```

---

## 3. Room Database Schema (`sandeshkosh_db`)

### Core Entities

1. **`sms_threads` (`SmsThreadEntity`)**
   - `threadId: Long` (PrimaryKey — matches `Telephony.Sms.THREAD_ID`)
   - `address: String` (Normalized sender ID / phone number)
   - `displayName: String` (Contact name or resolved DLT brand name)
   - `snippet: String` (Latest message preview)
   - `lastMessageTimestamp: Long` (Indexed descending)
   - `unreadCount: Int`
   - `messageCount: Int`
   - `category: SmsCategory` (`PERSONAL`, `TRANSACTIONS`, `PROMOTIONS`)
   - `lastSimSlot: Int` (`1`, `2`, or `0` unknown)
   - `isPinned: Boolean`, `isStarred: Boolean`, `isArchived: Boolean`, `isBlocked: Boolean`
   - `hasActiveOtp: Boolean`

2. **`sms_messages` (`SmsMessageEntity`)**
   - `id: Long` (PrimaryKey autoGenerate)
   - `systemSmsId: Long?` (Unique indexed nullable — maps to `Telephony.Sms._ID` for idempotent sync)
   - `threadId: Long` (Indexed, FK/logical link to `sms_threads`)
   - `address: String`
   - `body: String`
   - `timestamp: Long` (Indexed)
   - `type: Int` (`1 = INBOX`, `2 = SENT`, `3 = DRAFT`, `4 = OUTBOX`, `5 = FAILED`, `6 = QUEUED`)
   - `isRead: Boolean`
   - `isStarred: Boolean` (Protected from auto-delete)
   - `subscriptionId: Int` (`SubscriptionManager` subId)
   - `simSlot: Int` (`1` or `2`)
   - `category: SmsCategory`
   - `detectedOtp: String?`
   - `otpExpiresAt: Long?`
   - `scheduledAt: Long?` (For scheduled SMS in Phase 3)
   - `isDeletedLocally: Boolean`

3. **`sender_overrides` (`SenderOverrideEntity`)**
   - `normalizedSender: String` (PrimaryKey)
   - `customCategory: SmsCategory?`
   - `isBlocked: Boolean`
   - `customBrandName: String?`
   - `updatedAt: Long`

4. **`financial_transactions` (`FinancialTransactionEntity`)** *(populated in Phase 4)*
   - `id: Long` (PrimaryKey autoGenerate)
   - `sourceMessageId: Long` (Indexed)
   - `bankName: String`, `accountMask: String` (e.g., `••4821`), `accountType: String` (`SAVINGS` / `CREDIT_CARD` / `WALLET`)
   - `amountPaise: Long` (Exact integer paise to avoid floating-point drift)
   - `direction: String` (`DEBIT` / `CREDIT`)
   - `merchantOrCounterparty: String`
   - `paymentChannel: String` (`UPI` / `CARD` / `NEFT` / `IMPS` / `ATM` / `BILLPAY`)
   - `availableBalancePaise: Long?`
   - `referenceId: String?` (UTR/RRN — unique composite index `(referenceId, amountPaise, direction)` for deduplication)
   - `spendCategory: String` (`Food`, `Utilities`, `Shopping`, `Travel`, `Transfers`, `Other`)
   - `timestamp: Long`

5. **`reminders` (`ReminderEntity`)** *(populated in Phase 5)*
   - `id: Long` (PrimaryKey autoGenerate)
   - `sourceMessageId: Long?`
   - `reminderType: String` (`BILL`, `TRAIN`, `FLIGHT`, `DELIVERY`, `CUSTOM`)
   - `title: String`, `subtitle: String`
   - `dueTimestamp: Long`
   - `amountPaise: Long?`
   - `pnrOrTrackingCode: String?`
   - `deliveryOtp: String?`
   - `isCompleted: Boolean`

6. **`offers` (`OfferEntity`)** *(populated in Phase 5)*
   - `id: Long` (PrimaryKey autoGenerate)
   - `sourceMessageId: Long`
   - `brand: String`, `category: String` (`Food`, `Shopping`, `Travel`, `Banking`)
   - `headline: String`, `couponCode: String?`, `expiresAt: Long?`

---

## 4. Incremental Sync Strategy (`Telephony.Sms` ContentProvider)

To achieve smooth 60fps UI while syncing 20,000+ SMS without blocking main thread or losing user edits:
1. **Initial Backfill (`InitialSyncWorker`):**
   - Queries `Telephony.Sms.CONTENT_URI` ordered by `date DESC` in pages of `500` rows using `LIMIT 500 OFFSET ?` (or cursor chunking with `_id` watermark).
   - Maps `sub_id` → `SIM 1` / `SIM 2` once via `SimInfoProvider` cache (`SubscriptionManager.activeSubscriptionInfoList`).
   - Inserts into Room via `@Transaction` upsert keyed on `systemSmsId` (`OnConflictStrategy.IGNORE` for messages so local `isStarred` / `detectedOtp` state is never overwritten), and rebuilds `sms_threads` summary aggregates per `threadId`.
   - Emits sync progress (`syncedCount`, `totalCount`) so the inbox renders immediately after the first 500-message batch!
2. **Real-Time Delivery & Delta Sync:**
   - When SandeshKosh is the Default SMS app, `SmsDeliverReceiver` receives `SMS_DELIVER_ACTION`, parses PDUs (`Telephony.Sms.Intents.getMessagesFromIntent`), writes directly to `Telephony.Sms.Inbox.CONTENT_URI` (required by Android spec for the default SMS app), and inserts into `sandeshkosh_db` immediately.
   - A `ContentObserver` on `Telephony.Sms.CONTENT_URI` triggers `IncrementalSyncWorker` using the persisted `lastSyncedTimestamp` / `maxSystemSmsId` watermark to pick up external changes (e.g., messages received before role grant or sent via another app).

---

## 5. Complete 6-Phase Roadmap (Microsoft SMS Organizer Feature Parity)

| Phase | Scope & Deliverables | Key Verification |
| :--- | :--- | :--- |
| **Phase 1 (Current)** | Gradle catalog, Haze `2.3.0` Design System (`ui/components/glass/`), Navigation shell, Onboarding + `RoleManager.ROLE_SMS`, all 4 mandatory SMS/MMS manifest components, Dual-SIM `TelephonySmsRepository`, `InitialSyncWorker`, 4-tab floating glass nav showing real synced SMS threads | `./gradlew testDebugUnitTest && ./gradlew assembleDebug` + `adb install -r` on phone |
| **Phase 2** | TDD `SmsClassifier` + `assets/rules/dlt_senders.json`, Smart Inbox category tabs (`Personal`, `Transactions`, `Promotions`, `Starred`), `Unread Only` filter, `Mark all read`, Global Smart Search (`Fts4` or `LIKE` + filters), Blocked Senders, manual sender reclassification | `SmsClassifierTest` with Indian DLT samples + debug APK |
| **Phase 3** | TDD `OtpParser` + `otp_patterns.json` (currency/phone/UTR false-positive guards), full Conversation Thread + pinned `GlassOtpCard`, Scheduled SMS (`WorkManager` / `AlarmManager`), Quick Replies, Voice-to-Text compose, ML Kit On-Device Translation, Rich Notification Channels (`Copy OTP`, `Delete`, `Mark Read`, Inline Reply) | `OtpParserTest` + live SMS notification test |
| **Phase 4** | TDD `FinanceParser` + `bank_patterns.json`, UTR/RRN transaction deduplication, 40dp-blur `BiometricPrompt` Privacy Lock overlay, Finance Passbook Dashboard (holographic account carousel, monthly spend breakdown, tap-to-source SMS) | `FinanceParserTest` (HDFC/SBI/ICICI/Axis/UPI) |
| **Phase 5** | TDD `ReminderParser` + `reminder_patterns.json`, Smart Reminders & Travel Assist (Bills + `Mark Paid`/`Forward Bill`, IRCTC PNR, Flights, Deliveries, Custom Reminders) + toggleable Offers & Coupons tab | `ReminderParserTest` (IRCTC/Flights/Bills/Delivery) |
| **Phase 6** | `AutoDeleteWorker` (OTP 3d / Promo 15d cleanup strictly skipping `isStarred == true`), `.skvault` AES-256-GCM Local & Google Drive Backup/Restore, Settings screen, Dark Glass / Light Frost / AMOLED theme switcher | `VaultCryptoTest` + `AutoDeleteWorkerTest` + full release sanity |
