# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run

```bash
# Assemble debug APK
./gradlew assembleDebug

# Install and run on connected device/emulator
./gradlew installDebug

# Run unit tests
./gradlew test

# Run a single unit test class
./gradlew test --tests "com.patrick.logcatai.ExampleUnitTest"

# Run instrumented tests (requires connected device)
./gradlew connectedAndroidTest

# Lint
./gradlew lint
```

The app requires `READ_LOGS` permission which cannot be granted via normal runtime dialogs — it must be granted via ADB:
```bash
adb shell pm grant com.patrick.logcatai android.permission.READ_LOGS
```

## Architecture

MVVM with a single `Activity` + Jetpack Compose. No dependency injection framework — ViewModels are instantiated via `viewModel()` and the repository is constructed directly inside the ViewModel.

**Navigation:** Navigation 3 (`androidx.navigation3`) with a type-safe `sealed interface Route : NavKey` (`ui/navigation/Routes.kt`). The back stack starts at `Route.PermissionGuidance`; once permission is confirmed the screen pushes `Route.LogStream`. There are only two screens.

**Data flow:**
1. `LogcatRepository` spawns a `logcat -v threadtime` process and emits parsed `LogEntry` objects as a `Flow<LogEntry>` on `Dispatchers.IO`.
2. `LogStreamViewModel` collects into `allLogs: MutableStateFlow<List<LogEntry>>` (capped at 2,000 entries), then uses `combine()` to produce a filtered `LogStreamUiState` exposed as `StateFlow`.
3. `LogStreamScreen` collects `uiState` via `collectAsStateWithLifecycle()` and renders with `ListDetailPaneScaffold` for adaptive phone/tablet/foldable layout.

**Key known limitation:** `LogEntry.packageName` is always `"Unknown"` for all PIDs except the app itself — `ActivityManager.getRunningAppProcesses()` is not yet wired up, so the package filter in the UI is effectively inert for external processes.

**Performance:** `JankStats` is initialized in `MainActivity` and tracks frame timing. `LogStreamScreen` annotates scroll state via `PerformanceMetricsState` so jank frames include "LogList:Scrolling" context in logs.

## Key Files

| File | Purpose |
|---|---|
| `data/model/LogEntry.kt` | `LogEntry` data class + `LogPriority` enum (chars V/D/I/W/E/F/S/U) |
| `data/repository/LogcatRepository.kt` | Spawns logcat process, parses threadtime format with regex |
| `ui/viewmodel/LogStreamViewModel.kt` | All filtering logic, recording state, `allLogs` buffer |
| `ui/screens/LogStreamScreen.kt` | Main screen — list pane, detail pane, filter sheet, search bar |
| `ui/screens/PermissionGuidanceScreen.kt` | ADB command display with copy-to-clipboard |

## Dependencies of Note

- **Navigation 3** (`androidx.navigation3` v1.0.1) — not the standard `androidx.navigation:navigation-compose`; API is different (back stack is a `MutableList<NavKey>`, entries use `entryProvider { entry<Route> {} }`)
- **Adaptive layout** (`androidx.compose.material3.adaptive` v1.3.+) — `ListDetailPaneScaffold` + `rememberListDetailPaneScaffoldNavigator`
- **Room** and **Retrofit/Moshi/OkHttp/CameraX/DataStore/Coil** are declared as dependencies but not yet used in the app source — they are scaffolded for future features
- **Accompanist Permissions** for `READ_LOGS` runtime check
