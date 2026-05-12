# Project Plan

Logcat AI: An Android app for reading, filtering, and exporting logcat logs directly on the device. Features real-time streaming, regex filtering/search, compact view, and ADB permission guidance.

## Project Brief

# Project Brief: Logcat AI

**Logcat AI** is a professional-grade Android utility designed for developers to monitor, filter, and capture system logs directly on their devices. It provides a polished, high-performance interface for real-time debugging without the need for a persistent workstation connection.

### Features
* **Real-time Log Streaming & Advanced Filtering:** View live device logs with the ability to filter by priority (Verbose to Error), tag, package name, or process ID. Includes full **Regex support** for complex filtering needs.
* **Session Recording & Export:** Capture specific debugging sessions and export them as plain text files. Seamlessly share logs via email, messaging apps, or cloud storage for external analysis.
* **Powerful Search & Highlighting:** Locate issues instantly with a high-performance search engine that supports regex and provides visual highlighting of matches within the log stream.
* **Compact Scanning Mode:** Toggle between a detailed view and a high-density "Compact View" that optimizes screen real estate, allowing developers to scan thousands of lines efficiently.
* **Permission & ADB Integration:** Built-in guidance for granting the necessary `READ_LOGS` permission, featuring a quick-copy command for ADB setup.

### High-Level Technical Stack
* **Language:** Kotlin
* **UI Framework:** Jetpack Compose with Material Design 3
* **Navigation:** Jetpack Navigation 3 (State-driven architecture)
* **Adaptive Strategy:** Compose Material Adaptive (Optimized for Foldables, Tablets, and Phones)
* **Concurrency:** Kotlin Coroutines & Flow (For non-blocking, real-time log processing)
* **Architecture:** MVVM (Model-View-ViewModel) with state-driven UI updates
* **File I/O:** Android Storage Access Framework (For secure log exporting)

## Implementation Steps
**Total Duration:** 25m 56s

### Task_1_Core_Setup_Permissions: Set up the core project architecture using MVVM and Navigation 3. Implement the `READ_LOGS` permission check and a guidance screen that provides the ADB command for users to grant the permission manually, including a 'Copy to Clipboard' feature.
- **Status:** COMPLETED
- **Updates:** Implemented Navigation 3, READ_LOGS permission check, and PermissionGuidanceScreen with ADB command copy functionality. Applied M3 theme, Edge-to-Edge, and created an adaptive icon. Project builds successfully.
- **Acceptance Criteria:**
  - Navigation 3 is correctly configured
  - READ_LOGS permission check is implemented
  - Permission guidance screen displays the ADB command
  - Copy to clipboard functionality for the ADB command works
  - Project builds successfully
- **Duration:** 11m 28s

### Task_2_Log_Streaming_Basic_UI: Implement the Logcat repository using Coroutines and Flow to stream system logs in real-time. Create the main screen with a list to display logs, including basic filtering by Priority (Verbose, Debug, Info, Warning, Error), Tag, and Package Name.
- **Status:** COMPLETED
- **Updates:** Implemented LogcatRepository using Flow to stream logs. Created LogStreamScreen with real-time log list, priority filtering, and search functionality. UI is responsive and follows M3. Auto-scroll and scroll-to-bottom FAB implemented.
- **Acceptance Criteria:**
  - Logs stream in real-time to the UI
  - Filtering by log level (Priority) works
  - Filtering by Tag and Package Name works
  - UI remains responsive during high log volume
  - App does not crash
- **Duration:** 1m 14s

### Task_3_Advanced_Search_Density: Implement advanced search functionality with Regex support and visual highlighting of matches. Add a 'Compact View' toggle that optimizes screen real estate for high-density log scanning.
- **Status:** COMPLETED
- **Updates:** Implemented Regex search with a dedicated toggle. Integrated visual highlighting using AnnotatedString for search matches. Added a 'Compact View' mode that optimizes layout density. Redesigned Filter Bottom Sheet to include view settings.
- **Acceptance Criteria:**
  - Regex search works correctly
  - Search matches are highlighted in the log stream
  - Compact View toggle changes the list item density effectively
  - Filtering and search work together seamlessly
- **Duration:** 1m 4s

### Task_4_Recording_Export_Sharing: Develop the session recording feature to capture logs over time. Implement log exporting to plain text files using the Storage Access Framework and add functionality to share these logs via external apps.
- **Status:** COMPLETED
- **Updates:** Implemented session recording with a blinking indicator. Added export functionality using Storage Access Framework and a share intent for sending logs to external apps. UI updated with Recording, Save, and Share actions in the top bar.
- **Acceptance Criteria:**
  - Session recording starts, stops, and stores logs accurately
  - Logs are exported as .txt files via Storage Access Framework
  - Share intent opens and successfully passes the log file
  - Exported files contain the expected log data
- **Duration:** 1m 5s

### Task_5_Polish_Adaptive_Verify: Apply a vibrant Material 3 color scheme and theme. Implement adaptive layouts for different screen sizes (phones, tablets, foldables). Create a custom adaptive app icon. Perform a final run to verify stability and requirement alignment.
- **Status:** COMPLETED
- **Updates:** Material 3 vibrant color scheme and dark/light themes applied. App UI adapts to different screen sizes and orientations using ListDetailPaneScaffold. Adaptive app icon correctly implemented. Final build passes and app is stable. Verified by critic agent.
- **Acceptance Criteria:**
  - Material 3 vibrant color scheme and dark/light themes applied
  - App UI adapts to different screen sizes and orientations
  - Adaptive app icon is correctly implemented
  - Final build passes and app is stable (no crashes)
  - All project requirements are met and verified by critic
- **Duration:** 11m 5s

