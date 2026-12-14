# Architecture

## Dependency direction

`feature presentation → domain ← data`. The `core` package contains shared UI, navigation, DI, and platform integration boundaries. Each `feature` owns its screens and ViewModels. The domain layer defines app rules, models, use cases, and repository interfaces. The data layer provides Room-backed implementations and maps database records to domain models. Domain and feature presentation code should not import Room types.

## Offline data flow

Room (`lifeos_database`) is the primary and only source of user data. Entities and DAOs live under `data.local`; repositories map those records to domain models and implement interfaces under `domain.repository`. DAOs expose `Flow`; repositories expose domain-level `Flow`; ViewModels combine those streams into `StateFlow` UI state. Habit completions have a cascading foreign key and a unique `(habitId, completionDate)` index; recording validates the parent and inserts within a Room transaction. Calendar task entries are projected from task data and are not copied to the calendar table. User actions are dispatched to ViewModels and domain rules rather than implemented as business logic in Composables.

## Notifications

Reminders are stored locally and scheduled with AlarmManager. The app uses exact alarms when the user has granted special exact-alarm access; otherwise it falls back to `setAndAllowWhileIdle` and explains that delivery may be delayed. Exact-alarm access is optional and is never requested automatically; the user can open the system access page from the calendar reminders section. Android 13+ notification permission is requested in response to adding or enabling a reminder. A boot/package replacement receiver restores future enabled alarms, while stable PendingIntent and notification IDs plus persisted delivery markers prevent duplicate alerts.

## Current phase

Phases 1–5 are implemented: application foundation and design system; Room schema and repositories; task/dashboard flows; schedule-aware habit tracking; and calendar events with local reminder scheduling. Instrumented Room and alarm behavior tests require an emulator or connected device to execute.
