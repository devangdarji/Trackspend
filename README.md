# Trackspend

**Trackspend** is a 100% offline, privacy-first personal expense and money manager for Android. Built with Kotlin and Jetpack Compose, it gives you full control over your daily spending, budgets, recurring bills, and financial insights without requiring an account, cloud sync, or internet access.

---

## What Is Trackspend?

Most finance apps upload your transaction history to remote servers, include analytics trackers, or require internet permissions even for basic expense logging. **Trackspend** is designed to work completely offline on your phone—your financial ledger never leaves your device unless you explicitly export a local backup.

---

## Key Features

- **100% Offline & Private**
  - Zero `INTERNET`, `ACCESS_NETWORK_STATE`, or `LOCATION` permissions in the Android manifest.
  - No crash reporting, analytics, ads, or remote telemetry SDKs.
  - App Lock support with OS Biometrics / Device PIN and `FLAG_SECURE` screen protection.
- **Expense, Income & Account Management**
  - Track cash, bank accounts, wallets, and transfers across accounts.
  - Organize transactions with custom categories, icons, colors, and notes.
  - Home screen widgets and Quick Settings tile for fast transaction entry.
- **Multi-Tag Organization & Tag Search**
  - Assign multiple `#tags` to any transaction with inline tag chips and tap-to-toggle selection.
  - Search transactions by title, description, or `#tag` name.
- **Future Spend Notes & 1-Day Advance Reminders**
  - Log upcoming bills or planned expenses with optional amounts and notes.
  - Receive a local notification **1 day before** the due date so you never miss a payment.
  - Supports **One-time**, **Weekly**, **Monthly**, and **Yearly** recurring schedules.
- **Spending Insights Dashboard & Reports**
  - Compare spending across `This Month`, `3 Months`, `6 Months`, and `All Time`.
  - View month-over-month expense changes, savings rate, average daily spend, a 6-month Income vs. Spend bar chart, top categories, and top `#tags` spend.
  - Filter detailed reports and export data to CSV anytime.
- **Budgets, Loans & Planned Payments**
  - Set total or multi-category monthly budgets with progress tracking.
  - Track money lent or borrowed with partial repayments.
- **Encrypted & Automated Local Backups**
  - Export and restore **AES-256-GCM + PBKDF2-HMAC-SHA256** password-encrypted backups (`.tsbak`).
  - Import standard `.zip` / `.json` backups and CSV exports.
  - Schedule daily automatic local `.zip` backups to any folder on your device via Android's Storage Access Framework (retains the latest 7 backups).

---

## Common Use Cases

- **Daily Personal Expense Tracking:** Quickly log daily UPI, cash, and card expenses in INR (`₹`) or your preferred currency without internet dependency.
- **Bill & Subscription Reminders:** Add rent, EMI, mobile recharge, or insurance notes in **Future Spend Notes** to get notified a day in advance.
- **Tag-Based Project or Trip Tracking:** Tag transactions with `#trip`, `#office`, or `#reimburse` alongside categories like Food or Travel to analyze spending per tag in Insights.
- **Privacy-Strict Finance Management:** Keep sensitive balances and transaction notes completely isolated from cloud services and third-party SDKs.

---

## How It's Made (Tech Stack & Architecture)

Trackspend is built as a modular multi-module Android project using modern Android architecture:

- **Language:** 100% [Kotlin](https://kotlinlang.org/) with [Coroutines](https://kotlinlang.org/docs/coroutines-overview.html) and [Flow](https://kotlinlang.org/docs/flow.html)
- **UI:** [Jetpack Compose](https://developer.android.com/jetpack/compose), [Material 3](https://m3.material.io/), Custom Compose `Canvas` charts, and [Jetpack Glance](https://developer.android.com/develop/ui/compose/glance) for app widgets
- **Dependency Injection:** [Dagger Hilt](https://dagger.dev/hilt/)
- **Local Persistence:** [Room (SQLite)](https://developer.android.com/training/data-storage/room), [Jetpack DataStore](https://developer.android.com/topic/libraries/architecture/datastore), and local JSON storage
- **Background Scheduling:** [AndroidX WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager) for local auto-backups and 1-day-advance spend note reminders
- **Security:** Android `BiometricPrompt`, `javax.crypto` (`PBKDF2WithHmacSHA256` + `AES/GCM/NoPadding`), and canonical path validation for ZIP imports
- **Functional & Quality Tooling:** [Arrow-kt](https://arrow-kt.io/), Kotlinx Serialization, OpenCSV, Kotest, MockK, and Detekt

---

## Building Locally

Requirements: **JDK 17+** and **Android SDK (API 35/36)**.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew detekt
```

---

## License & Attribution

Trackspend is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).

It is an independent fork of [Ivy Wallet](https://github.com/Ivy-Apps/ivy-wallet).
