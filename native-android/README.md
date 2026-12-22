# SpendInspector (native Android)

Kotlin + Jetpack Compose port of Pckt-style offline finance tracking: SMS and notification ingestion, rule-based Indian bank parsing, duplicate detection, budgets, analytics, and biometric lock. All data stays on device (Room).

This tree is the standalone Gradle project (historically **Kosh** / **SpendInspector**). The Flutter app lives at the repository root.

## Build

```bash
cd native-android
./gradlew assembleDebug
```

Set `sdk.dir` in `local.properties` (not committed) or install Android Studio.

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

Parser regressions live in `app/src/test/java/com/example/TransactionParserTest.kt`.