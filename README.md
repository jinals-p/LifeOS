# LifeOS

LifeOS is an offline-first personal productivity app for Android, built with Kotlin and Jetpack Compose. All personal data is intended to stay on the device. The project uses no cloud accounts, API keys, analytics SDKs, or network-backed product services.

## Project status

LifeOS is an offline-first Android productivity app built with Kotlin, Jetpack Compose, Material 3, Hilt, Navigation Compose, Room, Coroutines, and StateFlow. Dashboard, tasks, habits, calendar events, and reminders use local data only; there are no cloud services or API credentials.

## Technology

- AGP 9.0.1 built-in Kotlin 2.2.10, Compose compiler plugin 2.2.10, Gradle 9.3.1, JDK 17+
- Jetpack Compose with Material 3 and Navigation Compose
- Hilt dependency injection
- Room 2.8.5, Kotlin Coroutines/Flow, and AlarmManager for local reminders
- Minimum Android API 26; compile API 36 and target API 36

## Build

1. Install Android Studio with Android SDK Platform 36 and JDK 17 or newer.
2. Open this directory in Android Studio and allow Gradle sync to finish.
3. Run the `app` configuration on an emulator or device.

For a command-line setup, install Android SDK Platform 36 and Build Tools through Android Studio's SDK Manager, then use the Gradle wrapper. Keep `local.properties` local; it is ignored and contains the machine-specific SDK location.

The Gradle wrapper uses Gradle 9.3.1. Android Studio can sync and run the project directly, or use `gradlew.bat` for command-line builds.

## Architecture

The app is organized by shared core services, feature screens, and data/domain boundaries under `app/src/main/java/com/lifeos`:

```text
com.lifeos
├── core/
│   ├── common/           # Shared UI primitives
│   ├── database/         # Room database dependency injection
│   ├── designsystem/     # Colors, typography, shapes, spacing, components
│   ├── di/               # Hilt modules
│   ├── reminders/        # AlarmManager and notification receivers
│   └── navigation/       # Destinations and app navigation
├── feature/
│   ├── dashboard/        # Dashboard route, state, ViewModel and preview samples
│   ├── tasks/
│   ├── calendar/
│   ├── habits/
│   └── settings/
├── data/
│   ├── local/            # Room entities, converters, DAOs, database
│   └── repository/       # Domain repository implementations
└── domain/
    ├── model/            # Platform-independent models
    └── repository/       # Repository contracts
```

Feature ViewModels expose immutable `StateFlow` UI state, and Composables render state and emit actions. Room database name: `lifeos_database`. Instants, local dates, and optional local reminder times use explicit converters. Habit completion has a cascading foreign key and a unique habit/date index; repeated completion updates the same date record. Migration 1→2 adds the optional preferred habit reminder time without deleting existing records. Habit streak and completion-rate calculations live in the domain layer and account for selected weekdays. Calendar task entries are derived from task data and are never copied to the event table.

## Implemented features

- Room-backed task creation, editing, deletion, completion, filtering, search, and dashboard progress.
- Room-backed habit creation, editing, deletion, pause/resume, weekday schedules, optional preferred reminder time, completion history, weekly/monthly analytics, streaks, and a monthly history calendar.
- Monthly calendar with task/event agenda, event CRUD, and task completion/navigation.
- Locally stored reminders scheduled with AlarmManager, notification channels, permission handling, and reboot rescheduling.
- Five-section bottom navigation and light/dark Material 3 themes.

## Build and tests

Open the project in Android Studio or run:

```powershell
.\gradlew.bat clean assembleDebug assembleRelease testDebugUnitTest lint compileDebugAndroidTestKotlin
```

Unit tests cover task/repository flows, task and calendar logic, habit analytics, and reminder scheduling/state. Instrumented Room/migration and Compose navigation tests are under `app/src/androidTest`; execute them with a connected Android device or emulator using `connectedDebugAndroidTest`. Notification timing, permission prompts, and reboot handling also require device/emulator verification.

The release variant is minified and intentionally has no checked-in signing credentials. Create a release signing configuration locally through Android Studio or a private Gradle properties file; never commit keystores or passwords.

## Development phases

1. Project setup, architecture, theme, and navigation — complete
2. Room database, entities, DAOs, and repositories — complete
3. Dashboard and task management — complete
4. Habit tracker — complete
5. Calendar and local reminders — complete
6. Final runtime testing, UI polish, and documentation

Each phase should build successfully before the next phase begins.

## Tests

Run unit tests with `./gradlew test` (Windows: `gradlew.bat test`). Run Room instrumented database tests on an emulator/device with `./gradlew connectedDebugAndroidTest`.

## Screenshots

No emulator/device was available during this build session, so there are no verified screenshots yet. Add real emulator captures here before publishing the repository.

## Future improvements

- Run the Compose navigation and Room instrumentation suites on supported Android versions.
- Capture screenshots in both light and dark themes.
- Add recurring task intervals and reminder recurrence rules.
- Persist the appearance preference across process restarts.

## License

This project is released under the [MIT License](LICENSE).

## Privacy

LifeOS is designed for local use. Do not add credentials or private configuration to this repository. `local.properties`, signing keys, and common secret configuration files are ignored by Git.

