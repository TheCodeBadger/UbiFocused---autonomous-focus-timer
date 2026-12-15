package com.example.ubifocused

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedButton
import com.example.ubifocused.ui.theme.*
import java.util.Locale

// Main focus screen (page 0 in MainActivity's swipeable pager).
@Composable
fun DashboardScreen(
    uiState: FocusUiState,
    onSmartFocusChanged: (Boolean) -> Unit,
    onTargetMinutesSelected: (Int) -> Unit,
    onSimFaceDown: () -> Unit,
    onSimPickup: () -> Unit,
    onSimFinish: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Tapping the timer dial 3 times within 1.5 seconds shows or hides the test controls.
    var developerMenuUnlocked by remember { mutableStateOf(false) }
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    val handleDialTripleTap: () -> Unit = {
        val now = System.currentTimeMillis()
        if (now - lastTapTime > 1500L) {
            tapCount = 0
        }
        lastTapTime = now
        tapCount++

        if (tapCount >= 3) {
            developerMenuUnlocked = !developerMenuUnlocked
            tapCount = 0
        }
    }

    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                CircularTimerDial(
                    uiState = uiState,
                    onDialClicked = handleDialTripleTap,
                    dialSize = 210
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SmartFocusBar(
                        isEnabled = uiState.isSmartFocusEnabled,
                        selectedMinutes = uiState.targetMinutes,
                        canChangeTarget = uiState.currentStatus != FocusStatus.FOCUSED,
                        onToggleChanged = onSmartFocusChanged,
                        onTargetSelected = onTargetMinutesSelected
                    )
                    if (uiState.elapsedSeconds > 0) {
                        FinishSessionButton(onClick = onSimFinish)
                    }
                    HorizontalDivider(color = TextMuted.copy(alpha = 0.16f))
                    SensorTelemetryStrip(uiState = uiState)
                }

                DiagnosticsSection(
                    visible = developerMenuUnlocked,
                    uiState = uiState,
                    onSimFaceDown = onSimFaceDown,
                    onSimPickup = onSimPickup,
                    onSimFinish = onSimFinish
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            SmartFocusBar(
                isEnabled = uiState.isSmartFocusEnabled,
                selectedMinutes = uiState.targetMinutes,
                canChangeTarget = uiState.currentStatus != FocusStatus.FOCUSED,
                onToggleChanged = onSmartFocusChanged,
                onTargetSelected = onTargetMinutesSelected
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularTimerDial(
                    uiState = uiState,
                    onDialClicked = handleDialTripleTap,
                    dialSize = 248
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (uiState.elapsedSeconds > 0) {
                    FinishSessionButton(onClick = onSimFinish)
                }
                HorizontalDivider(color = TextMuted.copy(alpha = 0.16f))
                SensorTelemetryStrip(uiState = uiState)
                DiagnosticsSection(
                    visible = developerMenuUnlocked,
                    uiState = uiState,
                    onSimFaceDown = onSimFaceDown,
                    onSimPickup = onSimPickup,
                    onSimFinish = onSimFinish
                )
            }
        }
    }
}

@Composable
private fun DiagnosticsSection(
    visible: Boolean,
    uiState: FocusUiState,
    onSimFaceDown: () -> Unit,
    onSimPickup: () -> Unit,
    onSimFinish: () -> Unit
) {
    AnimatedVisibility(visible = visible) {
        DeveloperDiagnosticsBar(
            uiState = uiState,
            onSimFaceDown = onSimFaceDown,
            onSimPickup = onSimPickup,
            onSimFinish = onSimFinish
        )
    }
}

@Composable
fun SmartFocusBar(
    isEnabled: Boolean,
    selectedMinutes: Int,
    canChangeTarget: Boolean,
    onToggleChanged: (Boolean) -> Unit,
    onTargetSelected: (Int) -> Unit
) {
    val presets = listOf(15 to "15m", 25 to "25m", 45 to "45m", 0 to "Open")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Smart Focus Mode",
                    color = TextOffWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isEnabled) {
                        "Place face-down to start • Toggle off or tap Finish to log"
                    } else {
                        "Face-down desk detection & vibration"
                    },
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = isEnabled,
                onCheckedChange = onToggleChanged,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ButtonText,
                    checkedTrackColor = Accent,
                    uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = CardBackground
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            presets.forEach { (mins, label) ->
                val isSelected = selectedMinutes == mins
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = canChangeTarget) { onTargetSelected(mins) }
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Accent else TextMuted,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (isSelected) Accent else Color.Transparent)
                    )
                }
            }
        }
    }
}

