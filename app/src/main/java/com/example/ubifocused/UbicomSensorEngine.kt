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

// Immutable sensor reading summary sent from UbicomSensorEngine to FocusViewModel.
data class HardwareContextSnapshot(
    val postureLabel: String,
    val proximityLabel: String,
    val lightLabel: String,
    val isFaceDownOnDesk: Boolean,
    val isPickedUp: Boolean
)

// Reads accelerometer, proximity, and light sensors to detect desk placement vs. pickup,
// and exposes haptic vibration helpers called by MainActivity.
class UbicomSensorEngine(
    context: Context,
    private val onContextChanged: (HardwareContextSnapshot) -> Unit
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    // Smoothed gravity vector so minor hand movement or desk taps do not cause jitter.
    private val gravity = FloatArray(3)
    private var isNearProximity = false
    private var currentLux = 200f

    // Require 4 consecutive matching readings before treating the phone as face-down on a desk.
    private var consecutiveFaceDownReadings = 0
    private val requiredDebounceCount = 4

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

    fun stopListening() {
        sensorManager.unregisterListener(this)
        cancelHaptics()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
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

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // Combines inverted Z gravity (screen facing down) with either proximity or low ambient light
    // (< 15 lx) so placement still works on phones without a proximity sensor.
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

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    // Two short pulses when a focus run begins.
    fun triggerFocusStartHaptic() {
        val vibrator = getVibrator() ?: return
        val timings = longArrayOf(0L, 60L, 90L, 110L)
        val amplitudes = intArrayOf(0, 180, 0, 255)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    // Three pulses when the device is picked up before the timer finishes.
    fun triggerInterruptionHaptic() {
        val vibrator = getVibrator() ?: return
        val timings = longArrayOf(0L, 80L, 60L, 80L, 60L, 140L)
        val amplitudes = intArrayOf(0, 220, 0, 220, 0, 255)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }

    // Repeating pulse (repeat = 0) when targetMinutes is reached, stopped on pickup or timeout.
    fun startCompletionAlarmHaptic() {
        val vibrator = getVibrator() ?: return
        val timings = longArrayOf(400L, 300L)
        val amplitudes = intArrayOf(0, 200)
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, 0))
    }

    fun cancelHaptics() {
        getVibrator()?.cancel()
    }
}