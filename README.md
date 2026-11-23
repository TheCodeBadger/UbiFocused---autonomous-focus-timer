# UbiFocused

Ubiquitous computing (Ubicom) Android focus companion built with **Kotlin**, **Jetpack Compose**, **ViewModel / StateFlow**, **Hardware Sensors & Haptics**, and **Room**[cite: 1, 2, 4, 5].

UbiFocused detects when your phone is placed face-down on a desk (fusing accelerometer gravity, proximity, and ambient light readings), starts or resumes a focus timer automatically, warns with haptic feedback if lifted early, and persists completed sessions locally in SQLite via Room[cite: 4, 5, 7, 8].

---

## Screenshots

### Current Circular Dial & Sensor UI

| Armed & Ready (`READY`) | Active Focus (`FOCUSED`) | Interrupted (`INTERRUPTED`) |
| :---: | :---: | :---: |
| ![Ready armed green ring]<img width="462" height="1000" alt="Waiting_Face_Down" src="https://github.com/user-attachments/assets/17e2d156-28e0-4083-85a7-812a9fc21331" />
[cite: 11] | ![Focused active timer arc]
<img width="462" height="1000" alt="Focus_and_Developer_Active" src="https://github.com/user-attachments/assets/f93e6522-8e0d-400f-a69a-94ce984e6326" />[cite: 12] | ![Interrupted amber ring]<img width="462" height="1000" alt="Interrupted" src="https://github.com/user-attachments/assets/29e250d4-0015-4ff7-9ee7-f3a7d798e72f" />
[cite: 13] |
| Smart Focus enabled with a breathing green ring while waiting for desk placement[cite: 11]. | Timer running (`00:04`) with progress arc, simulated desk posture (`0 lx`), and diagnostics bar[cite: 12]. | Session paused (`00:08`) with amber ring and `Interruptions: 1` after simulated pickup[cite: 13]. |

| Smart Focus Off (`UNFOCUSED`) | Recorded Session History |
| :---: | :---: |
| ![Unfocused circular dial](docs/screenshots/02-unfocused-dial.png)[cite: 10] | ![Session history tab](docs/screenshots/06-session-history.png)[cite: 14] |
| Resting state before Smart Focus is toggled on, showing `15m` target and live sensor strip[cite: 10]. | Aggregate stats (`1` session, `0m` total focus, `1` interruption) and saved session card[cite: 14]. |

### Earlier Layout Iteration (Reference)

<details>
<summary>View earlier card-based dashboard screenshot</summary>

![Earlier rectangular card dashboard](docs/screenshots/01-legacy-card-dashboard.png)[cite: 9]

Earlier layout prototype using boxed cards before moving to the circular timer dial and hairline dividers[cite: 9].

</details>

---

## Project Structure

* `MainActivity.kt` — Activity lifecycle entry point; wires `UbicomSensorEngine`, `FocusViewModel`, and `UbiFocusedAppShell` (`HorizontalPager` between `Live Focus` and `History`)[cite: 2].
* `DashboardScreen.kt` — Primary focus screen featuring the Smart Focus toggle, preset duration selector (`15m`, `25m`, `45m`, `Open`), `CircularTimerDial`, `SensorTelemetryStrip`, and triple-tap `DeveloperDiagnosticsBar`[cite: 1].
* `HistoryScreen.kt` — Displays aggregate session totals (`Sessions`, `Total Focus`, `Interruptions`), `LazyColumn` session history, and log clearing[cite: 3].
* `FocusViewModel.kt` — Manages `FocusUiState` and `FocusStatus` transitions (`INACTIVE`, `READY`, `FOCUSED`, `INTERRUPTED`, `GOAL_REACHED`), 1-second timer coroutine, 60-second completion alarm safety timeout, and Room persistence[cite: 4].
* `UbicomSensorEngine.kt` — Registers accelerometer, proximity, and ambient light sensors, applies low-pass filtering and debouncing in `evaluateContext()`, and triggers `VibrationEffect` patterns[cite: 5].
* `FocusSessionEntity.kt`, `FocusDatabase.kt`, `FocusDao.kt` — Room SQLite schema, singleton database (`ubifocused_database`), and reactive `Flow` queries on `focus_sessions`[cite: 6, 7, 8].
