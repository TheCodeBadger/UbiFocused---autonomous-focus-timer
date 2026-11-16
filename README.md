# UbiFocused 

**UbiFocused** is a context-aware focus companion Android application built using Jetpack Compose, the MVVM architectural pattern, and multi-sensor fusion. Developed as part of mobile application coursework focused on ubiquitous computing (Ubicom) principles, the app transitions state autonomously based on physical device posture and environmental telemetry without requiring manual user intervention.



## Architectural Overview & Tech Stack

* **UI Framework:** Jetpack Compose (Material 3) with dynamic orientation-aware layouts (Portrait single-column / Landscape two-column split).
* **Navigation & State:** `HorizontalPager` for swipe navigation backed by an `AndroidViewModel` (`FocusViewModel`) holding an immutable `StateFlow` state container to guarantee zero state loss across configuration changes.
* **Data Persistence:** Lightweight local serialization using Android's built-in `SharedPreferences` and `JSONArray/JSONObject` storage, ensuring session history survives process death and app restarts.
* **Sensor & Haptic Engine:** Custom `UbicomSensorEngine` implementing the `SensorEventListener` interface to fuse 3-axis accelerometer gravity, virtual proximity, and ambient light thresholds.
* **Hidden HCI (Human-Computer Interaction):** Non-visual tactile feedback via Android's `VibrationEffect` API, communicating state changes through distinct custom waveform haptic patterns.



## Ubicom Principles Implemented

1. **Context-Awareness:** Continuously monitors the user's environment by fusing three distinct hardware sensor streams:
   * **Posture (3-Axis Accelerometer):** Evaluates Z-axis gravity ($Z < -7.5 \text{ m/s}^2$) combined with X/Y stability ($\vert{}X\vert{}, \vert{}Y\vert{} < 3.5$) to detect true flat desk inversion.
   * **Surface Occlusion / Proximity:** Fuses proximity values with ambient light thresholds ($< 15\text{ lx}$) to support modern Android devices (such as Samsung Galaxy flagships) lacking dedicated infrared proximity sensors on the top bezel.
   * **Ambient Light:** Tracks room lux levels in real time.
2. **Autonomous Execution:** Once armed by the user, the application transitions dynamically between states (`DISARMED` ➔ `ARMED_WAITING_FOR_DESK` ➔ `DEEP_FOCUS_ACTIVE` ➔ `CONTEXT_INTERRUPTED`) based purely on physical context rather than manual button taps.
3. **Hidden HCI:** Replaces visual or auditory notifications with subtle, tactile confirmation waveforms (a crisp double-pulse heartbeat when focus begins, and a triple-pulse warning buzz when the device is picked up mid-session).



## 📂 Project File Structure

* **`com.example.ubifocused/`**
  * `MainActivity.kt` — App shell, Scaffold container, HorizontalPager navigation, and Compose lifecycle bindings.
  * `FocusViewModel.kt` — MVVM ViewModel, business logic, session timer coroutines, and JSON SharedPreferences persistence.
  * `UbicomSensorEngine.kt` — Hardware sensor listener, low-pass filter math, and custom haptic waveform generator.
  * `DashboardScreen.kt` — Screen 1: Live telemetry, dynamic Portrait/Landscape layouts, and the simulation test bench.
  * `HistoryScreen.kt` — Screen 2: Aggregated session telemetry summary and scrollable LazyColumn history log.

