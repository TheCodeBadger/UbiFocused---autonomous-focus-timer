# UbiFocused — Context-Aware Ubiquitous Focus Companion

**UbiFocused** is an ambient, context-aware Android application designed to eliminate the friction of traditional productivity timers. Rather than requiring manual screen interaction, start/stop button presses, or rigid scheduling, UbiFocused leverages multi-sensor fusion and calm haptic feedback to infer user intent directly from physical behavior—automatically initiating, pausing, and logging deep-work sessions the moment a device is placed face-down on a desk.

---

## 📱 Application Walkthrough & Screenshots

| Initial Dashboard (Idle) | Armed & Ready | Active Focus + Diagnostics |
| :---: | :---: | :---: |
|<img width="462" height="960" alt="Main_Dash" src="https://github.com/user-attachments/assets/550fb847-1094-479c-af70-99135cbc4c83" /> | <img width="462" height="962" alt="Waiting_Face_Down" src="https://github.com/user-attachments/assets/37399960-b6c4-4b2c-88df-31b9ed96819d" /> | <img width="458" height="957" alt="Focus_and_Developer_Active" src="https://github.com/user-attachments/assets/c0ce37b9-1586-4c94-8b0e-8f74c7c79350" />
 |
| **Unfocused State:** Live sensor telemetry monitors orientation, proximity, and ambient light before arming. | **Armed State:** Smart Focus Mode enabled; green halo ring signals readiness for face-down placement. | **Focused State:** Timer runs automatically upon desk placement (`0 lx`, covered proximity, face-down), with developer simulation controls visible. |

<br>

| Early Lift Interruption | Session History & Analytics |
| :---: | :---: |
| <img width="462" height="953" alt="Interrupted" src="https://github.com/user-attachments/assets/cc45ce72-264f-4639-ab4d-494514151429" />| <img width="462" height="960" alt="Log" src="https://github.com/user-attachments/assets/55c54a27-9e7b-489f-b783-86574d182dd1" />
 |
| **Interrupted State:** Lifting the device (`210 lx`, uncovered, in hand) pauses the timer and increments the interruption counter. | **History Tab:** Persisted local session logs displaying total sessions, cumulative focus time, and interruption counts. |

---

## 🌐 What Makes UbiFocused Ubiquitous?

Built around Mark Weiser’s core principles of **Ubiquitous Computing (Ubicomp)** and **Calm Technology**, UbiFocused shifts interaction away from explicit graphical manipulation toward implicit physical context:

1. **Implicit Human-Computer Interaction (iHCI):**
   Instead of tapping "Start" or "Pause," the physical gesture of turning a phone face-down on a workspace serves as the primary input command. The device understands the user's environmental context without demanding visual attention.
2. **Multi-Sensor Environmental Fusion:**
   Relying on a single sensor causes false positives (e.g., putting the phone in a pocket or a dark room). UbiFocused cross-validates **three independent hardware sensors** simultaneously to distinguish a true "face-down on desk" state from pocket storage or casual handling.
3. **Calm Technology & Eyes-Free Feedback:**
   Once placed face-down, the screen is completely obscured. UbiFocused communicates state transitions—such as session start, early lift warnings, and target duration completion—through non-intrusive **haptic vibration patterns** and subtle visual peripheral cues when picked up.
4. **Zero-Cloud Privacy & Offline Persistence:**
   All sensor fusion, state evaluation, and session logging execute locally on-device using Room persistence, ensuring instantaneous response times and complete behavioral data privacy.

---

## ⚙️ How Everything Works: Technical Architecture

### 1. Multi-Sensor Fusion Engine
UbiFocused continuously samples Android’s `SensorManager` hardware streams and normalizes them into three real-time context signals:

