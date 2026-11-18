package com.example.ubifocused

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import java.util.Locale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ubifocused.ui.theme.*
import androidx.compose.material3.Button
import androidx.compose.ui.text.style.TextAlign



/**
 * Screen 1: Live Context Dashboard.
 * Dynamically adapts its layout between Portrait (Single-Column) and Landscape (Two-Column)
 */
@Composable
fun DashboardScreen(
    uiState: FocusUiState,
    onArmChanged: (Boolean) -> Unit,
    onSimFaceDown: () -> Unit,
    onSimPickup: () -> Unit,
    onSimFinish: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {
        // LANDSCAPE LAYOUT: 2-Column split (Left: Primary State Card | Right: Controls & Sensors)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PrimaryStateCard(
                uiState = uiState,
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
                ArmEngineSwitchCard(
                    isArmed = uiState.isArmed,
                    onArmChanged = onArmChanged
                )
                SensorStreamsSection(uiState = uiState)
                SimulationDebugBar(
                    uiState = uiState,
                    onSimFaceDown = onSimFaceDown,
                    onSimPickup = onSimPickup,
                    onSimFinish = onSimFinish
                )
            }
        }
    } else {
        // PORTRAIT LAYOUT: Vertical stack
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ArmEngineSwitchCard(
                    isArmed = uiState.isArmed,
                    onArmChanged = onArmChanged
                )
                PrimaryStateCard(
                    uiState = uiState,
                    modifier = Modifier.fillMaxWidth()
                )
                SensorStreamsSection(uiState = uiState)
            }

            SimulationDebugBar(
                uiState = uiState,
                onSimFaceDown = onSimFaceDown,
                onSimPickup = onSimPickup,
                onSimFinish = onSimFinish
            )
        }
    }
}

/**
 * Top toggle switch allowing the user to arm or disarm UbiFocused mode.
 */
@Composable
fun ArmEngineSwitchCard(
    isArmed: Boolean,
    onArmChanged: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Smart Focus Mode",
            color = TextOffWhite,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Switch(
            checked = isArmed,
            onCheckedChange = onArmChanged,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Background,
                checkedTrackColor = Accent,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = ButtonBackground
            )
        )
    }
}

/**
 * Hero card displaying the current autonomous decision state, session timer, and interruption tally.
 */
@Composable
fun PrimaryStateCard(
    uiState: FocusUiState,
    modifier: Modifier = Modifier
) {
    val (titleText, subtitleText, borderColor) = when (uiState.currentState) {
        UbicomState.DISARMED -> Triple(
            "Focus Detection Off",
            "Engage smart focus mode and place phone face-down to start",
            TextMuted
        )
        UbicomState.ARMED_WAITING_FOR_DESK -> Triple(
            "Waiting for desk",
            "Listening for face-down position...",
            Accent
        )
        UbicomState.DEEP_FOCUS_ACTIVE -> Triple(
            "Focus Mode Active",
            "Hidden HCI Mode: Haptic feedback enabled",
            StatusActiveGreen
        )
        UbicomState.CONTEXT_INTERRUPTED -> Triple(
            "Focus Mode Interrupted",
            "Focus Mode: interruption detected - place face down to resume",
            StatusWarnAmber
        )
    }

    // Format elapsed seconds as MM:SS
    val minutes = uiState.elapsedSeconds / 60
    val seconds = uiState.elapsedSeconds % 60
    val timeFormatted = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = BorderStroke(2.dp, borderColor)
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
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitleText,
                color = TextMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = timeFormatted,
                color = TextOffWhite,
                fontSize = 44.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Context Interruptions: ${uiState.interruptionCount}",
                color = TextMuted,
                fontSize = 14.sp
            )
        }
    }
}

/**
 * Displays the three live sensor readings (Device orientation,Device Proximity and Ambient Light).
 */
@Composable
fun SensorStreamsSection(uiState: FocusUiState) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "LIVE SENSOR READINGS",
            color = Accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)

        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SensorPill(
                label = "Device Orientation",
                value = uiState.postureText,
                modifier = Modifier.weight(1f)
            )
            SensorPill(
                label = "Device Proximity",
                value = uiState.proximityText,
                modifier = Modifier.weight(1f)
            )
            SensorPill(
                label = "Ambient Light",
                value = uiState.lightText,
                modifier = Modifier.weight(1f)

            )

        }
    }
}

@Composable
fun SensorPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ButtonBackground)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = ButtonText,
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = TextOffWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Temporary Simulation Controls so we can verify UI state transitions before wiring hardware sensors.
 */
/**
 * Simulation Controls styled with ButtonBackground and ButtonText tokens.
 * Automatically disables when the autonomous engine is disarmed.
 */
@Composable
fun SimulationDebugBar(
    uiState: FocusUiState,
    onSimFaceDown: () -> Unit,
    onSimPickup: () -> Unit,
    onSimFinish: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onSimFaceDown,
            enabled = uiState.isArmed,
            modifier = Modifier.weight(1f), // <-- Ensure weight(1f) is on ALL THREE buttons
            colors = ButtonDefaults.buttonColors(
                containerColor = ButtonBackground,
                contentColor = ButtonText,
                disabledContainerColor = CardBackground,
                disabledContentColor = TextMuted
            )
        ) {
            Text("Face Down", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = onSimPickup,
            enabled = uiState.isArmed,
            modifier = Modifier.weight(1f), // <-- Ensure weight(1f) is on ALL THREE buttons
            colors = ButtonDefaults.buttonColors(
                containerColor = ButtonBackground,
                contentColor = ButtonText,
                disabledContainerColor = CardBackground,
                disabledContentColor = TextMuted
            )
        ) {
            Text("Pick up", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = onSimFinish,
            enabled = uiState.isArmed,
            modifier = Modifier.weight(1f), // <-- Ensure weight(1f) is on ALL THREE buttons
            colors = ButtonDefaults.buttonColors(
                containerColor = ButtonBackground,
                contentColor = ButtonText,
                disabledContainerColor = CardBackground,
                disabledContentColor = TextMuted
            )
        ) {
            Text("Log Session", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}