# Cvičko

Personal training plan and log: workouts built from activities, performance logging, a calendar with a traffic-light view of plan adherence, and weekly reports in Markdown. The app's user interface and content are in Slovak.

- `SPEC.md` – specification of the mobile app (Kotlin Multiplatform, Android + iOS, local data).
- `shared/` – shared app code: domain, data (Room), UI (Compose Multiplatform).
- `androidApp/` – Android application (activity, manifest).
- `iosApp/` – iOS application; the Xcode project is generated from `project.yml` with [XcodeGen](https://github.com/yonaskolb/XcodeGen).
- `server/` – the original web (browser) version (Python + SQLite, Docker). **Not production, parked for later**; a future sync backend.
- `CHANGELOG.md` – notable changes per version.
- `RELEASE.md` – releasing the Android APK to GitHub Releases.

## Mobile app

```
shared/src/commonMain/kotlin/sk/cvicko/
  domain/   targets, progression suggestions, traffic light, calendar, report, report scheduler (pure Kotlin, no DB)
  data/     Room entities (UUID, updatedAt, tombstone), DAO, seed, Repository
  ui/       App + navigation, screens Today, Calendar, Plan, Workouts, Progress, Reports
shared/src/androidMain/   database, .md sharing, WorkManager + notification
shared/src/iosMain/       MainViewController, sharing, UNUserNotificationCenter
shared/src/commonTest/    domain tests (the report is compared with the server's output character for character)
```

### Build

```bash
./gradlew :shared:testAndroidHostTest      # tests on the JVM
./gradlew :shared:iosSimulatorArm64Test    # tests on the iOS simulator (macOS)
./gradlew :androidApp:assembleDebug        # debug APK
cd iosApp && xcodegen generate && open iosApp.xcodeproj
```

The traffic-light, report and suggestion logic is ported 1:1 from `server/app/`, and the test `ReportTest.matchesServerOutput` checks it.

Automatic report: on Android, WorkManager checks once an hour whether it is due and sends a notification. iOS does not run app code at an exact time, so it schedules a local notification and the report is created the next time the app is opened.
