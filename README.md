# PB School Routine v1.0

**Complete Native Android Kotlin + Jetpack Compose School Timetable & Substitute Management Application**

PB School Routine v1.0 is an offline-first Native Android application built specifically for school administrators (Head Teacher / Teacher-in-Charge) to manage school profiles, teachers, classes/sections, Indian & West Bengal school subjects, flexible automatic routine generation, manual timetable editing, daily teacher attendance, substitute assignment ranking, WhatsApp Teacher Group notifications, printable PDFs, and local backup/restore.

---

## Key Architecture & Stack

- **Language:** Kotlin 2.0.21 (100% Native Android — zero WebView, React, Flutter, or JS)
- **UI Toolkit:** Jetpack Compose + Material 3 (Navy Blue, Crisp White, Light Neutral, Colourful Teacher Cards, Red/Green semantic indicators)
- **Database:** Room 2.6.1 + SQLite (22 entities with foreign keys, indexes, transactions, and non-destructive migration support)
- **Concurrency:** Kotlin Coroutines & StateFlow / Flow
- **Navigation:** Navigation Compose with First-Time Setup Gate & 9-item Hamburger Drawer
- **Background Tasks:** WorkManager (`DailyReminderWorker`)
- **PDF & Printing:** Android `PdfDocument`, Storage Access Framework (`CreateDocument` / `OpenDocument`), `FileProvider`, and `PrintManager`
- **Security:** PBKDF2-HMAC-SHA256 (`120,000` iterations + `SecureRandom` 16-byte salt) local School Admin password hashing
- **SDK Targets:** `minSdk = 26` (Android 8.0+), `compileSdk = 34`, `targetSdk = 34`, Java 17

---

## Package Structure (`com.pbschool.routine`)

- `model/` — Domain enums (`TeacherRoleType`, `AppointmentGroup`, `SubjectCategory`, etc.) and UI/engine models
- `database/` — `AppDatabase`, `Converters`, `Entities` (22 tables), `Daos`
- `data/` — `DefaultSubjectsCatalog` (Indian & West Bengal subjects across Primary, Arts, Science, Commerce, General, Languages, Computer, PE, Drawing)
- `security/` — `PasswordHasher`, `AdminSessionManager`
- `repository/` — `AuthRepository`, `SchoolRepository`, `TeacherRepository`, `SubjectRepository`, `RoutineRepository`, `AttendanceSubstituteRepository`
- `routine/` — `RoutineValidator` (central 16+ rule validator), `AutoRoutineGenerator`
- `substitute/` — `SubstituteRanker` (multi-absence aware scoring engine)
- `notification/` — `WhatsAppNotificationManager`, `DailyReminderWorker`
- `pdf/` — `RoutinePdfGenerator` (6 report modes), `PdfPrintAndSaveHelper`
- `backup/` — `BackupManager` (offline JSON backup & transactional restore)
- `viewmodel/` — MVVM ViewModels + `AppViewModelFactory`
- `navigation/` — `PBSchoolRoutineRoot`
- `ui/` — `theme/Theme.kt`, `components/CommonComponents.kt`, and all Jetpack Compose screens

---

## WhatsApp Teacher Group Capability & Limitations

- Standard consumer WhatsApp groups do **not** offer a public automated REST API to push messages directly without user interaction.
- **Default Reliable Workflow:** When the School Admin confirms a substitute assignment or confirms sending the HT/TIC Daily Class Chart, PB School Routine formats the complete message and opens WhatsApp (`com.whatsapp` / `com.whatsapp.w4b`) via Android's official `ACTION_SEND` Intent so the Admin selects the configured Teacher Group and sends it in one tap.
- **Optional Official WhatsApp Business Cloud API:** If the school has an official Meta WhatsApp Business Cloud API account, the Admin can enable it in School Profile and provide the Phone Number ID, Business Recipient ID, and runtime Bearer token (never hardcoded in source code).
- Individual WhatsApp messages are **never** sent by default.

---

## Build & Installation Instructions

### 1. Open in Android Studio
1. Extract `PB_School_Routine_v1.0.zip` so the root folder contains `build.gradle.kts`, `settings.gradle.kts`, `app/`, and `gradle/`.
2. Open **Android Studio** (Koala / Ladybug or newer) and select **Open** on the extracted folder.
3. Ensure **JDK 17** is configured under **Settings > Build, Execution, Deployment > Build Tools > Gradle**.
4. Wait for Gradle Sync to complete (Android Studio automatically initializes Gradle 8.7).
5. Connect an Android device (Android 8.0+ / API 26+) or start an Android Emulator, then click **Run (`app`)**.

### 2. Command Line Build (Debug APK)
```bash
# If gradle-wrapper.jar is not yet present locally:
gradle wrapper --gradle-version 8.7
chmod +x gradlew

# Build Debug APK
./gradlew assembleDebug

# Output APK path:
# app/build/outputs/apk/debug/app-debug.apk
```

### 3. Build Signed Release APK or Play Store AAB
1. Generate a release keystore (keep this private and never commit it to Git):
   ```bash
   keytool -genkey -v -keystore pb-school-release.jks \
     -keyalg RSA -keysize 2048 -validity 10000 -alias pb_school_key
   ```
2. Configure signing in `app/build.gradle.kts` via environment variables or local `keystore.properties` (excluded from Git):
   - `signingConfigs { create("release") { storeFile = file(...); storePassword = System.getenv("KEYSTORE_PASSWORD"); keyAlias = ...; keyPassword = System.getenv("KEY_PASSWORD") } }`
   - Attach `signingConfig = signingConfigs.getByName("release")` inside `buildTypes { release { ... } }`.
3. Build signed APK or Android App Bundle (`.aab`) for Google Play Store:
   ```bash
   ./gradlew assembleRelease
   ./gradlew bundleRelease
   ```
   - Release APK: `app/build/outputs/apk/release/app-release.apk`
   - Play Store AAB: `app/build/outputs/bundle/release/app-release.aab`

### 4. GitHub Actions CI Build
The included `.github/workflows/android-build.yml` runs on `ubuntu-latest`, configures JDK 17 + Android SDK + Gradle 8.7, runs `./gradlew testDebugUnitTest`, builds `./gradlew assembleDebug`, and uploads `pb-school-routine-v1.0-debug-apk` as a downloadable workflow artifact.
