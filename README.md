# Trackspend

**Trackspend** is a 100% offline, privacy-first personal expense tracker for Android built in Kotlin and Jetpack Compose.

It is an independent fork of [Ivy Wallet](https://github.com/Ivy-Apps/ivy-wallet) (GPL-3.0) with **all internet permissions, crash reporting, analytics, cloud polling, and live currency-exchange network calls completely removed**.

## Privacy & Security Highlights

- **Zero Network Permissions:** `INTERNET` and `ACCESS_NETWORK_STATE` are completely removed from `AndroidManifest.xml`, along with unused `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` and `usesCleartextTraffic`. Android verifies at the OS level that Trackspend cannot make network requests.
- **No Telemetry or Tracking:** Firebase Crashlytics, Firestore, Google Play Services, Ktor, and Coil remote image loading have been removed.
- **Password-Encrypted Backups (`.tsbak`):** Export and restore backups encrypted locally using **PBKDF2WithHmacSHA256** (120,000 iterations) + **AES-256-GCM**.
- **Scheduled Local Auto-Backup:** Pick a local folder via Android's Storage Access Framework (`OPEN_DOCUMENT_TREE`) to automatically save daily `.zip` backups on-device (retaining the latest 7 backups).
- **Zip Slip Protection & App Lock Hardening:** Backup ZIP extraction validates canonical paths (`ZipUtils`), `android:allowBackup="false"` blocks OS/cloud ADB backups, and `FLAG_SECURE` protects sensitive screens when App Lock is enabled.

## Features

- **100% Offline Single-Currency Tracking:** Fast, clean income, expense, transfer, account, budget, loan, and planned-payment tracking without external currency-sync overhead.
- **Multi-Tag Support & Tag Search:** Assign multiple `#tags` to any transaction with inline tag chips, tap-to-toggle selection, and search/filtering by tag name.
- **Spending Insights Dashboard:** Period comparisons (This Month vs. Last Month, 3 Months, 6 Months, All Time), 6-month Income vs. Spend bar chart, savings rate, average daily spend, top categories, and top tags.
- **Ivy Wallet Backup Migration:** Import existing `.zip` or `.json` backups exported from Ivy Wallet directly from **Onboarding → Import** or **Settings → Import Data**. Since Trackspend uses a separate `applicationId` (`com.trackspend.app`), you can install it side-by-side with Ivy Wallet while migrating.

---

## GitHub Actions CI & Releases

### 1. Automatic CI Build (`build.yml`)
Every push or pull request to `main` automatically runs:
- `./gradlew detekt`
- `./gradlew testDebugUnitTest`
- `./gradlew assembleDebug`
and uploads `Trackspend-Debug-APK` as a workflow artifact.

### 2. Manual Tag-Based Release (`release.yml`)
When you want to publish a new installable version to **GitHub Releases**:
1. Go to **Actions → Release APK (Manual Tag) → Run workflow**.
2. Enter your version tag (for example `v1.0.0`, then `v1.0.1`, etc.).
3. The workflow creates and pushes the Git tag, assigns a strictly increasing `versionCode`, signs `app-release.apk` with your private keystore, and publishes `Trackspend-<tag>.apk` under **Releases**.

### Keystore Setup (Optional for Personal Use, Recommended Later)
Android only lets you install a new APK over an existing one if **both APKs are signed with the same keystore** and have a **higher `versionCode`**.

- **Out of the box:** If you haven't configured secrets yet, `release.yml` falls back to the included `debug.jks` so releases install and update seamlessly right away (only install APKs from your own GitHub Releases page).
- **Private release key (optional):** Whenever you want a private key, generate one with `keytool` and add these 4 **Repository Secrets** in GitHub (**Settings → Secrets and variables → Actions**):

```bash
keytool -genkeypair -v \
  -keystore sign.jks \
  -alias trackspend \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Encode `sign.jks` to base64:
- **Linux/macOS:** `base64 -w 0 sign.jks`
- **Windows PowerShell:** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("sign.jks")) | Set-Clipboard`

Add these 4 **Repository Secrets** in GitHub (**Settings → Secrets and variables → Actions**):
1. `SIGNING_KEYSTORE` — base64 string of `sign.jks`
2. `SIGNING_KEY_ALIAS` — alias you chose (e.g. `trackspend`)
3. `SIGNING_STORE_PASSWORD` — keystore password
4. `SIGNING_KEY_PASSWORD` — key password

---

## License & Attribution

Trackspend is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).  
Originally forked from [Ivy-Apps/ivy-wallet](https://github.com/Ivy-Apps/ivy-wallet).
