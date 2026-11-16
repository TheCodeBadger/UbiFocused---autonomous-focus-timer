package com.example.ubifocused

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.ubifocused.ui.theme.*

/**
 * Screen 2: Autonomous Session History Log.
 * Displays aggregated ubiquitous focus metrics and a scrollable LazyColumn of recorded sessions.
 */
@Composable
fun HistoryScreen(
    uiState: FocusUiState,
    onClearHistory: () -> Unit
) {
    val totalSessions = uiState.sessionHistory.size
    val totalSeconds = uiState.sessionHistory.sumOf { it.durationSeconds }
    val totalInterruptions = uiState.sessionHistory.sumOf { it.interruptions }

    val totalMins = totalSeconds / 60
    val remSecs = totalSeconds % 60
    val totalTimeFormatted = String.format(Locale.UK, "%02dm %02ds", totalMins, remSecs)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(16.dp)
    ) {
        // 1. Top Aggregated Metrics Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Background),
            border = BorderStroke(1.dp, Accent)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AUTONOMOUS TELEMETRY SUMMARY",
                        color = Accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (totalSessions > 0) {
                        TextButton(onClick = onClearHistory) {
                            Text("Clear Log", color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMetricBox(
                        label = "Sessions",
                        value = totalSessions.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "Total Focus",
                        value = totalTimeFormatted,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "Interruptions",
                        value = totalInterruptions.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2. Session History List or Empty State
        if (uiState.sessionHistory.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No autonomous sessions logged yet.\n\nArm the engine on Tab 1, trigger Face-Down mode, and log a session to inspect records here.",
                    color = TextMuted,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(
                    items = uiState.sessionHistory,
                    key = { it.id }
                ) { session ->
                    SessionLogCard(session = session)
                }
            }
        }
    }
}

@Composable
fun SummaryMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ButtonBackground)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = TextOffWhite,
            fontSize = 15.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = ButtonText,
            fontSize = 11.sp
        )
    }
}

@Composable
fun SessionLogCard(session: SessionLogEntry) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = session.timestamp,
                    color = Accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = session.durationFormatted,
                    color = StatusActiveGreen,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = session.triggerSummary,
                color = TextOffWhite,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            val interruptionColor = if (session.interruptions == 0) TextMuted else StatusWarnAmber
            Text(
                text = "Context Interruptions: ${session.interruptions}",
                color = interruptionColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}