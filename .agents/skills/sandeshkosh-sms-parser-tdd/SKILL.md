---
name: sandeshkosh-sms-parser-tdd
description: Test-driven workflow for adding, extending, and debugging Indian DLT sender classification, OTP extraction, bank/UPI financial parsing, and travel/bill reminder parsers in app/src/main/assets/rules/ with JUnit verification.
---

# SandeshKosh SMS Parser TDD Workflow

Use this skill whenever adding, modifying, or debugging any SMS rule file (`dlt_senders.json`, `otp_patterns.json`, `bank_patterns.json`, `reminder_patterns.json`) or Kotlin parser/classifier in `com.sandeshkosh.app`.

## Step 1: Understand Indian DLT & Sender Header Anatomy
Indian commercial SMS headers follow TRAI DLT format: `<TELECOM_CIRCLE><ROUTE>-<6_CHAR_ENTITY_ID>-<SUFFIX>` or legacy `<XX>-<ENTITY>`, e.g.:
- `AX-HDFCBK-S` (Airtel, Service Implicit `-S`, HDFC Bank)
- `VM-SBIINB-S` (Vodafone, Service Implicit `-S`, SBI Internet Banking)
- `JD-AIRTEL-P` (Jio, Promotional `-P`, Airtel)
- `BP-ZOMATO-T` (BSNL, Transactional `-T`, Zomato)
- `AD-ICICIB-S` (Airtel, ICICI Bank)
- `VK-AMAZON-S` (Vodafone, Amazon)
- Short codes / numeric senders (`57575`, `1909`, `6505551212`) vs personal 10-digit/E.164 `+91` numbers.

Suffix hints (`-S`, `-T`, `-G`, `-P`) provide strong signal alongside entity IDs and keyword heuristics, but **never rely on suffix alone** because promotional offers sometimes arrive on `-S` routes.

## Step 2: Write Failing JUnit Tests First (Red Phase)
Create or update tests under `app/src/test/java/com/sandeshkosh/app/domain/parser/`:
1. **Include realistic Indian SMS fixtures:**
   - **DLT Classification:** Personal `+91` numbers vs `AX-HDFCBK-S`, `VM-SBIINB-S`, `JK-AXISBK-S`, `JD-IRCTCi-S`, `AD-MYNTRA-P`, and user manual reclassification overrides.
   - **OTP Extraction (`OtpParserTest`):**
     - Positive cases: `123456 is your OTP for HDFC Bank NetBanking`, `G-482910`, `OTP for Amazon delivery is 4912`, `Use 884210 to verify UPI PIN`.
     - **False-positive guards (MUST NOT match):**
       - Currency amounts: `Rs. 125000 debited`, `INR 4500.00 spent`, `₹1,250`
       - Phone numbers / helplines: `Call 18002026161` or `9876543210`
       - Reference / UTR numbers: `Ref No 412345678901`, `Txn ID 998877665544`
       - Masked account numbers: `A/c XX1234`, `Card ending 5678`
       - Dates & PNR codes: `12/08/2026`, `PNR 4521896320`
   - **Finance & Deduplication (`FinanceParserTest`):**
     - Debit/Credit/UPI/ATM/Credit Card/SIP/EMI messages from HDFC, SBI, ICICI, Axis, Kotak, Paytm/GPay/PhonePe UPI.
     - Extract `amount` (BigDecimal or paise `Long`), `currency` (`INR`), `direction` (`DEBIT` / `CREDIT`), `accountMask` (`XX1234`), `merchant` / `vpa`, `availableBalance`, `referenceId` (UTR/RRN) for cross-SMS deduplication.
   - **Reminders & Travel (`ReminderParserTest`):**
     - IRCTC train tickets (`PNR: 4521896320`, train no, DOJ, boarding station, status `CNF/B2/42`).
     - Airlines (IndiGo/Air India/Vistara/Akasa PNR, flight code, departure time, terminal).
     - Utility / Credit Card / Broadband / Mobile bills (due date, amount due, consumer no).
     - E-commerce deliveries (Amazon/Flipkart/Delhivery/BlueDart tracking + delivery OTP).
2. Run `./gradlew testDebugUnitTest --tests "com.sandeshkosh.app.domain.parser.*"` and confirm the new test fails before changing rules/code.

## Step 3: Update Externalized Rules (`app/src/main/assets/rules/`)
Edit the corresponding JSON rule file instead of hardcoding regexes in Kotlin:
- `dlt_senders.json`: Entity ID -> category/brand/icon/priority mappings + DLT suffix rules.
- `otp_patterns.json`: Ordered regex patterns with named/indexed capture groups + negative lookahead/exclusion patterns for currency, account masks, UTRs, and phone numbers.
- `bank_patterns.json`: Bank/UPI templates for debit, credit, balance, card spend, merchant extraction, and UTR/RRN reference capture.
- `reminder_patterns.json`: Bill due, IRCTC PNR, flight itinerary, and package delivery templates.

Keep all regexes JVM-compatible (`java.util.regex.Pattern`) and compiled once / cached in the parser singleton so they load cleanly in pure JUnit tests without Android `Context` dependencies (accept `InputStream` or JSON string in constructor/factory for unit tests, and load from `AssetManager` in Hilt module).

## Step 4: Implement Parser Logic & Verify (Green Phase)
1. Implement/refine the parser in `domain/parser/` or `data/parser/`.
2. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
3. Confirm 100% pass rate with zero skipped assertions and zero false positives on edge-case fixtures.
4. Run full debug build check before completing:
   ```bash
   ./gradlew assembleDebug
   ```
