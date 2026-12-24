package com.example

import android.Manifest
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainViewModel
import com.example.ui.components.PinDialog
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.CanhHocTheme
import com.example.util.Formatters
import com.example.vision.CameraController

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    MONITOR(R.string.tab_monitor, Icons.Rounded.Videocam, Icons.Outlined.Videocam, "nav_monitor"),
    STATS(R.string.tab_stats, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats"),
    SETTINGS(R.string.tab_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
    DIAGNOSTICS(R.string.tab_diagnostics, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck, "nav_diagnostics"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CanhHocTheme {
                CanhHocRootApp(
                    onKeepScreenOnChanged = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CanhHocRootApp(
    onKeepScreenOnChanged: (Boolean) -> Unit,
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val monitorState by viewModel.monitorState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessions by viewModel.allSessions.collectAsStateWithLifecycle()
    val dailySummaries by viewModel.dailySummaries.collectAsStateWithLifecycle()
    val recentEvents by viewModel.recentEvents.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val voiceStatus by viewModel.voiceStatus.collectAsStateWithLifecycle()
    val voiceStatusTextVi by viewModel.voiceStatusTextVi.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.MONITOR) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingPinLabel by remember { mutableStateOf("") }
    var exportBanner by remember { mutableStateOf<String?>(null) }

    fun guardWithPin(label: String, action: () -> Unit) {
        if (settings.isPinEnabled) {
            pendingPinLabel = label
            pendingPinAction = action
        } else {
            action()
        }
    }

    LaunchedEffect(settings.keepScreenOn) {
        onKeepScreenOnChanged(settings.keepScreenOn)
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val cameraController = remember {
        CameraController(
            context = context,
            powerSaverProvider = { viewModel.settings.value.powerSaverMode },
            onSnapshot = { snap -> viewModel.onFaceSnapshot(snap) },
            onHealthChanged = { health, err -> viewModel.onCameraHealthChanged(health, err) },
            shouldCaptureSceneProvider = viewModel::shouldCaptureSceneFrame,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> viewModel.refreshPermissionFlag() }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(uri) { msg -> exportBanner = msg }
        }
    }

    LaunchedEffect(monitorState.hasCameraPermission, lifecycleOwner) {
        if (monitorState.hasCameraPermission) {
            cameraController.bind(lifecycleOwner, previewView)
        } else {
            cameraController.unbind()
        }
    }

    DisposableEffect(Unit) {
        onDispose { cameraController.release() }
    }

    LaunchedEffect(currentTab) {
        if (currentTab == AppTab.DIAGNOSTICS) {
            viewModel.runDiagnostics()
        }
    }

    fun selectTab(tab: AppTab) {
        if (monitorState.touchLocked && tab != AppTab.MONITOR) return
        if (tab == AppTab.SETTINGS && currentTab != AppTab.SETTINGS) {
            guardWithPin("mở Cài đặt phụ huynh") { currentTab = tab }
        } else {
            currentTab = tab
        }
    }

    val hideBottomBar = monitorState.touchLocked || (currentTab == AppTab.MONITOR && settings.nightFocusMode)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !hideBottomBar) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !hideBottomBar) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    MonitorScreen(
                        state = monitorState,
                        settings = settings,
                        profiles = profiles,
                        previewView = previewView,
                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onStart = viewModel::startSessionManual,
                        onPause = { guardWithPin("Tạm nghỉ buổi học") { viewModel.pauseByParent() } },
                        onResume = viewModel::resumeByParent,
                        onEnd = { guardWithPin("Kết thúc buổi học") { viewModel.endSession() } },
                        onToggleMute = {
                            if (!monitorState.sirenMutedByUser) {
                                guardWithPin("Tắt còi cảnh báo") { viewModel.toggleSirenMute() }
                            } else {
                                viewModel.toggleSirenMute()
                            }
                        },
                        onTestSiren5s = { viewModel.startSirenTest5s() },
                        onCalibratePosture = viewModel::calibrateNormalPosture,
                        onToggleNightMode = viewModel::toggleNightFocusMode,
                        onToggleTouchLock = viewModel::toggleTouchLock,
                        onRequestTouchUnlock = {
                            guardWithPin("Mở khóa cảm ứng") { viewModel.setTouchLock(false) }
                        },
                        onSelectProfile = viewModel::selectProfile,
                        onSelectSubject = { sub -> viewModel.updateSettings { it.copy(lastSubject = sub) } },
                        onSelectTargetMinutes = { mins -> viewModel.updateSettings { it.copy(targetMinutes = mins) } },
                        onDismissSavedBanner = viewModel::dismissSavedBanner,
                        onDismissReminderBanner = viewModel::dismissReminderBanner,
                        onDismissCalibration = viewModel::clearCalibrationMessage,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (currentTab == AppTab.MONITOR) 1f else 0f)
                            .alpha(if (currentTab == AppTab.MONITOR) 1f else 0f)
                    )

                    if (currentTab != AppTab.MONITOR) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(2f),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            when (currentTab) {
                                AppTab.STATS -> StatsScreen(
                                    sessions = sessions,
                                    dailySummaries = dailySummaries,
                                    recentEvents = recentEvents,
                                    profiles = profiles,
                                    exportStatusBanner = exportBanner,
                                    onDismissExportBanner = { exportBanner = null },
                                    onExportCsv = {
                                        val filename = "canh_hoc_${Formatters.todayKey()}.csv"
                                        csvCreateLauncher.launch(filename)
                                    },
                                    onDeleteSession = viewModel::deleteSession,
                                    onDeleteAllSessions = viewModel::deleteAllSessions,
                                )
                                AppTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    profiles = profiles,
                                    schedules = schedules,
                                    voiceStatus = voiceStatus,
                                    voiceStatusTextVi = voiceStatusTextVi,
                                    sirenTestSecondsLeft = monitorState.sirenTestSecondsLeft,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onTestSiren5s = viewModel::startSirenTest5s,
                                    onTestPostureChime = viewModel::testPostureChime,
                                    onTestVietnameseVoice = viewModel::testVietnameseVoice,
                                    onOpenTtsSettings = viewModel::openSystemTtsSettings,
                                    onSetParentPin = viewModel::setParentPin,
                                    onVerifyParentPin = viewModel::verifyParentPin,
                                    onAddProfile = { name -> viewModel.addProfile(name, profiles.size % 4) },
                                    onSelectProfile = viewModel::selectProfile,
                                    onDeleteProfile = viewModel::deleteProfile,
                                    onAddSchedule = viewModel::addSchedule,
                                    onToggleSchedule = viewModel::toggleSchedule,
                                    onDeleteSchedule = viewModel::deleteSchedule,
                                    onRecalibrateScene = viewModel::recalibrateScene,
                                    sceneStatus = monitorState.sceneStatus,
                                )
                                AppTab.DIAGNOSTICS -> DiagnosticsScreen(
                                    items = diagnostics,
                                    onRunAllChecks = viewModel::runDiagnostics,
                                )
                                AppTab.MONITOR -> Unit
                            }
                        }
                    }
                }
            }
        }
    }

    val pinAction = pendingPinAction
    if (pinAction != null) {
        PinDialog(
            title = "Xác nhận PIN phụ huynh",
            subtitle = "Nhập mã PIN 4 số để $pendingPinLabel.",
            confirmLabel = "Xác nhận",
            onVerify = viewModel::verifyParentPin,
            onSuccess = {
                pendingPinAction = null
                pinAction()
            },
            onDismiss = { pendingPinAction = null }
        )
    }
}