// Timer ring display:
// - READY: full ring pulses softly in green while waiting for the phone to be placed face-down.
// - FOCUSED: progress arc fills toward the chosen target (or stays full in Open mode).
// - INTERRUPTED: full ring pulses in amber until placed back face-down.
@Composable
fun CircularTimerDial(
    uiState: FocusUiState,
    onDialClicked: () -> Unit,
    dialSize: Int
) {
    val (statusLabel, hintText, activeColor) = when (uiState.currentStatus) {
        FocusStatus.INACTIVE -> Triple(
            "UNFOCUSED",
            "Turn on Smart Focus & place face-down",
            TextMuted
        )
        FocusStatus.READY -> Triple(
            "READY",
            "Active • Place phone face-down on desk",
            StatusActiveGreen
        )
        FocusStatus.FOCUSED -> Triple(
            "FOCUSED",
            if (uiState.targetMinutes > 0) "Target ${uiState.targetMinutes}m" else "Open session",
            StatusActiveGreen
        )
        FocusStatus.INTERRUPTED -> Triple(
            "INTERRUPTED",
            "Lifted early • Place face-down to resume",
            StatusWarnAmber
        )
        FocusStatus.GOAL_REACHED -> Triple(
            "GOAL REACHED",
            "Pick up phone to stop vibration & save",
            Accent
        )
    }

    val isPulsingFullRing = uiState.currentStatus == FocusStatus.READY ||
            uiState.currentStatus == FocusStatus.INTERRUPTED

    val pulseTransition = rememberInfiniteTransition(label = "ringPulseTransition")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringPulseAlpha"
    )

    val targetSeconds = uiState.targetMinutes * 60
    val ratioSweep = if (targetSeconds > 0) {
        (uiState.elapsedSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f) * 360f
    } else {
        0f
    }

    val progressSweepTarget = when (uiState.currentStatus) {
        FocusStatus.READY, FocusStatus.INTERRUPTED -> 0f
        FocusStatus.GOAL_REACHED -> 360f
        FocusStatus.FOCUSED -> if (targetSeconds > 0) ratioSweep else 360f
        FocusStatus.INACTIVE -> ratioSweep
    }

    val animatedSweep by animateFloatAsState(
        targetValue = progressSweepTarget,
        animationSpec = tween(durationMillis = 300),
        label = "timerArcSweep"
    )

    val minutes = uiState.elapsedSeconds / 60
    val seconds = uiState.elapsedSeconds % 60
    val timeFormatted = String.format(Locale.UK, "%02d:%02d", minutes, seconds)

    Box(
        modifier = Modifier
            .size(dialSize.dp)
            .clickable { onDialClicked() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 8.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            drawCircle(
                color = CardBackground.copy(alpha = 0.55f),
                radius = (size.minDimension - strokeWidth) / 2f
            )

            // Outer ring pulses across the whole circle when READY or INTERRUPTED,
            // and otherwise acts as a faint background track.
            val baseTrackColor = if (isPulsingFullRing) {
                activeColor.copy(alpha = pulseAlpha)
            } else {
                TextMuted.copy(alpha = 0.18f)
            }

            drawArc(
                color = baseTrackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )

            // Progress arc moves clockwise from the top while focusing.
            if (!isPulsingFullRing && animatedSweep > 0f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = statusLabel,
                color = activeColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = timeFormatted,
                color = TextOffWhite,
                fontSize = 40.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = hintText,
                color = TextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Interruptions: ${uiState.interruptionCount}",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun SensorTelemetryStrip(uiState: FocusUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "LIVE SENSORS",
            color = Accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryColumn(
                label = "Orientation",
                value = uiState.postureText,
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(
                modifier = Modifier.height(38.dp),
                color = TextMuted.copy(alpha = 0.16f)
            )
            TelemetryColumn(
                label = "Proximity",
                value = uiState.proximityText,
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(
                modifier = Modifier.height(38.dp),
                color = TextMuted.copy(alpha = 0.16f)
            )
            TelemetryColumn(
                label = "Light",
                value = uiState.lightText,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TelemetryColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 10.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = TextOffWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 14.sp,
            maxLines = 2
        )
    }
}

@Composable
fun DeveloperDiagnosticsBar(
    uiState: FocusUiState,
    onSimFaceDown: () -> Unit,
    onSimPickup: () -> Unit,
    onSimFinish: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "DIAGNOSTICS",
            color = StatusWarnAmber,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DiagnosticButton(
                text = "Sim Flat",
                enabled = uiState.isSmartFocusEnabled,
                onClick = onSimFaceDown,
                modifier = Modifier.weight(1f)
            )
            DiagnosticButton(
                text = "Sim Lift",
                enabled = uiState.isSmartFocusEnabled,
                onClick = onSimPickup,
                modifier = Modifier.weight(1f)
            )
            DiagnosticButton(
                text = "Log Session",
                enabled = uiState.isSmartFocusEnabled,
                onClick = onSimFinish,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DiagnosticButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(40.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ButtonBackground,
            contentColor = ButtonText,
            disabledContainerColor = CardBackground,
            disabledContentColor = TextMuted
        )
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun FinishSessionButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        border = BorderStroke(1.dp, Accent.copy(alpha = 0.65f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CardBackground,
            contentColor = Accent
        )
    ) {
        Text(
            text = "Finish & Log Session",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}