* **Accelerometer (`TYPE_ACCELEROMETER` / Gravity Vector):** Evaluates the $Z$-axis gravitational acceleration ($g \approx -9.81\text{ m/s}^2$). When $Z < -9.0\text{ m/s}^2$ with minimal lateral tilt on the $X$ and $Y$ axes, the device is classified as **Face-Down (Flat)**.
* **Proximity Sensor (`TYPE_PROXIMITY`):** Detects physical surface occlusion (`distance < maximumRange`), confirming the screen is resting flush against a solid surface (**Covered / Desk**) rather than suspended or held.
* **Ambient Light Sensor (`TYPE_LIGHT`):** Measures illuminance in lux ($\text{lx}$). When resting face-down on a desk, ambient light drops near `0 lx`–`2 lx`. Lifting the device exposes the sensor to room lighting (`> 50 lx`), providing immediate lift detection.

> **Composite Trigger Rule:**  
> `isFocused = isSmartFocusEnabled && isFaceDown && isProximityCovered && (ambientLux <= LUX_THRESHOLD)`

### 2. Finite State Machine (FSM)
The focus engine operates as a deterministic state machine managed inside a reactive ViewModel:

1. **`UNFOCUSED` (Idle):** Smart Focus Mode is toggled off. Sensors display live telemetry for calibration, but no timer or logging logic is active.
2. **`READY` (Armed):** The user enables **Smart Focus Mode** and selects a target interval (`15m`, `25m`, `45m`, or `Open` stopwatch mode). The UI displays a green circular ring awaiting physical placement.
3. **`FOCUSED` (Active Session):** All three sensor thresholds are satisfied. The elapsed timer increments every second, a subtle green indicator pulses at the top of the dial, and a confirmation haptic pulse fires.
4. **`INTERRUPTED` (Lifted Early):** If the user picks up the phone (`In Hand`, `Uncovered`, elevated `lx`) before completing the session or toggling Smart Focus off:
   * The timer immediately pauses.
   * The `Interruptions` counter increments by `1`.
   * The ring shifts to muted amber with the prompt *"Lifted early • Place face-down to resume"*.
   * Placing the phone back face-down seamlessly resumes the active session.
5. **`LOGGED` (Completed):** Turning off Smart Focus Mode (or triggering a manual log) commits the session duration, timestamp, target mode, and total interruption count to local storage.

### 3. Built-In Developer & Emulator Diagnostics
Because standard Android emulators and desktop debugging setups cannot easily be flipped upside-down onto a physical desk, UbiFocused includes an integrated **Diagnostics Bar** at the bottom of the Live Focus view:
* **`Sim Flat`:** Injects synthetic face-down accelerometer, covered proximity, and `0 lx` light readings to test automatic session startup.
* **`Sim Lift`:** Simulates picking the device up (`In Hand`, `Uncovered`, `210 lx`) to verify interruption detection and pause behavior.
* **`Log Session`:** Forces immediate persistence of the current test session into the Room database for verifying analytics calculations in the **History** tab.

### 4. Local Persistence & Session Analytics
Recorded sessions are stored locally using **Android Room (SQLite)** and surfaced reactively via Kotlin `StateFlow` in the **History** tab:
* **Summary Metrics Card:** Aggregates total completed `Sessions`, cumulative `Total Focus` minutes, and lifetime `Interruptions`.
* **Session Audit Trail:** Lists individual sessions chronologically with exact duration (`00m 08s`), completion timestamp (`14:49 • 23 Nov`), trigger source (physical sensor vs. simulated diagnostic), and per-session interruption counts, alongside a `Clear Log` action.

---

## 🛠️ Tech Stack

* **Language:** Kotlin
* **UI Framework:** Jetpack Compose (Material 3) with a custom dark-mode palette (`#141210` obsidian background, `#F19A0B` amber accents, `#FAF8F5` off-white typography)
* **Architecture:** MVVM (Model-View-ViewModel) with unidirectional data flow (`StateFlow`)
* **Hardware Integration:** Android `SensorManager` (`TYPE_ACCELEROMETER`, `TYPE_PROXIMITY`, `TYPE_LIGHT`)
