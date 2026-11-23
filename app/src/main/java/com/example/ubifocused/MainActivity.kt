package com.example.ubifocused

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ubifocused.ui.theme.Accent
import com.example.ubifocused.ui.theme.Background
import com.example.ubifocused.ui.theme.TextMuted
import com.example.ubifocused.ui.theme.TextOffWhite
import kotlinx.coroutines.launch

// Activity entry point that wires three pieces together:
// 1. FocusViewModel (holds session/timer state and talks to Room)
// 2. UbicomSensorEngine (reads physical sensors and plays vibration patterns)
// 3. UbiFocusedAppShell (renders the top bar, tabs, and swipeable pager)
class MainActivity : ComponentActivity() {

    private val viewModel: FocusViewModel by viewModels()
    private lateinit var sensorEngine: UbicomSensorEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sensor callbacks are passed into ViewModel methods so state updates and haptics stay in sync.
        sensorEngine = UbicomSensorEngine(this) { snapshot ->
            val hapticEvent = viewModel.onHardwareContextUpdated(
                snapshot = snapshot,
                onTargetReached = { sensorEngine.startCompletionAlarmHaptic() },
                onSafetyTimeout = { sensorEngine.cancelHaptics() }
            )
            when (hapticEvent) {
                1 -> sensorEngine.triggerFocusStartHaptic()
                2 -> sensorEngine.triggerInterruptionHaptic()
                3 -> sensorEngine.cancelHaptics()
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsState()

            UbiFocusedAppShell(
                uiState = uiState,
                onSmartFocusChanged = { enabled ->
                    viewModel.setSmartFocusEnabled(
                        enabled = enabled,
                        onCancelHaptics = { sensorEngine.cancelHaptics() }
                    )
                },
                onTargetMinutesSelected = { mins ->
                    viewModel.setTargetMinutes(mins)
                },
                onSimFaceDown = {
                    val started = viewModel.simulateFaceDown(
                        onTargetReached = { sensorEngine.startCompletionAlarmHaptic() },
                        onSafetyTimeout = { sensorEngine.cancelHaptics() }
                    )
                    if (started) sensorEngine.triggerFocusStartHaptic()
                },
                onSimPickup = {
                    val interrupted = viewModel.simulatePickup(
                        onCancelHaptics = { sensorEngine.cancelHaptics() }
                    )
                    if (interrupted) sensorEngine.triggerInterruptionHaptic()
                },
                onSimFinish = {
                    viewModel.completeAndLogSession(
                        onCancelHaptics = { sensorEngine.cancelHaptics() }
                    )
                },
                onClearHistory = {
                    viewModel.clearHistory()
                }
            )
        }
    }

    // Start sensor listeners when the user brings the app to the foreground.
    override fun onResume() {
        super.onResume()
        sensorEngine.startListening()
    }

    // Stop sensor listeners and vibration when the activity leaves the foreground.
    override fun onPause() {
        super.onPause()
        sensorEngine.stopListening()
    }
}

// Top-level UI shell hosting the header, tab strip, and HorizontalPager between
// DashboardScreen (page 0) and HistoryScreen (page 1).
@Composable
fun UbiFocusedAppShell(
    uiState: FocusUiState,
    onSmartFocusChanged: (Boolean) -> Unit,
    onTargetMinutesSelected: (Int) -> Unit,
    onSimFaceDown: () -> Unit,
    onSimPickup: () -> Unit,
    onSimFinish: () -> Unit,
    onClearHistory: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    val tabs = listOf("Live Focus", "History (${uiState.sessionHistory.size})")
    val activeScreenLabel = if (pagerState.currentPage == 0) "SCREEN: LIVE FOCUS" else "SCREEN: HISTORY"

    Scaffold(
        containerColor = Background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Background)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "UbiFocused",
                            color = TextOffWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeScreenLabel,
                            color = Accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "CONTEXT COMPANION",
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = Background,
                    contentColor = Accent,
                    indicator = { tabPositions ->
                        if (pagerState.currentPage < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                                color = Accent
                            )
                        }
                    }
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = {
                                coroutineScope.launch { pagerState.animateScrollToPage(index) }
                            },
                            text = {
                                Text(
                                    text = title,
                                    color = if (pagerState.currentPage == index) Accent else TextMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (page) {
                0 -> DashboardScreen(
                    uiState = uiState,
                    onSmartFocusChanged = onSmartFocusChanged,
                    onTargetMinutesSelected = onTargetMinutesSelected,
                    onSimFaceDown = onSimFaceDown,
                    onSimPickup = onSimPickup,
                    onSimFinish = onSimFinish
                )
                1 -> HistoryScreen(
                    sessions = uiState.sessionHistory,
                    onClearHistory = onClearHistory
                )
            }
        }
    }
}