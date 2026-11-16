package com.example.ubifocused

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.example.ubifocused.ui.theme.*



class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UbiFocusedAppShell()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UbiFocusedAppShell(focusViewModel: FocusViewModel = viewModel()) {
    val uiState by focusViewModel.uiState.collectAsState()
    val tabs = listOf("Live Context", "Session Log")
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Instantiate and bind our Ubiquitous Sensor & Haptic Engine
    val sensorEngine = remember {
        lateinit var engine: UbicomSensorEngine
        engine = UbicomSensorEngine(context) { snapshot ->
            when (focusViewModel.onHardwareContextUpdated(snapshot)) {
                1 -> engine.triggerFocusStartedHaptic()
                2 -> engine.triggerInterruptionWarningHaptic()
            }
        }
        engine
    }

    // Automatically register/unregister hardware listeners with the Compose lifecycle
    DisposableEffect(Unit) {
        sensorEngine.startListening()
        onDispose {
            sensorEngine.stopListening()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "UbiFocused",
                        color = TextOffWhite,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CardBackground)
            )
        },
        containerColor = Background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = CardBackground,
                contentColor = Accent,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                        color = Accent
                    )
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
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                when (pageIndex) {
                    0 -> {
                        DashboardScreen(
                            uiState = uiState,
                            onArmChanged = { isChecked -> focusViewModel.setSystemArmed(isChecked) },
                            onSimFaceDown = {
                                if (focusViewModel.onFaceDownDeskDetected()) {
                                    sensorEngine.triggerFocusStartedHaptic()
                                }
                            },
                            onSimPickup = {
                                if (focusViewModel.onDevicePickedUp()) {
                                    sensorEngine.triggerInterruptionWarningHaptic()
                                }
                            },
                            onSimFinish = { focusViewModel.completeAndLogSession() }
                        )
                    }
                    1 -> {
                        HistoryScreen(
                            uiState = uiState,
                            onClearHistory = { focusViewModel.clearHistory() }
                        )
                    }
                }
            }
        }
    }
}