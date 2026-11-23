# UbiFocused

**UbiFocused** is a context-aware focus companion for Android built with **Kotlin**, **Jetpack Compose**, **MVVM**, and **Room**. Rather than relying on manual start/stop buttons or loud notifications, it senses physical device posture and surrounding environment to start, pause, complete, and record focus sessions automatically.

---

## Purpose & Core Experience

Distraction during deep work often comes from picking up a phone out of habit or getting tangled in manual timer controls. **UbiFocused** removes that friction by turning physical desk placement into the primary interface:

* **Smart Focus Mode:** Toggle autonomous context tracking on or off, and optionally choose a focus target (`15m`, `25m`, `45m`, or `Open` stopwatch mode).
* **Zero-Tap Session Lifecycle:** Placing the phone flat and face-down on a desk begins or resumes a focus session; lifting it pauses the timer and logs an interruption; reaching a set target triggers a subtle vibration alarm until picked up.
* **Automatic & Manual Logging:** Sessions are recorded automatically into local storage when **Smart Focus Mode** is turned off (with elapsed time) or when a timed goal finishes and the device is lifted, alongside a live **History** view with aggregate totals.
* **Hidden Developer Diagnostics:** Tapping the primary status card three times reveals a **Developer Diagnostics** bar (`Sim Flat`, `Sim Lift`, `Log Session`) for testing state transitions without moving the device.

---

## How It Is Ubiquitous & Context-Aware

In ubiquitous computing (Ubicom), software adapts quietly to the user's physical context instead of demanding constant screen attention:

1. **Multi-Sensor Context Fusion (`UbicomSensorEngine`):**
   * **Desk Orientation (Accelerometer):** Applies a low-pass filter (`alpha = 0.8f`) to steady gravity vectors and checks for face-down inversion (`Z < -7.5 m/s²` with `|X| < 3.5` and `|Y| < 3.5`). A 4-reading debounce check prevents brief desk bumps or accidental tilts from triggering false starts.
   * **Surface Occlusion (Proximity + Ambient Light):** Combines proximity readings with ambient light (`< 15 lx`) so flat face-down detection stays reliable even on modern phones that lack a dedicated top-bezel infrared proximity sensor.
   * **Pickup Detection:** Detects when the device is lifted or tilted out of flat desk orientation (`Z > -3.0f` or `|X| > 5.0f` or `|Y| > 5.0f`).
2. **Autonomous State Transitions (`FocusViewModel`):**
   * Moves smoothly across `INACTIVE`, `READY`, `FOCUSED`, `INTERRUPTED`, and `GOAL_REACHED` based on physical cues and timer progress, surviving screen rotations via `AndroidViewModel` and `StateFlow`.
3. **Hidden HCI via Haptics:**
   * Communicates state changes through distinct tactile patterns—a double-pulse confirmation when focus begins, a triple-pulse cue on premature pickup, and a repeating pulse when a target timer finishes (with a 60-second safety stop if the phone is left unattended).

---

## Android APIs & Architecture Breakdown

* **Jetpack Compose & Material 3:** Builds the UI reactively (`DashboardScreen`, `HistoryScreen`, `UbiFocusedAppShell`), adapting between Portrait and Landscape layouts and using `HorizontalPager` for swipeable navigation between **Live Focus** and **History**.
* **Lifecycle & ViewModel (`AndroidViewModel`, `StateFlow`, Coroutines):** Keeps timer ticks, sensor state evaluation, and database writes off the UI thread while preserving session state across configuration changes. Sensors register in `onResume()` using `SENSOR_DELAY_UI` and unregister in `onPause()` to save battery.
* **Android Sensor Framework (`SensorManager`, `SensorEventListener`):** Reads `TYPE_ACCELEROMETER`, `TYPE_PROXIMITY`, and `TYPE_LIGHT` without requiring runtime permission prompts.
* **Vibrator / VibrationEffect API:** Uses `VibratorManager` on Android 12+ (API 31+) with a fallback to `Vibrator` on older versions, driven by the install-time `VIBRATE` permission in `AndroidManifest.xml`.

---

## Room Persistence Implementation

Session history is stored locally in SQLite using **Room** (`2.6.1` + KSP):

* **Entity (`FocusSessionEntity`):** Maps each session to the `focus_sessions` table with `id` (primary key), `timestamp`, `durationSeconds`, `durationFormatted`, `interruptions`, and `triggerSummary`.
* **DAO (`FocusDao`):** Exposes `getAllSessions(): Flow<List<FocusSessionEntity>>` ordered newest-first (`ORDER BY id DESC`), plus `suspend fun insertSession(...)` and `suspend fun clearAllSessions()`.
* **Database (`FocusDatabase`):** Provides a thread-safe singleton instance (`ubifocused_database`) via `Room.databaseBuilder(...)` with `exportSchema = false`.
* **Reactive UI Sync:** `FocusViewModel` collects `focusDao.getAllSessions()` inside `viewModelScope` and maps entities into `SessionLogEntry` models inside `FocusUiState`, updating the **History** tab and summary totals automatically whenever a session is saved or cleared.

---

## Project Structure

* **`com.example.ubifocused/`**
  * `MainActivity.kt` — Activity entry point, sensor lifecycle bindings (`onResume`/`onPause`), haptic dispatch, and `HorizontalPager` shell.
  * `FocusViewModel.kt` — State machine (`FocusStatus`), focus timer coroutines, auto-logging logic, and Room `Flow` collection.
  * `UbicomSensorEngine.kt` — Accelerometer low-pass filter, debounced sensor fusion, and `VibrationEffect` haptic patterns.
  * `DashboardScreen.kt` — Smart Focus toggle, duration presets (`15m`/`25m`/`45m`/`Open`), fixed-size sensor cards, responsive layouts, and triple-tap Developer Diagnostics.
  * `HistoryScreen.kt` — Session summary banner and scrollable `LazyColumn` of persisted sessions.
  * `FocusSessionEntity.kt` — Room entity definition for `focus_sessions`.
  * `FocusDao.kt` — Room queries and suspend mutations.
  * `FocusDatabase.kt` — Singleton `RoomDatabase` builder.
