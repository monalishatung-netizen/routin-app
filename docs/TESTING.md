# Testing Guide — PB School Routine v1.0

## 1. Unit Tests (`app/src/test/java/com/pbschool/routine/`)

Run all JVM unit tests via Gradle:
```bash
./gradlew testDebugUnitTest
```

Included unit test suites:
- **`AutoRoutineGeneratorTest`**:
  - Conflict-free generation across multiple sections
  - Teacher double-booking prevention
  - Class/section period duplication prevention
  - Same-subject same-day teacher consistency rule
  - Weekly Sports, Computer, and Drawing enforcement for Classes V–X
  - Part-time teacher unavailable day exclusion
  - HT/TIC teaching opt-out & opt-in limits
  - Weekly teacher workload balance
- **`RoutineValidatorTest`**:
  - Teacher double booking detection with exact explanation
  - Class/section period duplication detection
  - Same-subject different-teacher same-day violation
  - Unavailable day & appointment subject mismatch errors
  - Period/tiffin overlap validation
- **`SubstituteRankerTest`**:
  - Substitute ranking priority (appointed subject + appointment group + free period)
  - Multiple simultaneous absent teachers exclusion
  - Busy regular teachers exclusion
  - HT/TIC eligibility when opted in
- **`PasswordHasherTest`**:
  - PBKDF2-HMAC-SHA256 hashing & verification

## 2. Instrumented Android Tests (`app/src/androidTest/java/com/pbschool/routine/`)

Connect an Android device or start an Android Emulator and run:
```bash
./gradlew connectedDebugAndroidTest
```

Included instrumented tests:
- **`AppDatabaseTest`**: Verifies in-memory Room schema creation, foreign keys, and routine entry persistence.
- **`NavigationAndDashboardUiTest`**: Verifies Jetpack Compose UI rendering of the School Admin Login / First-Time Admin Creation flow.
