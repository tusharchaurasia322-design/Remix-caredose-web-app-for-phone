package com.example

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AddMedicineVoiceStep
import com.example.data.model.AppMode
import com.example.data.model.PairingStatus
import com.example.data.model.UiTab
import com.example.data.model.UserRole
import com.example.data.model.VoiceModalPhase
import com.example.services.CaregiverAssistantEngine
import com.example.services.DeviceSecurityInspector
import com.example.services.GoogleAuthHelper
import com.example.services.I18nService
import com.example.services.ReminderActionReceiver
import com.example.services.ReminderAlarmScheduler
import com.example.services.TKey
import com.example.services.configureAppCheck
import com.example.ui.components.AssistantListeningBar
import com.example.ui.components.FloatingAccessibilityButton
import com.example.ui.components.HeaderBar
import com.example.ui.components.SpokenCaptionBanner
import com.example.ui.modals.AccessibilityOnboardingModal
import com.example.ui.modals.AccessibilitySettingsModal
import com.example.ui.modals.AddChoiceModal
import com.example.ui.modals.AuditGuideModal
import com.example.ui.modals.ContinueAsGuardianPromptDialog
import com.example.ui.modals.DueDoseModal
import com.example.ui.modals.EditMyProfileModal
import com.example.ui.modals.GuardianModal
import com.example.ui.modals.IncomingPairRequestDialog
import com.example.ui.modals.MedicineModal
import com.example.ui.modals.PatientModal
import com.example.ui.modals.QrScannerModal
import com.example.ui.modals.SasVerificationDialog
import com.example.ui.modals.ScannedProfilePreviewDialog
import com.example.ui.modals.SecurityLockOverlay
import com.example.ui.modals.TimedReminderDialog
import com.example.ui.modals.VoiceAssistantModal
import com.example.ui.screens.FirstRunWizardScreen
import com.example.ui.screens.GuardianHubScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MedicinesScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SimulationScreen
import com.example.ui.theme.CareDoseTheme
import com.example.viewmodel.CareDoseUiState
import com.example.viewmodel.CareDoseViewModel
import kotlinx.coroutines.launch

private data class PendingNotificationLaunch(
    val doseId: String?,
    val isTimedReminder: Boolean,
    val timedReminderId: String?
)

class MainActivity : ComponentActivity() {
    private var deepLinkUrlState by mutableStateOf<String?>(null)
    private var pendingNotificationLaunch by mutableStateOf<PendingNotificationLaunch?>(null)

    private fun extractNotificationLaunch(intent: Intent?): PendingNotificationLaunch? {
        if (intent == null) return null
        val doseId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_DOSE_ID)
        val isTimed = intent.getBooleanExtra(ReminderAlarmScheduler.EXTRA_IS_TIMED_REMINDER, false)
        val timedId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_TIMED_REMINDER_ID)
        return if (!doseId.isNullOrBlank() || (isTimed && !timedId.isNullOrBlank())) {
            PendingNotificationLaunch(doseId = doseId, isTimedReminder = isTimed, timedReminderId = timedId)
        } else {
            null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        window?.decorView?.filterTouchesWhenObscured = true
        enableEdgeToEdge()
        deepLinkUrlState = intent?.dataString
        pendingNotificationLaunch = extractNotificationLaunch(intent)
        setContent {
            val viewModel: CareDoseViewModel = viewModel()
            LaunchedEffect(deepLinkUrlState) {
                deepLinkUrlState?.let { url ->
                    viewModel.handleIncomingDeepLink(url)
                    deepLinkUrlState = null
                }
            }
            LaunchedEffect(pendingNotificationLaunch) {
                pendingNotificationLaunch?.let { launch ->
                    viewModel.openDoseFromNotification(
                        doseId = launch.doseId,
                        isTimedReminder = launch.isTimedReminder,
                        timedReminderId = launch.timedReminderId
                    )
                    pendingNotificationLaunch = null
                }
            }
            CareDoseApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkUrlState = intent.dataString
        pendingNotificationLaunch = extractNotificationLaunch(intent)
    }
}

