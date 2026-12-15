package com.example.ubifocused

import android.app.Application
import android.os.SystemClock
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
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// States that control how the focus timer, sensors, and screen behave.
enum class FocusStatus {
    INACTIVE,       // Smart Focus switch is off
    READY,          // Smart Focus is on and waiting for the phone to be placed face-down
    FOCUSED,        // Phone is face-down on a surface and the timer is counting up
    INTERRUPTED,    // Phone was picked up before the target; timer is paused
    GOAL_REACHED    // Target reached; repeating vibration runs until pickup or safety timeout
}

// Session item shown on the History screen.
data class SessionLogEntry(
    val id: Long,
    val timestamp: String,
    val durationSeconds: Int,
    val durationFormatted: String,
    val interruptions: Int,
    val triggerSummary: String
)

// All UI state observed by the screens.
data class FocusUiState(
    val isSmartFocusEnabled: Boolean = false,
    val currentStatus: FocusStatus = FocusStatus.INACTIVE,
    val targetMinutes: Int = 25, // 0 means open-ended session with no set goal
    val postureText: String = "In Hand\n(Active)",
    val proximityText: String = "Uncovered\n(Open)",
    val lightText: String = "240 lx",
    val elapsedSeconds: Int = 0,
    val interruptionCount: Int = 0,
    val sessionHistory: List<SessionLogEntry> = emptyList()
)

/**
 * Manages focus session lifecycle states, tracks elapsed focus time using SystemClock,
 * evaluates hardware context snapshots from UbicomSensorEngine, and persists session
 * history in Room via FocusDao.
 */
class FocusViewModel(application: Application) : AndroidViewModel(application) {

    private val focusDao = FocusDatabase.getDatabase(application).focusDao()

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var accumulatedSecondsBeforeResume: Int = 0
    private var alarmSafetyJob: Job? = null
    private var focusSegmentStartElapsedMs: Long? = null

    // Ignores live sensor updates while testing with diagnostic buttons so manual states stay predictable.
    private var isSimulationOverride: Boolean = false

