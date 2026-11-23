package com.example.ubifocused

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Consumer-friendly states representing the user's current focus lifecycle.
 */
enum class FocusStatus {
    INACTIVE,       // Smart Focus Mode switch is turned off
    READY,          // Smart Focus is on; waiting for user to place phone face-down
    FOCUSED,        // Device is face-down on desk; focus session timer is actively running
    INTERRUPTED,    // Device was lifted mid-session before reaching the target time
    GOAL_REACHED    // Target focus duration completed; haptic alarm pulsing until pickup
}

/**
 * UI-layer representation of a completed focus session retrieved from Room.
 */
data class SessionLogEntry(
    val id: Long,
    val timestamp: String,
    val durationSeconds: Int,
    val durationFormatted: String,
    val interruptions: Int,
    val triggerSummary: String
)

/**
 * Single source of truth holding all reactive UI state for UbiFocused.
 */
data class FocusUiState(
    val isSmartFocusEnabled: Boolean = false,
    val currentStatus: FocusStatus = FocusStatus.INACTIVE,
    val targetMinutes: Int = 25, // Default 25-minute Pomodoro preset; 0 = Open stopwatch mode
    val postureText: String = "In Hand\n(Active)",
    val proximityText: String = "Uncovered\n(Open)",
    val lightText: String = "240 lx",
    val elapsedSeconds: Int = 0,
    val interruptionCount: Int = 0,
    val sessionHistory: List<SessionLogEntry> = emptyList()
)

/**
 * MVVM ViewModel surviving configuration changes (screen rotations).
 * Coordinates timer coroutines, hardware sensor evaluations, haptic feedback events,
 * and Room database persistence.
 */
class FocusViewModel(application: Application) : AndroidViewModel(application) {

    private val focusDao = FocusDatabase.getDatabase(application).focusDao()

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var alarmSafetyJob: Job? = null
    private var isSimulationOverride: Boolean = false

    init {
        // Observe Room Flow continuously so HistoryScreen updates automatically on insert/clear
        viewModelScope.launch {
            focusDao.getAllSessions().collect { entityList ->
                val domainList = entityList.map { entity ->
                    SessionLogEntry(
                        id = entity.id,
                        timestamp = entity.timestamp,
                        durationSeconds = entity.durationSeconds,
                        durationFormatted = entity.durationFormatted,
                        interruptions = entity.interruptions,
                        triggerSummary = entity.triggerSummary
                    )
                }
                _uiState.update { it.copy(sessionHistory = domainList) }
            }
        }
    }

    /**
     * Updates the desired focus duration preset (e.g., 15, 25, 45 minutes, or 0 for Open mode).
     * Only adjustable while not actively in the middle of a timed session.
     */
    fun setTargetMinutes(minutes: Int) {
        if (_uiState.value.currentStatus == FocusStatus.FOCUSED) return
        _uiState.update { it.copy(targetMinutes = minutes) }
    }

    /**
     * Toggles Smart Focus Mode on or off.
     * Automatically logs the session to Room if the user disengages Smart Focus Mode
     * after accumulating any elapsed focus time.
     */
    fun setSmartFocusEnabled(enabled: Boolean, onCancelHaptics: () -> Unit) {
        if (!enabled) {
            onCancelHaptics()
            // Automatically record the session if the user spent time focusing before toggling off
            if (_uiState.value.elapsedSeconds > 0) {
                saveSessionToDatabase(completionReason = "Auto-Logged on Smart Focus Off")
            }
            stopTimer()
            alarmSafetyJob?.cancel()
            isSimulationOverride = false

            _uiState.update { current ->
                current.copy(
                    isSmartFocusEnabled = false,
                    currentStatus = FocusStatus.INACTIVE,
                    elapsedSeconds = 0,
                    interruptionCount = 0
                )
            }
        } else {
            isSimulationOverride = false
            _uiState.update { current ->
                current.copy(
                    isSmartFocusEnabled = true,
                    currentStatus = FocusStatus.READY,
                    elapsedSeconds = 0,
                    interruptionCount = 0
                )
            }
        }
    }

