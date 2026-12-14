# Contributing to LifeOS

Thanks for helping improve LifeOS. Keep changes focused, offline-first, and compatible with the existing Kotlin, Compose, Room, and MVVM architecture.

## Before submitting

1. Check the issue tracker or open a discussion for large changes.
2. Create a branch for your change.
3. Keep user data local. Do not add analytics, authentication, remote APIs, cloud backup, or SDKs that require credentials.
4. Add or update tests for domain rules, repository behavior, ViewModel state, database migrations, and important UI flows as appropriate.
5. Update the README or architecture notes when behavior or setup changes.

## Local verification

Use JDK 17 and Android SDK Platform 36. Run:

```shell
./gradlew clean assembleDebug assembleRelease testDebugUnitTest lint compileDebugAndroidTestKotlin
```

On Windows, use `gradlew.bat` with the same task names. Run `connectedDebugAndroidTest` with a connected emulator/device for Room and UI instrumentation tests.

## Code guidelines

- Keep database access behind repository interfaces.
- Keep composables focused on rendering state and emitting user actions.
- Use lifecycle-aware collection and immutable UI state.
- Preserve migration history; never use destructive migration fallback for user data.
- Handle notification permission denial and inexact alarm fallback visibly.
- Avoid committing generated build outputs, local SDK paths, signing keys, credentials, or private data.

## Pull requests

Describe the user-visible change, architectural impact, and test commands/results. Include screenshots for UI changes when they can be captured on a device. Mention any checks that need device validation.
