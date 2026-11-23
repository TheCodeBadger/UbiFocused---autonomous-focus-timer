package com.example.ubifocused

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.Locale
import kotlin.math.abs

/**
 * Immutable snapshot representing the device's physical context at a single point in time.
 * Passed from the hardware sensor listener to the ViewModel for state evaluation.
 */
data class HardwareContextSnapshot(
    val postureLabel: String,
    val proximityLabel: String,
    val lightLabel: String,
    val isFaceDownOnDesk: Boolean,
    val isPickedUp: Boolean
)

/**
 * Core ubiquitous computing (Ubicom) hardware engine.
 * Registers listeners for inertial and environmental sensors, applies a low-pass filter
 * to raw accelerometer readings, and triggers tactile haptic patterns (Hidden HCI).
 */
class UbicomSensorEngine(
    context: Context,
    private val onContextChanged: (HardwareContextSnapshot) -> Unit
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    // Low-pass filter state array to smooth out high-frequency hand micro-tremors
    private val gravity = FloatArray(3)
    private var isNearProximity = false
    private var currentLux = 200f

    // Debounce counter preventing accidental state flips from brief desk vibrations
    private var consecutiveFaceDownReadings = 0
    private val requiredDebounceCount = 4

    /**
     * Registers all available hardware sensors using SENSOR_DELAY_UI.
     * Called in MainActivity's onResume lifecycle method to conserve battery when backgrounded.
     */
    fun startListening() {
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        proximitySensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    /**
     * Unregisters all hardware sensor listeners and cancels any active vibration loops.
     * Called in MainActivity's onPause lifecycle method to prevent memory leaks and battery drain.
     */
    fun stopListening() {
        sensorManager.unregisterListener(this)
        cancelHaptics()
    }

    /**
     * Triggered whenever a registered hardware sensor reports a new measurement.
     * Routes raw values by sensor type and invokes evaluateContext() to fuse the streams.
     */
    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                // Exponential moving average (low-pass filter) isolating steady gravity from sudden jolts
                val alpha = 0.8f
                gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
            }
            Sensor.TYPE_PROXIMITY -> {
                val maxRange = proximitySensor?.maximumRange ?: 5f
                isNearProximity = event.values[0] < maxRange
            }
            Sensor.TYPE_LIGHT -> {
                currentLux = event.values[0]
            }
        }

        evaluateContext()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Accuracy changes do not require intervention for coarse posture thresholds
    }

    /**
     * Fuses filtered gravity, proximity, and ambient light readings into a unified physical state.
     * Uses ambient light (< 15 lx) alongside Z-axis inversion (Z < -7.5 m/s^2) so devices
     * lacking a dedicated bezel IR proximity sensor still detect flat desk placement reliably.
     */
    private fun evaluateContext() {
        val x = gravity[0]
        val y = gravity[1]
        val z = gravity[2]

        val isFlatInverted = z < -7.5f && abs(x) < 3.5f && abs(y) < 3.5f
        val isDarkOrCovered = isNearProximity || currentLux < 15f

        if (isFlatInverted && isDarkOrCovered) {
            consecutiveFaceDownReadings++
        } else {
            consecutiveFaceDownReadings = 0
        }

        val confirmedFaceDown = consecutiveFaceDownReadings >= requiredDebounceCount
        val confirmedPickedUp = z > -3.0f || abs(x) > 5.0f || abs(y) > 5.0f

        val postureStr = when {
            confirmedFaceDown -> "Face-Down\n(${String.format(Locale.UK, "%.1f", z)} m/s²)"
            z > 7.5f && abs(x) < 3.5f && abs(y) < 3.5f -> "Face-Up\n(Desk)"
            else -> "In Hand\n(Active)"
        }

        val proxStr = if (isDarkOrCovered) "Covered\n(Desk)" else "Uncovered\n(Open)"
        val lightStr = "${currentLux.toInt()} lx"

        onContextChanged(
            HardwareContextSnapshot(
                postureLabel = postureStr,
                proximityLabel = proxStr,
                lightLabel = lightStr,
                isFaceDownOnDesk = confirmedFaceDown,
                isPickedUp = confirmedPickedUp
            )
        )
    }

    /**
     * Retrieves the platform Vibrator service safely across Android 12+ (API 31+) and older APIs.
     */
    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    /**
     * Plays a crisp double-pulse haptic confirmation ("heartbeat") when Deep Focus starts.
     * Communicates autonomous state entry silently without requiring visual confirmation.
     */
    fun triggerFocusStartHaptic() {
        val vibrator = getVibrator() ?: return
        val timings = longArrayOf(0L, 60L, 90L, 110L)
        val amplitudes = intArrayOf(0, 180, 0, 255)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    /**
     * Plays a triple-pulse warning buzz when the device is lifted before the focus goal completes.
     */
    fun triggerInterruptionHaptic() {
        val vibrator = getVibrator() ?: return
        val timings = longArrayOf(0L, 80L, 60L, 80L, 60L, 140L)
        val amplitudes = intArrayOf(0, 220, 0, 220, 0, 255)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    /**
     * Starts a repeating gentle haptic alarm loop (repeat index = 0) when the target timer finishes.
     * Continues pulsing until the user picks up the device or the safety timeout fires.
     */
    fun startCompletionAlarmHaptic() {
        val vibrator = getVibrator() ?: return
        val timings = longArrayOf(400L, 300L)
        val amplitudes = intArrayOf(0, 200)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, 0))
    }

    /**
     * Immediately stops any active haptic waveform or repeating alarm.
     */
    fun cancelHaptics() {
        getVibrator()?.cancel()
    }
}