    /**
     * Developer Test Bench helper: Simulates placing the device face-down on a desk.
     * Returns true if the state transitioned into FOCUSED so the caller can trigger start haptics.
     */
    fun simulateFaceDown(onTargetReached: () -> Unit, onSafetyTimeout: () -> Unit): Boolean {
        val current = _uiState.value
        if (!current.isSmartFocusEnabled || current.currentStatus == FocusStatus.FOCUSED) return false

        isSimulationOverride = true
        _uiState.update {
            it.copy(
                currentStatus = FocusStatus.FOCUSED,
                postureText = "Face-Down\n(Simulated)",
                proximityText = "Covered\n(Desk)",
                lightText = "0 lx"
            )
        }
        startTimer(onTargetReached, onSafetyTimeout)
        return true
    }

    /**
     * Developer Test Bench helper: Simulates lifting the device off the desk.
     * If the goal was already reached, dismisses the alarm and auto-logs the completed session.
     * Otherwise, pauses the timer and records an interruption.
     */
    fun simulatePickup(onCancelHaptics: () -> Unit): Boolean {
        val current = _uiState.value
        if (!current.isSmartFocusEnabled) return false

        if (current.currentStatus == FocusStatus.GOAL_REACHED) {
            onCancelHaptics()
            alarmSafetyJob?.cancel()
            isSimulationOverride = false
            saveSessionToDatabase(completionReason = "Goal Completed (${current.targetMinutes}m)")
            _uiState.update {
                it.copy(
                    currentStatus = FocusStatus.READY,
                    postureText = "In Hand\n(Simulated)",
                    proximityText = "Uncovered\n(Open)",
                    lightText = "210 lx",
                    elapsedSeconds = 0,
                    interruptionCount = 0
                )
            }
            return false // No warning buzz needed; goal was completed cleanly
        }

        if (current.currentStatus != FocusStatus.FOCUSED) return false

        isSimulationOverride = true
        stopTimer()
        _uiState.update {
            it.copy(
                currentStatus = FocusStatus.INTERRUPTED,
                postureText = "In Hand\n(Simulated)",
                proximityText = "Uncovered\n(Open)",
                lightText = "210 lx",
                interruptionCount = it.interruptionCount + 1
            )
        }
        return true
    }

    /**
     * Evaluates real-time physical sensor snapshots from UbicomSensorEngine.
     * Returns a haptic command code:
     *   0 = No haptic action
     *   1 = Trigger focus start confirmation pulse
     *   2 = Trigger premature interruption warning buzz
     *   3 = Dismiss completion alarm (user picked up device after goal reached)
     */
    fun onHardwareContextUpdated(
        snapshot: HardwareContextSnapshot,
        onTargetReached: () -> Unit,
        onSafetyTimeout: () -> Unit
    ): Int {
        if (isSimulationOverride) return 0

        val current = _uiState.value
        _uiState.update {
            it.copy(
                postureText = snapshot.postureLabel,
                proximityText = snapshot.proximityLabel,
                lightText = snapshot.lightLabel
            )
        }

        if (!current.isSmartFocusEnabled) return 0

        // Case 1: User picks up phone after target timer finished -> dismiss alarm & auto-log session
        if (snapshot.isPickedUp && current.currentStatus == FocusStatus.GOAL_REACHED) {
            alarmSafetyJob?.cancel()
            saveSessionToDatabase(completionReason = "Goal Completed (${current.targetMinutes}m)")
            _uiState.update {
                it.copy(
                    currentStatus = FocusStatus.READY,
                    elapsedSeconds = 0,
                    interruptionCount = 0
                )
            }
            return 3
        }

        // Case 2: Device placed flat face-down -> begin or resume focus session
        if (snapshot.isFaceDownOnDesk &&
            (current.currentStatus == FocusStatus.READY || current.currentStatus == FocusStatus.INTERRUPTED)
        ) {
            _uiState.update { it.copy(currentStatus = FocusStatus.FOCUSED) }
            startTimer(onTargetReached, onSafetyTimeout)
            return 1
        }

        // Case 3: Device lifted before target time -> pause timer & increment interruption count
        if (snapshot.isPickedUp && current.currentStatus == FocusStatus.FOCUSED) {
            stopTimer()
            _uiState.update {
                it.copy(
                    currentStatus = FocusStatus.INTERRUPTED,
                    interruptionCount = it.interruptionCount + 1
                )
            }
            return 2
        }

        return 0
    }

