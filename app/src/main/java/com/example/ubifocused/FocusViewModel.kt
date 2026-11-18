package com.example.ubifocused

import android.app.Application
import android.content.Context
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
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Represents the autonomous operational states of the ubiquitous focus engine.
 */
enum class UbicomState {
    DISARMED,
    ARMED_WAITING_FOR_DESK,
    DEEP_FOCUS_ACTIVE,
    CONTEXT_INTERRUPTED
}

/**
 * Data model representing a completed autonomous focus session for Tab 2.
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
 * Immutable UI state consumed by Jetpack Compose screens.
 */
data class FocusUiState(
    val isArmed: Boolean = false,
    val currentState: UbicomState = UbicomState.DISARMED,
    val postureText: String = "Upright",
    val proximityText: String = "Uncovered",
    val lightText: String = "240 lx",
    val elapsedSeconds: Int = 0,
    val interruptionCount: Int = 0,
    val sessionHistory: List<SessionLogEntry> = emptyList()
)

/**
 * AndroidViewModel provides application context for SharedPreferences persistence
 * while surviving Portrait <-> Landscape configuration changes.
 */
class FocusViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("ubifocused_prefs", Context.MODE_PRIVATE)
    private val historyKey = "saved_session_history"

    private val _uiState = MutableStateFlow(
        FocusUiState(sessionHistory = loadHistoryFromPrefs())
    )
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null

    // Prevents live hardware sensors from immediately overriding manual "Sim" button clicks
    private var isSimulationOverride: Boolean = false

    /**
     * Toggling the top switch enables REAL hardware sensor mode (clears simulation override).
     */
    fun setSystemArmed(armed: Boolean) {
        isSimulationOverride = false
        if (!armed) {
            stopTimer()
        }
        _uiState.update { current ->
            current.copy(
                isArmed = armed,
                currentState = if (armed) UbicomState.ARMED_WAITING_FOR_DESK else UbicomState.DISARMED,
                elapsedSeconds = if (!armed) 0 else current.elapsedSeconds,
                interruptionCount = if (!armed) 0 else current.interruptionCount
            )
        }
    }

    /**
     * Manual Simulation Button: Only triggers if the engine is Armed!
     * @return true if state changed and haptic should fire.
     */
    fun onFaceDownDeskDetected(): Boolean {
        if (!_uiState.value.isArmed) return false
        if (_uiState.value.currentState == UbicomState.DEEP_FOCUS_ACTIVE) return false

        isSimulationOverride = true
        _uiState.update { current ->
            current.copy(
                currentState = UbicomState.DEEP_FOCUS_ACTIVE,
                postureText = "Face-Down (Simulated)",
                proximityText = "Covered (On Desk)",
                lightText = "0 lx"
            )
        }
        startTimer()
        return true
    }

    /**
     * Manual Simulation Button: Only triggers if a focus session is currently active!
     * @return true if state changed and warning haptic should fire.
     */
    fun onDevicePickedUp(): Boolean {
        if (!_uiState.value.isArmed) return false
        if (_uiState.value.currentState != UbicomState.DEEP_FOCUS_ACTIVE) return false

        isSimulationOverride = true
        stopTimer()
        _uiState.update { current ->
            current.copy(
                currentState = UbicomState.CONTEXT_INTERRUPTED,
                postureText = "In Hand (Simulated)",
                proximityText = "Uncovered (Flipped)",
                lightText = "210 lx",
                interruptionCount = current.interruptionCount + 1
            )
        }
        return true
    }

    /**
     * Receives fused real-time telemetry from UbicomSensorEngine.
     * Ignored while manual Simulation Mode is active so real sensors don't fight the Sim buttons!
     */
    fun onHardwareContextUpdated(snapshot: HardwareContextSnapshot): Int {
        if (isSimulationOverride) return 0

        var hapticEventToTrigger = 0
        val current = _uiState.value

        // Update the 3 live sensor pills on the dashboard
        _uiState.update {
            it.copy(
                postureText = snapshot.postureLabel,
                proximityText = snapshot.proximityLabel,
                lightText = snapshot.lightLabel
            )
        }

        if (!current.isArmed) return 0

        if (snapshot.isFaceDownOnDesk && current.currentState != UbicomState.DEEP_FOCUS_ACTIVE) {
            _uiState.update { it.copy(currentState = UbicomState.DEEP_FOCUS_ACTIVE) }
            startTimer()
            hapticEventToTrigger = 1
        } else if (snapshot.isPickedUp && current.currentState == UbicomState.DEEP_FOCUS_ACTIVE) {
            stopTimer()
            _uiState.update {
                it.copy(
                    currentState = UbicomState.CONTEXT_INTERRUPTED,
                    interruptionCount = it.interruptionCount + 1
                )
            }
            hapticEventToTrigger = 2
        }

        return hapticEventToTrigger
    }

    /**
     * Saves the current session to the history log, persists it to SharedPreferences,
     * and resets the active counter.
     */
    fun completeAndLogSession() {
        if (!_uiState.value.isArmed && _uiState.value.elapsedSeconds == 0) return

        val wasSimulated = isSimulationOverride
        isSimulationOverride = false
        stopTimer()

        val current = _uiState.value
        val totalSecs = current.elapsedSeconds
        val mins = totalSecs / 60
        val secs = totalSecs % 60
        val formattedTime = String.format(Locale.UK, "%02dm %02ds", mins, secs)

        val timeString = SimpleDateFormat("HH:mm • dd MMM", Locale.UK).format(Date())
        val newEntry = SessionLogEntry(
            id = System.currentTimeMillis(),
            timestamp = timeString,
            durationSeconds = totalSecs,
            durationFormatted = formattedTime,
            interruptions = current.interruptionCount,
            triggerSummary = if (wasSimulated) {
                "Simulated Trigger (UI Test Bench)"
            } else {
                "Autonomous Mode: Face-Down + Light/Posture Fusion"
            }
        )

        val updatedHistory = listOf(newEntry) + current.sessionHistory
        saveHistoryToPrefs(updatedHistory)

        _uiState.update {
            it.copy(
                currentState = if (it.isArmed) UbicomState.ARMED_WAITING_FOR_DESK else UbicomState.DISARMED,
                elapsedSeconds = 0,
                interruptionCount = 0,
                sessionHistory = updatedHistory
            )
        }
    }

    /**
     * Clears recorded history from both UI state and persistent SharedPreferences.
     */
    fun clearHistory() {
        prefs.edit().remove(historyKey).apply()
        _uiState.update { it.copy(sessionHistory = emptyList()) }
    }

    /**
     * Serializes the list of SessionLogEntry objects into a JSON string and saves to disk.
     */
    private fun saveHistoryToPrefs(history: List<SessionLogEntry>) {
        val jsonArray = JSONArray()
        for (entry in history) {
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("timestamp", entry.timestamp)
                put("durationSeconds", entry.durationSeconds)
                put("durationFormatted", entry.durationFormatted)
                put("interruptions", entry.interruptions)
                put("triggerSummary", entry.triggerSummary)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString(historyKey, jsonArray.toString()).apply()
    }

    /**
     * Reads and deserializes saved JSON session records from SharedPreferences on app launch.
     */
    private fun loadHistoryFromPrefs(): List<SessionLogEntry> {
        val rawJson = prefs.getString(historyKey, null) ?: return emptyList()
        val loadedList = mutableListOf<SessionLogEntry>()
        try {
            val jsonArray = JSONArray(rawJson)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                loadedList.add(
                    SessionLogEntry(
                        id = obj.getLong("id"),
                        timestamp = obj.getString("timestamp"),
                        durationSeconds = obj.getInt("durationSeconds"),
                        durationFormatted = obj.getString("durationFormatted"),
                        interruptions = obj.getInt("interruptions"),
                        triggerSummary = obj.getString("triggerSummary")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return loadedList
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _uiState.update { current ->
                    current.copy(elapsedSeconds = current.elapsedSeconds + 1)
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }
}