# Routine Tracker

Offline Android checklist app for tracking a fixed routine from April 15, 2026 to May 13, 2026.

## Features

- Date-based routine tasks with local completion tracking
- Daily tasks plus weekday and special routine tasks
- Weekly 3-day selection for LinkedIn, recruiter, visibility, and ML analysis work
- Backlog copy-forward after the app day changes
- Custom 8 AM app-day boundary
- Read-only history for non-current app dates
- Debug tools available in debug builds

## Tech Stack

- Kotlin
- Jetpack Compose
- Room
- WorkManager
- JUnit and Robolectric

## Build

```powershell
.\gradlew.bat build
```

## Test

```powershell
.\gradlew.bat test
```

## Notes

- The app is offline-first with no login or network dependency.
- Launcher icon assets are stored under `app/src/main/res/mipmap-*`.
- Routine generation rules live in `app/src/main/java/com/example/routinetracker/domain/RoutineRules.kt`.