    /**
     * Manual session logging trigger (used by Developer Diagnostics or manual finish).
     */
    fun completeAndLogSession(onCancelHaptics: () -> Unit) {
        if (!_uiState.value.isSmartFocusEnabled && _uiState.value.elapsedSeconds == 0) return

        onCancelHaptics()
        isSimulationOverride = false
        stopTimer()
        alarmSafetyJob?.cancel()

        saveSessionToDatabase(completionReason = "Manual Session Log")

        _uiState.update {
            it.copy(
                currentStatus = if (it.isSmartFocusEnabled) FocusStatus.READY else FocusStatus.INACTIVE,
                elapsedSeconds = 0,
                interruptionCount = 0
            )
        }
    }

    /**
     * Deletes all persisted focus session records from the Room database.
     */
    fun clearHistory() {
        viewModelScope.launch {
            focusDao.clearAllSessions()
        }
    }

    /**
     * Persists a formatted FocusSessionEntity into SQLite via Room asynchronously.
     */
    private fun saveSessionToDatabase(completionReason: String) {
        val current = _uiState.value
        val totalSecs = current.elapsedSeconds
        if (totalSecs <= 0) return

        val mins = totalSecs / 60
        val secs = totalSecs % 60
        val formattedTime = String.format(Locale.UK, "%02dm %02ds", mins, secs)
        val timeString = SimpleDateFormat("HH:mm • dd MMM", Locale.UK).format(Date())

        val modeLabel = if (isSimulationOverride) "Simulated: $completionReason" else completionReason

        val newEntity = FocusSessionEntity(
            id = System.currentTimeMillis(),
            timestamp = timeString,
            durationSeconds = totalSecs,
            durationFormatted = formattedTime,
            interruptions = current.interruptionCount,
            triggerSummary = modeLabel
        )

        viewModelScope.launch {
            focusDao.insertSession(newEntity)
        }
    }

    /**
     * Runs a 1-second coroutine ticker while the device is face-down.
     * Checks whether the user's selected target duration has been reached and triggers
     * the repeating haptic alarm plus a 60-second battery safety timeout.
     */
    private fun startTimer(onTargetReached: () -> Unit, onSafetyTimeout: () -> Unit) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val nextSeconds = _uiState.value.elapsedSeconds + 1
                val targetSeconds = _uiState.value.targetMinutes * 60

                if (targetSeconds > 0 && nextSeconds >= targetSeconds &&
                    _uiState.value.currentStatus == FocusStatus.FOCUSED
                ) {
                    _uiState.update {
                        it.copy(
                            elapsedSeconds = nextSeconds,
                            currentStatus = FocusStatus.GOAL_REACHED
                        )
                    }
                    stopTimer()
                    onTargetReached()

                    // Safety timeout: stop vibrating automatically after 60s if user is away from desk
                    alarmSafetyJob?.cancel()
                    alarmSafetyJob = viewModelScope.launch {
                        delay(60_000L)
                        onSafetyTimeout()
                    }
                } else {
                    _uiState.update { it.copy(elapsedSeconds = nextSeconds) }
                }
            }
        }
    }

    /**
     * Cancels the active 1-second focus timer coroutine.
     */
    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }
}