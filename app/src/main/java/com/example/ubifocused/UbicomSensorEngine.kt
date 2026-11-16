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
import kotlin.math.roundToInt

/**
 * Data snapshot representing fused real-time physical hardware context.
 */
data class HardwareContextSnapshot(
    val postureLabel: String,
    val proximityLabel: String,
    val lightLabel: String,
    val isFaceDownOnDesk: Boolean,
    val isPickedUp: Boolean
)

/**
 * Ubiquitous Context & Hidden HCI Engine.
 *
 * Implements three core Ubicom principles:
 * 1. Context-Awareness: Fuses 3-axis Accelerometer posture, Proximity/Surface occlusion, and Ambient Light.
 * 2. Intelligent Decision Making: Applies a low-pass filter to eliminate sensor noise before triggering states.
 * 3. Hidden HCI: Delivers non-visual tactile waveform feedback via Android's VibrationEffect API.
 */
class UbicomSensorEngine(
    context: Context,
    private val onContextEvaluated: (HardwareContextSnapshot) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    // Vibrator service for Hidden HCI tactile communication
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    // Filtered 3-axis accelerometer & environmental state variables
    private var filteredX: Float = 0.0f
    private var filteredY: Float = 0.0f
    private var filteredZ: Float = 9.8f
    private var isProximityNear: Boolean = false
    private var currentLux: Int = 250

    // Low-pass filter smoothing factor (0.75 responds snappy while smoothing table vibrations)
    private val alpha = 0.75f

    /**
     * Starts listening to physical hardware context streams.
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
     * Releases hardware listeners when the UI is disposed to conserve battery.
     */
    fun stopListening() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val rawX = event.values[0]
                val rawY = event.values[1]
                val rawZ = event.values[2]
                // Exponential moving average (low-pass filter) across all 3 axes
                filteredX = alpha * filteredX + (1 - alpha) * rawX
                filteredY = alpha * filteredY + (1 - alpha) * rawY
                filteredZ = alpha * filteredZ + (1 - alpha) * rawZ
            }
            Sensor.TYPE_PROXIMITY -> {
                val distanceCm = event.values[0]
                val maxRange = proximitySensor?.maximumRange ?: 5f
                isProximityNear = distanceCm < maxRange && distanceCm < 2.0f
            }
            Sensor.TYPE_LIGHT -> {
                currentLux = event.values[0].roundToInt()
            }
        }

        evaluateFusedContext()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not required for posture fusion
    }

    /**
     * Fuses the three sensor streams into semantic human-readable states.
     * Supports Samsung virtual proximity hardware by fusing 3D horizontal stability + light occlusion.
     */
    private fun evaluateFusedContext() {
        // Phone is flat face-down when Z is negative (-7.5 to -10.5) and X/Y tilt is near zero
        val isFlatHorizontal = abs(filteredX) < 3.5f && abs(filteredY) < 3.5f
        val isFlatFaceDown = filteredZ < -7.5f && isFlatHorizontal
        val isFlatFaceUp = filteredZ > 7.5f && isFlatHorizontal

        val zFormatted = String.format(Locale.UK, "Z: %.1f", filteredZ)

        val postureLabel = when {
            isFlatFaceDown -> "Face-Down\n($zFormatted)"
            isFlatFaceUp -> "Face-Up\n($zFormatted)"
            else -> "In Hand\n($zFormatted)"
        }

        // On Samsung devices with virtual proximity, fuse proximity + face-down light drop
        val isSurfaceCovered = isProximityNear || isFlatFaceDown || currentLux < 15
        val proximityLabel = if (isSurfaceCovered) "Covered\n(Desk)" else "Uncovered\n(Open)"
        val lightLabel = "$currentLux lx"

        // Multi-sensor fusion rule: Phone is confirmed face-down on desk when flat inverted
        val faceDownConfirmed = isFlatFaceDown

        // Context is broken if user tilts or lifts the phone upright above -4.5 m/s²
        val pickedUpConfirmed = filteredZ > -4.5f

        onContextEvaluated(
            HardwareContextSnapshot(
                postureLabel = postureLabel,
                proximityLabel = proximityLabel,
                lightLabel = lightLabel,
                isFaceDownOnDesk = faceDownConfirmed,
                isPickedUp = pickedUpConfirmed
            )
        )
    }

    /**
     * Hidden HCI Feedback #1: Crisp double-pulse "Heartbeat" confirming autonomous focus start.
     */
    /**
     * Hidden HCI Feedback #1: Crisp 2-pulse "Heartbeat" confirming autonomous focus start.
     */
    fun triggerFocusStartedHaptic() {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Wait 0ms, buzz 90ms, pause 160ms, buzz 140ms
            val timings = longArrayOf(0, 90, 160, 140)
            val amplitudes = intArrayOf(0, 200, 0, 255)
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(250)
        }
    }

    /**
     * Hidden HCI Feedback #2: Sharp 3-pulse warning buzz when handset is lifted mid-session.
     */
    fun triggerInterruptionWarningHaptic() {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 3 distinct pulses separated by 150ms gaps
            val timings = longArrayOf(0, 100, 150, 100, 150, 180)
            val amplitudes = intArrayOf(0, 255, 0, 255, 0, 255)
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(400)
        }
    }
}