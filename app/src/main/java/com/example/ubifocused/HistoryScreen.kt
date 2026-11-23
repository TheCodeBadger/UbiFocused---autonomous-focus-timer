package com.example.ubifocused

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ubifocused.ui.theme.Accent
import com.example.ubifocused.ui.theme.Background
import com.example.ubifocused.ui.theme.CardBackground
import com.example.ubifocused.ui.theme.StatusActiveGreen
import com.example.ubifocused.ui.theme.StatusWarnAmber
import com.example.ubifocused.ui.theme.TextMuted
import com.example.ubifocused.ui.theme.TextOffWhite
import java.util.Locale

// Second pager page (page 1) in MainActivity.
// Displays SessionLogEntry items mapped from FocusSessionEntity by FocusViewModel.
@Composable
fun HistoryScreen(
    sessions: List<SessionLogEntry>,
    onClearHistory: () -> Unit
) {
    val totalSeconds = sessions.sumOf { it.durationSeconds }
    val totalMinutes = totalSeconds / 60
    val totalInterruptions = sessions.sumOf { it.interruptions }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardBackground)
                .border(1.dp, Accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryMetric(label = "SESSIONS", value = "${sessions.size}")
            SummaryMetric(label = "TOTAL FOCUS", value = String.format(Locale.UK, "%dm", totalMinutes))
            SummaryMetric(label = "INTERRUPTIONS", value = "$totalInterruptions")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "RECORDED SESSIONS",
                color = Accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            if (sessions.isNotEmpty()) {
                TextButton(onClick = onClearHistory) {
                    Text(
                        text = "Clear Log",
                        color = StatusWarnAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No focus sessions recorded yet.\nComplete a focus session or toggle Smart Focus off to log.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(sessions, key = { it.id }) { entry ->
                    SessionHistoryCard(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = TextOffWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SessionHistoryCard(entry: SessionLogEntry) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackground)
            .border(1.dp, TextMuted.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = entry.durationFormatted,
                color = TextOffWhite,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = entry.timestamp,
                color = TextMuted,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = entry.triggerSummary,
                color = Accent,
                fontSize = 11.sp
            )
            Text(
                text = "Interruptions: ${entry.interruptions}",
                color = if (entry.interruptions == 0) StatusActiveGreen else StatusWarnAmber,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}