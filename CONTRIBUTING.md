# Contributing to Trackspend

Thank you for your interest in contributing to **Trackspend**!

## Core Principles

1. **100% Offline:** Do not add `INTERNET`, `ACCESS_NETWORK_STATE`, `LOCATION`, or any analytics/telemetry/cloud SDKs.
2. **Local-First Compatibility:** Keep backup import compatibility with existing Ivy Wallet and Trackspend `.zip`/`.json`/`.tsbak` backups.
3. **Code Quality:** All pull requests are checked with `detekt`, unit tests (`testDebugUnitTest`), and `assembleDebug` via GitHub Actions.

## Local Checks

```bash
./gradlew detekt
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