private fun areAppNotificationsEnabled(context: Context): Boolean {
    val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private data class NavTabItem(
    val tab: UiTab,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun CareDoseApp(viewModel: CareDoseViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings
    val lang = settings.language
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(view) {
        view.rootView.filterTouchesWhenObscured = true
        onDispose {}
    }

    DisposableEffect(context, uiState.securityPrefs.flagSecureEnabled) {
        val window = (context as? Activity)?.window
        if (uiState.securityPrefs.flagSecureEnabled && !DeviceSecurityInspector.isEmulatorDevice()) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {}
    }

    DisposableEffect(context, uiState.securityPrefs.screenshotDetectionEnabled) {
        val activity = context as? Activity
        if (activity != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            uiState.securityPrefs.screenshotDetectionEnabled
        ) {
            val callback = Activity.ScreenCaptureCallback {
                viewModel.recordScreenshotDetected()
            }
            val registered = runCatching {
                activity.registerScreenCaptureCallback(context.mainExecutor, callback)
                true
            }.getOrDefault(false)
            onDispose {
                if (registered) {
                    runCatching { activity.unregisterScreenCaptureCallback(callback) }
                }
            }
        } else {
            onDispose {}
        }
    }

    val triggerGoogleSignIn = remember(context, credentialManager) {
        {
            GoogleAuthHelper.onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    viewModel.showBanner("Signed in for live encrypted guardian alerts.")
                },
                onAuthError = { msg -> viewModel.showBanner(msg) },
                scope = coroutineScope,
                onAuthCancelled = { /* user dismissed prompt */ }
            )
        }
    }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val currentOnline = runCatching {
            val activeNet = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(activeNet)
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(true)
        viewModel.setNetworkOnline(currentOnline)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModel.setNetworkOnline(true)
            }

            override fun onLost(network: Network) {
                viewModel.setNetworkOnline(false)
            }
        }
        val registered = runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(req, callback)
            true
        }.getOrDefault(false)

        onDispose {
            if (registered) {
                runCatching { cm?.unregisterNetworkCallback(callback) }
            }
        }
    }

    var pendingMicAction by remember { mutableStateOf<String?>(null) }
    var pendingFallbackFromTest by remember { mutableStateOf(false) }

    val systemSpeechFallbackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        } else {
            emptyList()
        }
        viewModel.handleSystemVoiceFallbackResults(matches, fromTestButton = pendingFallbackFromTest)
    }

    LaunchedEffect(viewModel) {
        viewModel.systemSpeechFallbackRequests.collect { fromTest ->
            pendingFallbackFromTest = fromTest
            runCatching {
                val intent = viewModel.voiceManager.buildRecognizerIntent(uiState.settings.language.speechLangCode)
                systemSpeechFallbackLauncher.launch(intent)
            }.onFailure {
                viewModel.onSystemSpeechFallbackFailed("Speech recognition dialog could not open on this device. You can type your command below.")
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setHasMicPermission(granted)
        if (granted) {
            when (pendingMicAction) {
                "TEST_ONCE" -> viewModel.testAssistantOnce()
                "OPEN_VOICE_MODAL" -> viewModel.openVoiceAssistantModal()
                else -> viewModel.startManualAssistantListen()
            }
        } else {
            if (pendingMicAction == "OPEN_VOICE_MODAL") {
                viewModel.openVoiceAssistantModal()
            } else {
                viewModel.showBanner("Microphone permission denied. Touch buttons work normally; enable Microphone in App Settings anytime.")
            }
        }
        pendingMicAction = null
    }

    val requestMicAndRun = remember(context) {
        { action: String ->
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            viewModel.setHasMicPermission(granted)
            if (granted) {
                when (action) {
                    "TEST_ONCE" -> viewModel.testAssistantOnce()
                    "OPEN_VOICE_MODAL" -> viewModel.openVoiceAssistantModal()
                    else -> viewModel.startManualAssistantListen()
                }
            } else {
                pendingMicAction = action
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val enabled = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        viewModel.updateNotificationPermissionState(enabled, markedDenied = !enabled)
        if (enabled) {
            viewModel.showBanner("Medication notifications enabled.")
        } else {
            viewModel.showBanner("Notifications disabled. Enable notifications in Settings to receive alerts when CareDose is closed.")
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.setHasMicPermission(hasMic)
                    val notifEnabled = areAppNotificationsEnabled(context)
                    viewModel.updateNotificationPermissionState(
                        granted = notifEnabled,
                        markedDenied = uiState.notificationPermissionDenied && !notifEnabled
                    )
                    viewModel.refreshPermissionHealth()
                    viewModel.setAppInForeground(true)
                    viewModel.onAppForegrounded()
                    viewModel.flushQueuedAlertsAndSync()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.setAppInForeground(false)
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == ReminderActionReceiver.ACTION_STATE_CHANGED) {
                    coroutineScope.launch {
                        viewModel.syncPromptsFromExternalAction()
                    }
                }
            }
        }
        val filter = IntentFilter(ReminderActionReceiver.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val runtimePermsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        if (GoogleAuthHelper.isConfigured(context)) {
            GoogleAuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { viewModel.flushQueuedAlertsAndSync() },
                onUnauthenticated = { },
                scope = coroutineScope
            )
        }
        val permsToRequest = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.BLUETOOTH_SCAN)
                }
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.BLUETOOTH_CONNECT)
                }
            }
        }
        if (permsToRequest.isNotEmpty()) {
            runtimePermsLauncher.launch(permsToRequest.toTypedArray())
        }
    }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    BackHandler(enabled = uiState.showFirstRunWizard && uiState.wizardCanCancel) {
        viewModel.cancelSetupWizard()
    }

    BackHandler(
        enabled = !uiState.showFirstRunWizard &&
            (uiState.activeTab == UiTab.SIMULATION || uiState.activeTab == UiTab.HELP || uiState.activeTab == UiTab.PERMISSIONS || uiState.activeTab == UiTab.SECURITY)
    ) {
        viewModel.setActiveTab(UiTab.SETTINGS)
    }

    BackHandler(
        enabled = !uiState.showFirstRunWizard &&
            uiState.activeTab != UiTab.SCHEDULE &&
            uiState.activeTab != UiTab.SIMULATION &&
            uiState.activeTab != UiTab.HELP &&
            uiState.activeTab != UiTab.PERMISSIONS &&
            uiState.activeTab != UiTab.SECURITY
    ) {
        viewModel.setActiveTab(UiTab.SCHEDULE)
    }

    CareDoseTheme(
        highContrast = settings.highContrast,
        fontSizeOption = settings.fontSize
    ) {
        if (!uiState.isDataLoaded) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@CareDoseTheme
        }

        if (uiState.showFirstRunWizard) {
            FirstRunWizardScreen(
                initialSettings = settings,
                existingPatient = uiState.activePatient,
                existingMyProfile = uiState.myProfile,
                existingMedicines = uiState.allMedicines,
                canCancel = uiState.wizardCanCancel,
                startInGuardianWizard = uiState.wizardStartAsGuardian,
                onLanguageSelected = { newLang ->
                    viewModel.updateSettings { it.copy(language = newLang) }
                },
                onSpeakSample = { text, sampleLang ->
                    viewModel.soundEngine.speak(
                        text = text,
                        enabled = true,
                        speechLangCode = sampleLang.speechLangCode,
                        rate = settings.ttsRate
                    )
                },
                onSavePhotoUri = { uri -> viewModel.saveBottlePhoto(uri) },
                onCompletePatientWizard = { patient, meds, updatedSettings ->
                    viewModel.completePatientWizard(patient, meds, updatedSettings)
                },
                onCompleteGuardianWizard = { profile, updatedSettings ->
                    viewModel.completeGuardianWizard(profile, updatedSettings)
                },
                onCancel = { viewModel.cancelSetupWizard() }
            )
        } else {
            val isGuardianRole = uiState.appMode == AppMode.GUARDIAN
            val navItems = buildList {
                add(
                    NavTabItem(
                        tab = UiTab.SCHEDULE,
                        label = if (isGuardianRole) I18nService.t(TKey.PATIENTS_TAB, lang) else I18nService.t(TKey.SCHEDULE, lang),
                        icon = Icons.Filled.CalendarMonth
                    )
                )
                if (!isGuardianRole) {
                    add(NavTabItem(UiTab.MEDS, I18nService.t(TKey.MEDICINES, lang), Icons.Filled.Medication))
                }
                add(
                    NavTabItem(
                        UiTab.GUARDIANS,
                        I18nService.t(TKey.GUARDIANS, lang),
                        Icons.Filled.Shield,
                        badgeCount = uiState.activeAlerts.size
                    )
                )
                if (!settings.simplifiedMode) {
                    add(NavTabItem(UiTab.HISTORY, I18nService.t(TKey.HISTORY, lang), Icons.Filled.History))
                    add(NavTabItem(UiTab.PROFILE, I18nService.t(TKey.PROFILE, lang), Icons.Filled.Person))
                    add(NavTabItem(UiTab.SETTINGS, I18nService.t(TKey.SETTINGS, lang), Icons.Filled.Settings))
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 640.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        Column {
                            HeaderBar(
                                settings = settings,
                                appMode = uiState.appMode,
                                activePatient = uiState.activePatient,
                                patients = uiState.patients,
                                onSelectPatient = { viewModel.selectPatient(it) },
                                onOpenAddPatient = { viewModel.openPatientModal(null) },
                                onSetAppMode = { viewModel.setAppMode(it) },
                                onOpenAccessibilitySettings = { viewModel.setShowAccessibilityModal(true) },
                                onToggleHighContrast = { viewModel.toggleHighContrast() },
                                onOpenAuditGuide = { viewModel.setShowAuditGuide(true) },
                                onOpenHelp = { viewModel.setActiveTab(UiTab.HELP) },
                                onOpenQrScanner = { viewModel.setShowQrScanner(true) }
                            )
                            SpokenCaptionBanner(
                                captionState = uiState.captionState,
                                language = lang,
                                onStopSpeech = { viewModel.soundEngine.stopSpeech() }
                            )
                            if (!isGuardianRole && (settings.caregiverAssistantEnabled || settings.voiceCommandsEnabled)) {
                                val barName = if (settings.caregiverAssistantEnabled) {
                                    CaregiverAssistantEngine.effectiveName(settings.caregiverName)
                                } else {
                                    "CareDose"
                                }
                                AssistantListeningBar(
                                    assistantName = barName,
                                    voiceStatus = uiState.voiceStatus,
                                    isPaused = uiState.isAssistantPaused,
                                    hasMicPermission = uiState.hasMicPermission,
                                    isSpeechAvailable = uiState.isSpeechRecognitionAvailable,
                                    pendingDisambiguationOptions = uiState.pendingDisambiguationOptions,
                                    voiceTranscript = uiState.voiceTranscript,
                                    onRequestMicAndListen = { requestMicAndRun("MANUAL_LISTEN") },
                                    onTogglePause = { viewModel.toggleAssistantPaused() }
                                )
                            }
                            if (uiState.addMedicineVoiceDraft.step != AddMedicineVoiceStep.IDLE) {
                                val draft = uiState.addMedicineVoiceDraft
                                val stepLabel = when (draft.step) {
                                    AddMedicineVoiceStep.ASK_NAME -> "Say medicine name"
                                    AddMedicineVoiceStep.ASK_TIME -> "Say dose time (e.g. 6:35 PM)"
                                    AddMedicineVoiceStep.ASK_DOSAGE -> "Say dosage (e.g. 500mg)"
                                    AddMedicineVoiceStep.CONFIRM_SAVE -> "Say YES to save ${draft.name} at ${CaregiverAssistantEngine.formatTime12Hour(draft.timeHHmm)}"
                                    AddMedicineVoiceStep.IDLE -> ""
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                        .testTag("voice_add_medicine_strip"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Adding medicine by voice",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = stepLabel,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        TextButton(
                                            onClick = { viewModel.cancelAddMedicineVoiceFlow() },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                            uiState.activeEarlyReminder?.let { earlyBanner ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                        .testTag("early_reminder_popup_banner"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.NotificationsActive,
                                                    contentDescription = earlyBanner.title,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        text = earlyBanner.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "${earlyBanner.med.name} • ${earlyBanner.med.dosage}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = earlyBanner.subtitle,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { viewModel.dismissEarlyReminderBanner() },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Dismiss reminder"
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    viewModel.confirmDose(earlyBanner.dose, earlyBanner.med, true)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("early_banner_taken_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Taken")
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.snoozeDueDose(earlyBanner.dose) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("early_banner_snooze_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Snooze,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Snooze")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!isWideScreen) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                navItems.forEach { item ->
                                    val isSelected = uiState.activeTab == item.tab ||
                                        (item.tab == UiTab.SETTINGS && (uiState.activeTab == UiTab.SIMULATION || uiState.activeTab == UiTab.HELP || uiState.activeTab == UiTab.PERMISSIONS || uiState.activeTab == UiTab.SECURITY))
                                    NavigationBarItem(
                                        selected = isSelected,
                                        onClick = { viewModel.setActiveTab(item.tab) },
                                        icon = {
                                            if (item.badgeCount > 0) {
                                                BadgedBox(badge = { Badge { Text("${item.badgeCount}") } }) {
                                                    Icon(item.icon, contentDescription = item.label)
                                                }
                                            } else {
                                                Icon(item.icon, contentDescription = item.label)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FloatingActionButton(
                                onClick = { requestMicAndRun("OPEN_VOICE_MODAL") },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("main_mic_fab")
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = "Voice assistant microphone")
                            }
                            if (!settings.simplifiedMode) {
                                FloatingActionButton(
                                    onClick = { viewModel.setShowAddChoiceModal(true) },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("main_add_fab")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Add patient, guardian, or medication")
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
                        if (isWideScreen) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                navItems.forEach { item ->
                                    val isSelected = uiState.activeTab == item.tab ||
                                        (item.tab == UiTab.SETTINGS && (uiState.activeTab == UiTab.SIMULATION || uiState.activeTab == UiTab.HELP || uiState.activeTab == UiTab.PERMISSIONS || uiState.activeTab == UiTab.SECURITY))
                                    NavigationRailItem(
                                        selected = isSelected,
                                        onClick = { viewModel.setActiveTab(item.tab) },
                                        icon = {
                                            if (item.badgeCount > 0) {
                                                BadgedBox(badge = { Badge { Text("${item.badgeCount}") } }) {
                                                    Icon(item.icon, contentDescription = item.label)
                                                }
                                            } else {
                                                Icon(item.icon, contentDescription = item.label)
                                            }
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag("rail_${item.tab.name.lowercase()}")
                                    )
                                }
                            }
                            VerticalDivider()
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            if (isWideScreen && uiState.appMode == AppMode.DUAL &&
                                (uiState.activeTab == UiTab.SCHEDULE || uiState.activeTab == UiTab.GUARDIANS)
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        RenderScheduleScreen(uiState, viewModel)
                                    }
                                    VerticalDivider()
                                    Box(modifier = Modifier.weight(1f)) {
                                        RenderGuardianScreen(
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            onSignInGoogleRelay = triggerGoogleSignIn,
                                            onSignOutGoogleRelay = { viewModel.signOutGoogleRelay(credentialManager) }
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 720.dp)
                                ) {
                                    when (uiState.activeTab) {
                                        UiTab.SCHEDULE -> RenderScheduleScreen(uiState, viewModel)
                                        UiTab.MEDS -> MedicinesScreen(
                                            uiState = uiState,
                                            onAddMedicine = { viewModel.openMedicineModal(null) },
                                            onEditMedicine = { viewModel.openMedicineModal(it) },
                                            onDeleteMedicine = { viewModel.deleteMedicine(it) },
                                            onRefillMedicine = { med, qty -> viewModel.refillMedicine(med, qty) },
                                            onTestDuePrompt = { dose, med -> viewModel.triggerDueDosePrompt(dose, med) },
                                            onRefreshNlpInsight = { viewModel.refreshScheduleNlpInsight() }
                                        )
                                        UiTab.GUARDIANS -> RenderGuardianScreen(
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            onSignInGoogleRelay = triggerGoogleSignIn,
                                            onSignOutGoogleRelay = { viewModel.signOutGoogleRelay(credentialManager) }
                                        )
                                        UiTab.HISTORY -> HistoryScreen(
                                            uiState = uiState,
                                            onExportAuditJson = { viewModel.buildAuditJsonExport() }
                                        )
                                        UiTab.PROFILE -> ProfileScreen(
                                            uiState = uiState,
                                            onEditProfile = { viewModel.setShowEditMyProfileModal(true) },
                                            onUpdateQrSharePrefs = { viewModel.updateQrSharePrefs(it) },
                                            onOpenQrScanner = { viewModel.setShowQrScanner(true) },
                                            onShowMessage = { viewModel.showBanner(it) }
                                        )
                                        UiTab.SETTINGS -> SettingsScreen(
                                            uiState = uiState,
                                            onRunSetupAgain = { viewModel.reopenSetupWizard() },
                                            onEraseEverything = { viewModel.eraseEverythingAndReset() },
                                            onOpenAccessibilitySettings = { viewModel.setShowAccessibilityModal(true) },
                                            onToggleVoiceCommands = { enabled ->
                                                viewModel.updateSettings { it.copy(voiceCommandsEnabled = enabled) }
                                            },
                                            onUpdateQrSharePrefs = { viewModel.updateQrSharePrefs(it) },
                                            onToggleDualMode = { enabled -> viewModel.toggleDualTestMode(enabled) },
                                            onOpenTestingTab = { viewModel.setActiveTab(UiTab.SIMULATION) },
                                            onTestJoinUrl = { url -> viewModel.handleIncomingDeepLink(url) },
                                            onOpenHelpTab = { viewModel.setActiveTab(UiTab.HELP) },
                                            onOpenAuditGuide = { viewModel.setShowAuditGuide(true) },
                                            onSignInGoogleRelay = triggerGoogleSignIn,
                                            onSignOutGoogleRelay = { viewModel.signOutGoogleRelay(credentialManager) },
                                            onOpenQrScanner = { viewModel.setShowQrScanner(true) },
                                            onUpdateAccessibilitySettings = { viewModel.updateSettings(it) },
                                            onTestAssistantOnce = { requestMicAndRun("TEST_ONCE") },
                                            onPreviewAssistantVoice = { viewModel.previewAssistantVoice() },
                                            onRunSelfTest = { viewModel.runSelfTest() },
                                            onEnableNotifications = {
                                                val needsRuntimePrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                    ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.POST_NOTIFICATIONS
                                                    ) != PackageManager.PERMISSION_GRANTED &&
                                                    !uiState.notificationPermissionDenied
                                                if (needsRuntimePrompt) {
                                                    viewModel.requestNotificationRationaleFromSettings()
                                                } else {
                                                    openAppNotificationSettings(context)
                                                }
                                            },
                                            onOpenPermissionsScreen = { viewModel.setActiveTab(UiTab.PERMISSIONS) },
                                            onOpenSecurityCenter = { viewModel.setActiveTab(UiTab.SECURITY) }
                                        )
                                        UiTab.SIMULATION -> SimulationScreen(
                                            uiState = uiState,
                                            onRunScenario1DueDose = { viewModel.runScenario1ImmediateDueDose() },
                                            onRunScenario2MissedDose = { viewModel.runScenario2Simulate5MinMissedDose() },
                                            onRunScenario3Silence49h = { viewModel.runScenario3Simulate49hSilence() },
                                            onRunScenario4AudioChimes = { viewModel.runScenario4TestAudioChimes() },
                                            onRunScenario5CryptoRoundtrip = { viewModel.runScenario5CryptoRoundtrip() },
                                            onRunScenario6ArchiveObsolete = { viewModel.runScenario6ArchiveObsoleteAlerts() },
                                            onLoadDemo = { viewModel.loadDemoData() }
                                        )
                                        UiTab.HELP -> HelpScreen(
                                            uiState = uiState,
                                            onOpenAuditGuide = { viewModel.setShowAuditGuide(true) },
                                            onShowMessage = { viewModel.showBanner(it) }
                                        )
                                        UiTab.PERMISSIONS -> PermissionsScreen(
                                            health = uiState.permissionHealth,
                                            onRefresh = { viewModel.refreshPermissionHealth() },
                                            onBack = { viewModel.setActiveTab(UiTab.SETTINGS) }
                                        )
                                        UiTab.SECURITY -> SecurityCenterScreen(
                                            securityPrefs = uiState.securityPrefs,
                                            posture = uiState.securityPosture,
                                            auditLog = uiState.securityAuditLog,
                                            deviceFingerprint = uiState.deviceFingerprint,
                                            onBack = { viewModel.setActiveTab(UiTab.SETTINGS) },
                                            onSetCustomPin = { pin -> viewModel.setCustomAppPin(pin) },
                                            onRemoveCustomPin = { viewModel.removeCustomAppPin() },
                                            onToggleAppLock = { enabled -> viewModel.toggleAppLock(enabled) },
                                            onToggleBiometricUnlock = { enabled -> viewModel.toggleBiometricUnlock(enabled) },
                                            onSetAutoLockTimeout = { sec -> viewModel.setAutoLockTimeout(sec) },
                                            onToggleFlagSecure = { enabled -> viewModel.toggleFlagSecure(enabled) },
                                            onToggleScreenshotDetection = { enabled -> viewModel.toggleScreenshotDetection(enabled) },
                                            onToggleStrictLocalNlpOnly = { enabled -> viewModel.toggleStrictLocalNlpOnly(enabled) },
                                            onToggleRedactCloudNlpPii = { enabled -> viewModel.toggleRedactCloudNlpPii(enabled) },
                                            onToggleRequireSignedQr = { enabled -> viewModel.toggleRequireSignedQr(enabled) },
                                            onLockAppNow = { viewModel.lockAppNow() },
                                            onRotateKeys = { viewModel.rotatePairingKeys() },
                                            onClearAuditLog = { viewModel.clearSecurityAuditLog() },
                                            onPanicWipe = { viewModel.runPanicWipe(credentialManager) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.dueDosePrompt == null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 14.dp, bottom = if (isWideScreen) 24.dp else 96.dp)
                    ) {
                        FloatingAccessibilityButton(
                            offsetX = settings.floatingBtnOffsetX,
                            offsetY = settings.floatingBtnOffsetY,
                            highContrast = settings.highContrast,
                            onDragDelta = { dx, dy -> viewModel.updateFloatingButtonOffset(dx, dy) },
                            onClick = { viewModel.setShowAccessibilityModal(true) }
                        )
                    }
                }
            }
        }

        // Active Modals

        val showVoiceModalOverlay = uiState.voiceSession.isOpen &&
            !(uiState.voiceSession.phase == VoiceModalPhase.REVIEW_CONFIRM &&
                (uiState.showPatientModal || uiState.showGuardianModal || uiState.showMedicineModal))

        if (showVoiceModalOverlay) {
            VoiceAssistantModal(
                session = uiState.voiceSession,
                voiceStatus = uiState.voiceStatus,
                liveTranscript = uiState.voiceTranscript,
                voiceErrorMessage = uiState.voiceErrorMessage,
                hasMicPermission = uiState.hasMicPermission,
                isSpeechAvailable = uiState.isSpeechRecognitionAvailable,
                recorderState = uiState.voiceRecorderState,
                recorderElapsedSec = uiState.voiceRecorderElapsedSec,
                recorderError = uiState.voiceRecorderError,
                onMicPermissionResult = { granted -> viewModel.setHasMicPermission(granted) },
                onRetryListen = { viewModel.retryVoiceSessionListen() },
                onConfirmSave = { viewModel.confirmAndSaveVoiceSession() },
                onCancel = { viewModel.cancelVoiceSession() },
                onSubmitTypedCommand = { cmd ->
                    viewModel.handleAssistantTranscript(cmd, fromTestButton = false, requireWakeWord = false)
                },
                onStartRecordVoiceNote = { viewModel.startVoiceNoteRecording("voice_med") },
                onStopRecordVoiceNote = { viewModel.stopVoiceNoteRecording() },
                onPlayVoiceNote = { path -> viewModel.playVoiceNotePreview(path) },
                onStopVoiceNoteAudio = { viewModel.stopVoiceNoteAudio() },
                onDeleteVoiceNote = { path -> viewModel.deleteVoiceNoteFile(path) }
            )
        }

        if (uiState.showAddChoiceModal) {
            AddChoiceModal(
                language = lang,
                onAddPatient = {
                    viewModel.setShowAddChoiceModal(false)
                    viewModel.openPatientModal(null)
                },
                onAddGuardian = {
                    viewModel.setShowAddChoiceModal(false)
                    viewModel.openGuardianModal(true)
                },
                onAddMedicine = {
                    viewModel.setShowAddChoiceModal(false)
                    viewModel.openMedicineModal(null)
                },
                onDismiss = { viewModel.setShowAddChoiceModal(false) }
            )
        }

        if (uiState.showPatientModal) {
            PatientModal(
                initialPatient = uiState.editingPatient,
                settings = settings,
                onSavePatient = {
                    viewModel.savePatient(it)
                    if (uiState.voiceSession.isOpen) viewModel.cancelVoiceSession()
                },
                onDismiss = { viewModel.closePatientModal() },
                voicePrefill = uiState.voicePrefillPatient,
                voiceSession = uiState.voiceSession,
                onVoiceRetry = { viewModel.retryVoiceSessionListen() }
            )
        }

        if (uiState.showEditMyProfileModal) {
            val currentRole = uiState.myProfile?.role ?: uiState.appRolePrefs.role ?: UserRole.PATIENT
            EditMyProfileModal(
                initialMyProfile = uiState.myProfile,
                activePatient = uiState.activePatient,
                currentRole = currentRole,
                preferredLanguageCode = lang.code,
                onSave = { viewModel.saveMyProfile(it) },
                onDismiss = { viewModel.setShowEditMyProfileModal(false) }
            )
        }

        if (uiState.showGuardianModal) {
            GuardianModal(
                language = lang,
                onSaveGuardian = { name, phone, rel, conn ->
                    viewModel.saveGuardian(name, phone, rel, conn)
                    if (uiState.voiceSession.isOpen) viewModel.cancelVoiceSession()
                },
                onDismiss = { viewModel.openGuardianModal(false) },
                voicePrefill = uiState.voicePrefillGuardian,
                voiceSession = uiState.voiceSession,
                onVoiceRetry = { viewModel.retryVoiceSessionListen() }
            )
        }

        if (uiState.showMedicineModal) {
            MedicineModal(
                patientId = uiState.activePatient?.id.orEmpty(),
                initialMedicine = uiState.editingMedicine,
                settings = settings,
                onSavePhotoUri = { uri -> viewModel.saveBottlePhoto(uri) },
                onSaveMedicine = { med, triggerNow ->
                    viewModel.saveMedicine(med, triggerNow)
                    if (uiState.voiceSession.isOpen) viewModel.cancelVoiceSession()
                },
                onDismiss = { viewModel.closeMedicineModal() },
                voicePrefill = uiState.voicePrefillMedicine,
                voiceSession = uiState.voiceSession,
                recorderState = uiState.voiceRecorderState,
                recorderElapsedSec = uiState.voiceRecorderElapsedSec,
                recorderError = uiState.voiceRecorderError,
                onStartRecordVoiceNote = {
                    viewModel.startVoiceNoteRecording(uiState.editingMedicine?.id ?: "med")
                },
                onStopRecordVoiceNote = { viewModel.stopVoiceNoteRecording() },
                onPlayVoiceNote = { path -> viewModel.playVoiceNotePreview(path) },
                onStopVoiceNoteAudio = { viewModel.stopVoiceNoteAudio() },
                onDeleteVoiceNote = { path -> viewModel.deleteVoiceNoteFile(path) },
                onVoiceRetry = { viewModel.retryVoiceSessionListen() }
            )
        }

        if (uiState.showAccessibilityModal) {
            AccessibilitySettingsModal(
                settings = settings,
                ttsSupported = uiState.ttsSupported,
                onUpdateSettings = { viewModel.updateSettings(it) },
                onTestAccessibility = { viewModel.runScenario4TestAudioChimes() },
                onSpeakSample = { sampleText, sampleLang ->
                    viewModel.soundEngine.speak(
                        text = sampleText,
                        enabled = true,
                        speechLangCode = sampleLang.speechLangCode,
                        rate = settings.ttsRate
                    )
                },
                onResetFloatingBtn = { viewModel.resetFloatingButtonPosition() },
                onResetDefaults = { viewModel.resetAccessibilityDefaults() },
                onDismiss = { viewModel.setShowAccessibilityModal(false) }
            )
        }

        if (uiState.showOnboarding) {
            AccessibilityOnboardingModal(
                initialSettings = settings,
                onComplete = { viewModel.completeOnboarding(it) },
                onSkip = { viewModel.skipOnboarding() }
            )
        }

        if (uiState.showAuditGuide) {
            AuditGuideModal(onDismiss = { viewModel.setShowAuditGuide(false) })
        }

        if (uiState.showQrScanner) {
            QrScannerModal(
                onDecodedJoinProfile = { decoded -> viewModel.onScannerDecodedProfile(decoded) },
                onDismiss = { viewModel.setShowQrScanner(false) }
            )
        }

        uiState.pendingContinueAsGuardian?.let { pendingDecoded ->
            ContinueAsGuardianPromptDialog(
                decoded = pendingDecoded,
                onContinueAsGuardian = { viewModel.confirmContinueAsGuardian() },
                onDismiss = { viewModel.dismissContinueAsGuardianPrompt() }
            )
        }

        uiState.scannedJoinProfile?.let { decoded ->
            val isAlreadyPaired = uiState.pairings.any {
                it.status == PairingStatus.PAIRED &&
                    (it.peerProfileId == decoded.profileId || (!decoded.publicKey.isNullOrBlank() && it.peerPublicKey == decoded.publicKey))
            }
            ScannedProfilePreviewDialog(
                decoded = decoded,
                isRelayConfigured = uiState.isRelayConfigured,
                isSignedIn = uiState.firebaseUserUid != null,
                isConnecting = uiState.isSendingPairRequest,
                isAlreadyPaired = isAlreadyPaired,
                defaultRelationship = uiState.myProfile?.relationship ?: "Caregiver",
                onSignInWithGoogle = triggerGoogleSignIn,
                onConnectAsGuardian = { rel ->
                    viewModel.connectAsGuardianOfScannedPatient(decoded, rel)
                },
                onDismiss = { viewModel.dismissScannedJoinProfile() }
            )
        }

        uiState.activeSasVerification?.let { sas ->
            SasVerificationDialog(
                verification = sas,
                onConfirmCodeMatches = { viewModel.confirmActiveSasVerification() },
                onDismiss = { viewModel.dismissActiveSasVerification() }
            )
        } ?: uiState.incomingPairRequests.firstOrNull()?.let { req ->
            IncomingPairRequestDialog(
                request = req,
                onAccept = { viewModel.acceptIncomingPairRequest(req) },
                onDecline = { viewModel.declineIncomingPairRequest(req) }
            )
        }

        if (uiState.showNotificationRationaleDialog) {
            AlertDialog(
                onDismissRequest = { viewModel.dismissNotificationRationale() },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = {
                    Text("Allow Medication Reminders?")
                },
                text = {
                    Text(
                        "CareDose uses notifications so you never miss a dose — even when the app is closed or your screen is locked."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.dismissNotificationRationale()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                openAppNotificationSettings(context)
                            }
                        },
                        modifier = Modifier.testTag("notification_rationale_allow_button")
                    ) {
                        Text("Allow Notifications")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.dismissNotificationRationale()
                            viewModel.updateNotificationPermissionState(
                                granted = areAppNotificationsEnabled(context),
                                markedDenied = true
                            )
                        },
                        modifier = Modifier.testTag("notification_rationale_not_now_button")
                    ) {
                        Text("Not Now")
                    }
                }
            )
        }

        // App Lock screen covers sensitive records/modals, while urgent due-dose safety prompts still compose above
        if (uiState.isAppLocked) {
            SecurityLockOverlay(
                securityPrefs = uiState.securityPrefs,
                unlockError = uiState.unlockError,
                lockoutRemainingSec = uiState.lockoutRemainingSec,
                onUnlockWithPin = { pin -> viewModel.unlockWithPin(pin) },
                onUnlockWithBiometricSuccess = { viewModel.unlockWithBiometricSuccess() }
            )
        }

        // Due-dose and timed-reminder prompts compose last so they appear over any open screen or dialog
        uiState.dueDosePrompt?.let { (dose, med) ->
            DueDoseModal(
                dose = dose,
                med = med,
                settings = settings,
                guardians = uiState.guardians,
                voiceManager = viewModel.voiceManager,
                voiceStatus = uiState.voiceStatus,
                voiceTranscript = uiState.voiceTranscript,
                isAssistantPaused = uiState.isAssistantPaused,
                hasMicPermission = uiState.hasMicPermission,
                isSpeechAvailable = uiState.isSpeechRecognitionAvailable,
                captionState = uiState.captionState,
                pendingDisambiguationOptions = uiState.pendingDisambiguationOptions,
                onAssistantTranscript = { heard -> viewModel.handleAssistantTranscript(heard) },
                onStartAssistantListen = { requestMicAndRun("MANUAL_LISTEN") },
                onToggleAssistantPause = { viewModel.toggleAssistantPaused() },
                onMicPermissionResult = { granted -> viewModel.setHasMicPermission(granted) },
                onConfirm = { taken -> viewModel.confirmDose(dose, med, taken) },
                onSnooze = { viewModel.snoozeDueDose(dose) },
                onDismiss = { viewModel.dismissDueDosePrompt() },
                onSpeakAloud = { text ->
                    viewModel.soundEngine.speak(
                        text = text,
                        enabled = true,
                        speechLangCode = lang.speechLangCode,
                        rate = settings.ttsRate
                    )
                },
                onReplayAudio = { viewModel.replayMedicineReminderAudio(med) }
            )
        }

        uiState.dueTimedReminderPrompt?.let { reminder ->
            TimedReminderDialog(
                reminder = reminder,
                onTaken = { viewModel.confirmTimedReminder(reminder, true) },
                onNotTaken = { viewModel.confirmTimedReminder(reminder, false) },
                onSnooze = { viewModel.snoozeTimedReminder(reminder) },
                onReplayAudio = { viewModel.replayTimedReminderAudio(reminder) },
                onDismiss = { viewModel.dismissTimedReminderPrompt() }
            )
        }
    }
}

@Composable
private fun RenderScheduleScreen(
    uiState: CareDoseUiState,
    viewModel: CareDoseViewModel
) {
    val lang = uiState.settings.language
    ScheduleScreen(
        uiState = uiState,
        onAddPatient = { viewModel.openPatientModal(null) },
        onEditPatient = { viewModel.openPatientModal(it) },
        onDeletePatient = { viewModel.deletePatient(it) },
        onAddGuardian = { viewModel.openGuardianModal(true) },
        onAddMedicine = { viewModel.openMedicineModal(null) },
        onLoadDemo = { viewModel.loadDemoData() },
        onCheckInSafe = { viewModel.recordSafeCheckIn() },
        onConfirmDose = { dose, med, taken -> viewModel.confirmDose(dose, med, taken) },
        onSpeakText = { text ->
            viewModel.soundEngine.speak(
                text = text,
                enabled = true,
                speechLangCode = lang.speechLangCode,
                rate = uiState.settings.ttsRate
            )
        },
        onOpenGuardians = { viewModel.setActiveTab(UiTab.GUARDIANS) },
        onConfirmTimedReminder = { rem, taken -> viewModel.confirmTimedReminder(rem, taken) },
        onSnoozeTimedReminder = { rem -> viewModel.snoozeTimedReminder(rem) },
        onDeleteTimedReminder = { id -> viewModel.deleteTimedReminder(id) }
    )
}

@Composable
private fun RenderGuardianScreen(
    uiState: CareDoseUiState,
    viewModel: CareDoseViewModel,
    onSignInGoogleRelay: () -> Unit,
    onSignOutGoogleRelay: () -> Unit
) {
    GuardianHubScreen(
        uiState = uiState,
        onSelectTransport = { viewModel.alertManager.setActiveTransport(it) },
        onTestSync = { viewModel.testLocalSync() },
        onGuardianAction = { doseId, action, alertId ->
            viewModel.guardianAction(doseId, action, alertId)
        },
        onAcknowledgeOnly = { alertId -> viewModel.acknowledgeAlertOnly(alertId) },
        onOpenPairGuardian = { viewModel.openGuardianModal(true) },
        onPingGuardian = { viewModel.pingGuardian(it) },
        onRevokeGuardian = { viewModel.deleteGuardian(it) },
        onRotateKeys = { viewModel.rotatePairingKeys() },
        onShowMessage = { viewModel.showBanner(it) },
        onOpenQrScanner = { viewModel.setShowQrScanner(true) },
        onSignInGoogleRelay = onSignInGoogleRelay,
        onSignOutGoogleRelay = onSignOutGoogleRelay,
        onFlushRelayQueue = { viewModel.flushQueuedAlertsAndSync() },
        onRevokeOrLeavePairing = { pairingId -> viewModel.revokeOrLeavePairing(pairingId) },
        onAcceptIncomingPairRequest = { req -> viewModel.acceptIncomingPairRequest(req) },
        onDeclineIncomingPairRequest = { req -> viewModel.declineIncomingPairRequest(req) }
    )
}
