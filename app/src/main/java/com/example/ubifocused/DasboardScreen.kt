package com.example.ubifocused

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.ubifocused.ui.theme.*

/**
 * Primary live dashboard screen.
 * Adapts automatically between a vertical single-column layout (Portrait) and a
 * side-by-side two-column layout (Landscape) without losing timer or sensor state.
 */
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

    // Hidden developer diagnostics toggle unlocked by tapping the primary focus card 3 times
    var developerMenuUnlocked by remember { mutableStateOf(false) }
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    val handleCardTripleTap: () -> Unit = {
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
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PrimaryStateCard(
                uiState = uiState,
                onCardClicked = handleCardTripleTap,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartFocusControlCard(
                        isEnabled = uiState.isSmartFocusEnabled,
                        selectedMinutes = uiState.targetMinutes,
                        canChangeTarget = uiState.currentStatus != FocusStatus.FOCUSED,
                        onToggleChanged = onSmartFocusChanged,
                        onTargetSelected = onTargetMinutesSelected
                    )
                    SensorTelemetryGrid(uiState = uiState)
                }

                AnimatedVisibility(visible = developerMenuUnlocked) {
                    DeveloperDiagnosticsBar(
                        uiState = uiState,
                        onSimFaceDown = onSimFaceDown,
                        onSimPickup = onSimPickup,
                        onSimFinish = onSimFinish
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SmartFocusControlCard(
                    isEnabled = uiState.isSmartFocusEnabled,
                    selectedMinutes = uiState.targetMinutes,
                    canChangeTarget = uiState.currentStatus != FocusStatus.FOCUSED,
                    onToggleChanged = onSmartFocusChanged,
                    onTargetSelected = onTargetMinutesSelected
                )
                PrimaryStateCard(
                    uiState = uiState,
                    onCardClicked = handleCardTripleTap,
                    modifier = Modifier.fillMaxWidth()
                )
                SensorTelemetryGrid(uiState = uiState)
            }

            AnimatedVisibility(visible = developerMenuUnlocked) {
                DeveloperDiagnosticsBar(
                    uiState = uiState,
                    onSimFaceDown = onSimFaceDown,
                    onSimPickup = onSimPickup,
                    onSimFinish = onSimFinish
                )
            }
        }
    }
}

/**
 * Top control card combining the Smart Focus Mode toggle switch and target duration chips.
 * Turning the switch off automatically records any elapsed session into Room.
 */
@Composable
fun SmartFocusControlCard(
    isEnabled: Boolean,
    selectedMinutes: Int,
    canChangeTarget: Boolean,
    onToggleChanged: (Boolean) -> Unit,
    onTargetSelected: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardBackground)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Smart Focus Mode",
                    color = TextOffWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isEnabled) "Turn off to finish & log session" else "Autonomous desk detection & haptics",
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
                    uncheckedTrackColor = Background
                )
            )
        }

        // Target timer preset selector row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val presets = listOf(15 to "15m", 25 to "25m", 45 to "45m", 0 to "Open")
            presets.forEach { (mins, label) ->
                val isSelected = selectedMinutes == mins
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) Accent else Background)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Accent else TextMuted.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable(enabled = canChangeTarget) { onTargetSelected(mins) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) ButtonText else TextMuted,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * Central hero card displaying the active focus state, live timer, and interruption count.
 * Triple-tapping this card reveals or hides the Developer Diagnostics bar.
 */
@Composable
fun PrimaryStateCard(
    uiState: FocusUiState,
    onCardClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (titleText, subtitleText, borderColor) = when (uiState.currentStatus) {
        FocusStatus.INACTIVE -> Triple(
            "UNFOCUSED",
            "Enable Smart Focus and place phone face-down",
            TextMuted
        )
        FocusStatus.READY -> Triple(
            "READY TO FOCUS",
            "Place phone face-down on desk to begin",
            Accent
        )
        FocusStatus.FOCUSED -> Triple(
            "FOCUSED",
            if (uiState.targetMinutes > 0) "Target: ${uiState.targetMinutes} mins • Haptics active"
            else "Open session • Haptics active",
            StatusActiveGreen
        )
        FocusStatus.INTERRUPTED -> Triple(
            "INTERRUPTED",
            "Device lifted! Place face-down to resume",
            StatusWarnAmber
        )
        FocusStatus.GOAL_REACHED -> Triple(
            "GOAL REACHED",
            "Lift device to stop vibration & log session",
            Accent
        )
    }

    val minutes = uiState.elapsedSeconds / 60
    val seconds = uiState.elapsedSeconds % 60
    val timeFormatted = String.format(Locale.UK, "%02d:%02d", minutes, seconds)

    Card(
        modifier = modifier.clickable { onCardClicked() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = BorderStroke(1.5.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = titleText,
                color = borderColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitleText,
                color = TextMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = timeFormatted,
                color = TextOffWhite,
                fontSize = 48.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Interruptions: ${uiState.interruptionCount}",
                color = TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Displays the three live physical context streams side-by-side.
 * Every card enforces an identical fixed height so layout geometry never shifts
 * when sensor labels wrap between one and two lines.
 */
@Composable
fun SensorTelemetryGrid(uiState: FocusUiState) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "LIVE SENSOR TELEMETRY",
            color = Accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SensorCard(
                label = "Desk Orientation",
                value = uiState.postureText,
                modifier = Modifier.weight(1f)
            )
            SensorCard(
                label = "Surface Occlusion",
                value = uiState.proximityText,
                modifier = Modifier.weight(1f)
            )
            SensorCard(
                label = "Ambient Light",
                value = uiState.lightText,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Individual fixed-size sensor telemetry card with centered multi-line text alignment.
 */
@Composable
fun SensorCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(82.dp) // Fixed uniform height across all three cards
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackground)
            .border(1.dp, TextMuted.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            color = TextOffWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp,
            maxLines = 2
        )
    }
}

/**
 * Hidden developer test bench allowing manual simulation of physical desk states
 * without moving the device. Unlocked via triple-tapping the primary status card.
 */
@Composable
fun DeveloperDiagnosticsBar(
    uiState: FocusUiState,
    onSimFaceDown: () -> Unit,
    onSimPickup: () -> Unit,
    onSimFinish: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "DEVELOPER DIAGNOSTICS",
            color = StatusWarnAmber,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSimFaceDown,
                enabled = uiState.isSmartFocusEnabled,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ButtonBackground,
                    contentColor = ButtonText,
                    disabledContainerColor = CardBackground,
                    disabledContentColor = TextMuted
                )
            ) {
                Text("Sim Flat", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Button(
                onClick = onSimPickup,
                enabled = uiState.isSmartFocusEnabled,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ButtonBackground,
                    contentColor = ButtonText,
                    disabledContainerColor = CardBackground,
                    disabledContentColor = TextMuted
                )
            ) {
                Text("Sim Lift", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Button(
                onClick = onSimFinish,
                enabled = uiState.isSmartFocusEnabled,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ButtonBackground,
                    contentColor = ButtonText,
                    disabledContainerColor = CardBackground,
                    disabledContentColor = TextMuted
                )
            ) {
                Text(
                    text = "Log\nSession",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 13.sp,
                    maxLines = 2
                )
            }
        }
    }
}