    init {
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

    fun setTargetMinutes(minutes: Int) {
        if (_uiState.value.currentStatus == FocusStatus.FOCUSED) return
        _uiState.update { it.copy(targetMinutes = minutes) }
    }

    fun setSmartFocusEnabled(enabled: Boolean, onCancelHaptics: () -> Unit) {
        if (!enabled) {
            onCancelHaptics()
            if (_uiState.value.elapsedSeconds > 0) {
                saveSessionToDatabase(completionReason = "Auto-Logged on Smart Focus Off")
            }
            resetSessionState(
                nextStatus = FocusStatus.INACTIVE,
                isSmartFocusEnabled = false
            )
        } else {
            resetSessionState(
                nextStatus = FocusStatus.READY,
                isSmartFocusEnabled = true
            )
        }
    }

    // Returns true when a new focus session starts so MainActivity can play the start vibration.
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

    // Returns true only when lifting the phone interrupts an active focus session.
    // Lifting after reaching the goal logs the finished session and returns to READY instead.
    fun simulatePickup(onCancelHaptics: () -> Unit): Boolean {
        val current = _uiState.value
        if (!current.isSmartFocusEnabled) return false

        if (current.currentStatus == FocusStatus.GOAL_REACHED) {
            finishGoalReachedSession(
                onCancelHaptics = onCancelHaptics,
                postureText = "In Hand\n(Simulated)",
                proximityText = "Uncovered\n(Open)",
                lightText = "210 lx"
            )
            return false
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

    // Handles live sensor updates from UbicomSensorEngine.
    // Vibration codes: 0 = none, 1 = focus started, 2 = interrupted, 3 = stop completion vibration.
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

        if (snapshot.isPickedUp && current.currentStatus == FocusStatus.GOAL_REACHED) {
            finishGoalReachedSession(onCancelHaptics = null)
            return 3
        }

        if (snapshot.isFaceDownOnDesk &&
            (current.currentStatus == FocusStatus.READY || current.currentStatus == FocusStatus.INTERRUPTED)
        ) {
            _uiState.update { it.copy(currentStatus = FocusStatus.FOCUSED) }
            startTimer(onTargetReached, onSafetyTimeout)
            return 1
        }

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

    fun completeAndLogSession(onCancelHaptics: () -> Unit) {
        if (!_uiState.value.isSmartFocusEnabled && _uiState.value.elapsedSeconds == 0) return

        onCancelHaptics()
        saveSessionToDatabase(completionReason = "Manual Session Log")

        val nextStatus = if (_uiState.value.isSmartFocusEnabled) FocusStatus.READY else FocusStatus.INACTIVE
        resetSessionState(
            nextStatus = nextStatus,
            isSmartFocusEnabled = _uiState.value.isSmartFocusEnabled
        )
    }

    fun clearHistory() {
        viewModelScope.launch {
            focusDao.clearAllSessions()
        }
    }

    private fun finishGoalReachedSession(
        onCancelHaptics: (() -> Unit)?,
        postureText: String? = null,
        proximityText: String? = null,
        lightText: String? = null
    ) {
        onCancelHaptics?.invoke()
        val targetMins = _uiState.value.targetMinutes
        saveSessionToDatabase(completionReason = "Goal Completed (${targetMins}m)")
        resetSessionState(
            nextStatus = FocusStatus.READY,
            isSmartFocusEnabled = true,
            postureText = postureText,
            proximityText = proximityText,
            lightText = lightText
        )
    }

    private fun resetSessionState(
        nextStatus: FocusStatus,
        isSmartFocusEnabled: Boolean,
        postureText: String? = null,
        proximityText: String? = null,
        lightText: String? = null
    ) {
        stopTimer()
        alarmSafetyJob?.cancel()
        alarmSafetyJob = null
        isSimulationOverride = false
        accumulatedSecondsBeforeResume = 0

        _uiState.update { current ->
            current.copy(
                isSmartFocusEnabled = isSmartFocusEnabled,
                currentStatus = nextStatus,
                postureText = postureText ?: current.postureText,
                proximityText = proximityText ?: current.proximityText,
                lightText = lightText ?: current.lightText,
                elapsedSeconds = 0,
                interruptionCount = 0
            )
        }
    }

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

    private fun startTimer(onTargetReached: () -> Unit, onSafetyTimeout: () -> Unit) {
        timerJob?.cancel()
        accumulatedSecondsBeforeResume = _uiState.value.elapsedSeconds
        focusSegmentStartElapsedMs = SystemClock.elapsedRealtime()

        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(250.milliseconds)
                val startMs = focusSegmentStartElapsedMs ?: continue
                val segmentSeconds = ((SystemClock.elapsedRealtime() - startMs) / 1000L).toInt()
                val totalElapsed = accumulatedSecondsBeforeResume + segmentSeconds
                val targetSeconds = _uiState.value.targetMinutes * 60

                if (targetSeconds in 1..totalElapsed &&
                    _uiState.value.currentStatus == FocusStatus.FOCUSED
                ) {
                    _uiState.update {
                        it.copy(
                            elapsedSeconds = targetSeconds,
                            currentStatus = FocusStatus.GOAL_REACHED
                        )
                    }
                    stopTimer()
                    onTargetReached()

                    // Stop repeating vibration after 60 seconds in case the phone is left on the desk.
                    alarmSafetyJob?.cancel()
                    alarmSafetyJob = viewModelScope.launch {
                        delay(60.seconds)
                        onSafetyTimeout()
                    }
                } else if (totalElapsed != _uiState.value.elapsedSeconds) {
                    _uiState.update { it.copy(elapsedSeconds = totalElapsed) }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
        focusSegmentStartElapsedMs = null
    }
}