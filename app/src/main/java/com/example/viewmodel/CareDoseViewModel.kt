package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.SpeechRecognizer
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccessibilityPreferencesStore
import com.example.data.local.CareDoseDatabase
import com.example.data.local.CareDoseRepository
import com.example.data.model.AccessibilitySettings
import com.example.data.model.ActiveSasVerificationUi
import com.example.data.model.AlertChannel
import com.example.data.model.AddMedicineVoiceDraft
import com.example.data.model.AddMedicineVoiceStep
import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.AlertLogItem
import com.example.data.model.AlertType
import com.example.data.model.AppMode
import com.example.data.model.AppRolePrefs
import com.example.data.model.AssistantIntent
import com.example.data.model.ConnectionType
import com.example.data.model.DecodedJoinProfile
import com.example.data.model.DoseAlertStatus
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.FontSizeOption
import com.example.data.model.GuardianActionType
import com.example.data.model.GuardianProfile
import com.example.data.model.IncomingPairRequestUi
import com.example.data.model.Medicine
import com.example.data.model.MyProfile
import com.example.data.model.PairingLink
import com.example.data.model.PairingStatus
import com.example.data.model.PatientProfile
import com.example.data.model.QrSharePreferences
import com.example.data.model.RelayConnectionStatus
import com.example.data.model.SecurityAuditEntry
import com.example.data.model.SupportedLanguage
import com.example.data.model.TimedReminder
import com.example.data.model.TimedReminderStatus
import com.example.data.model.UiTab
import com.example.data.model.UserRole
import com.example.data.model.VoiceActionLog
import com.example.data.model.VoiceAddKind
import com.example.data.model.VoiceGuardianDraft
import com.example.data.model.VoiceModalPhase
import com.example.data.model.VoicePatientDraft
import com.example.data.model.VoiceSessionUiState
import com.example.data.model.VoiceTimedReminderDraft
import com.example.data.remote.FirebaseRelayRepository
import com.example.data.remote.PairRequestDoc
import com.example.services.AlertLifecycle
import com.example.services.AlertManager
import com.example.services.CaptionState
import com.example.services.CareDoseNlpService
import com.example.services.CaregiverAssistantEngine
import com.example.services.CryptoEngine
import com.example.services.DeviceSecurityInspector
import com.example.services.DoseReminderType
import com.example.services.EarlyReminderScheduler
import com.example.services.EscalationWatchdog
import com.example.services.GoogleAuthHelper
import com.example.services.I18nService
import com.example.services.IndiaTime
import com.example.services.LocalSecureVault
import com.example.services.LocalSyncState
import com.example.services.NlpCommandResult
import com.example.services.NlpIntentKind
import com.example.services.PermissionHealthHelper
import com.example.services.PermissionHealthState
import com.example.services.ProfileQrCodec
import com.example.services.QrCodeGenerator
import com.example.services.RelayPayloadCodec
import com.example.services.ReminderAlarmScheduler
import com.example.services.ReminderAlarmService
import com.example.services.SecurityPostureReport
import com.example.services.SecurityPreferencesState
import com.example.services.SecuritySanitizer
import com.example.services.SelfTestReport
import com.example.services.SelfTestRunner
import com.example.services.SoundAndSpeechEngine
import com.example.services.TKey
import com.example.services.TtsVoiceOption
import com.example.services.VoiceCommandManager
import com.example.services.VoiceListenStatus
import com.example.services.VoiceNotePlaybackState
import com.example.services.VoiceNoteRecorderPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class CareDoseUiState(
    val patients: List<PatientProfile> = emptyList(),
    val activePatient: PatientProfile? = null,
    val myProfile: MyProfile? = null,
    val appRolePrefs: AppRolePrefs = AppRolePrefs(),
    val isDataLoaded: Boolean = false,
    val showFirstRunWizard: Boolean = false,
    val wizardCanCancel: Boolean = false,
    val showEditMyProfileModal: Boolean = false,
    val scannedJoinProfile: DecodedJoinProfile? = null,
    val profileQrUrl: String = "",
    val profileQrBitmap: Bitmap? = null,
    val profileQrMedicinesDropped: Boolean = false,
    val guardians: List<GuardianProfile> = emptyList(),
    val medicines: List<Medicine> = emptyList(),
    val allMedicines: List<Medicine> = emptyList(),
    val doses: List<DoseEvent> = emptyList(),
    val todayDoses: List<DoseEvent> = emptyList(),
    val upcomingTomorrowSummaries: List<String> = emptyList(),
    val alerts: List<AlertLogItem> = emptyList(),
    val activeAlerts: List<AlertLogItem> = emptyList(),
    val settings: AccessibilitySettings = AccessibilitySettings(),
    val appMode: AppMode = AppMode.PATIENT,
    val activeTab: UiTab = UiTab.SCHEDULE,
    val dueDosePrompt: Pair<DoseEvent, Medicine>? = null,
    val devicePublicKey: String = "",
    val deviceFingerprint: String = "------",
    val pairingJsonPayload: String = "",
    val qrCodeBitmap: Bitmap? = null,
    val captionState: CaptionState = CaptionState(),
    val ttsSupported: Boolean = true,
    val voiceStatus: VoiceListenStatus = VoiceListenStatus.IDLE,
    val voiceTranscript: String = "",
    val localSyncState: LocalSyncState = LocalSyncState.PAIRED,
    val activeTransport: AlertChannel = AlertChannel.BLUETOOTH,
    val localSyncMessage: String = "",
    val bannerMessage: String? = null,
    val showOnboarding: Boolean = false,
    val showAccessibilityModal: Boolean = false,
    val showAuditGuide: Boolean = false,
    val showAddChoiceModal: Boolean = false,
    val showPatientModal: Boolean = false,
    val editingPatient: PatientProfile? = null,
    val showGuardianModal: Boolean = false,
    val showMedicineModal: Boolean = false,
    val editingMedicine: Medicine? = null,
    val obsoleteAlertCount: Int = 0,
    val nowTickMs: Long = System.currentTimeMillis(),
    val pairings: List<PairingLink> = emptyList(),
    val firebaseUserUid: String? = null,
    val firebaseUserEmail: String? = null,
    val isRelayConfigured: Boolean = false,
    val isNetworkOnline: Boolean = true,
    val relayStatus: RelayConnectionStatus = RelayConnectionStatus.UNCONFIGURED,
    val showQrScanner: Boolean = false,
    val wizardStartAsGuardian: Boolean = false,
    val pendingContinueAsGuardian: DecodedJoinProfile? = null,
    val isSendingPairRequest: Boolean = false,
    val incomingPairRequests: List<IncomingPairRequestUi> = emptyList(),
    val activeSasVerification: ActiveSasVerificationUi? = null,
    val availableVoices: List<TtsVoiceOption> = emptyList(),
    val voiceActions: List<VoiceActionLog> = emptyList(),
    val isAssistantPaused: Boolean = false,
    val hasMicPermission: Boolean = false,
    val isSpeechRecognitionAvailable: Boolean = true,
    val assistantTestHeard: String = "",
    val assistantTestReply: String = "",
    val pendingDisambiguationOptions: List<String> = emptyList(),
    val isRunningSelfTest: Boolean = false,
    val selfTestReport: SelfTestReport? = null,
    val activeEarlyReminder: EarlyReminderBannerState? = null,
    val addMedicineVoiceDraft: AddMedicineVoiceDraft = AddMedicineVoiceDraft(),
    val hasNotificationPermission: Boolean = true,
    val notificationPermissionDenied: Boolean = false,
    val showNotificationRationaleDialog: Boolean = false,
    val timedReminders: List<TimedReminder> = emptyList(),
    val dueTimedReminderPrompt: TimedReminder? = null,
    val voiceSession: VoiceSessionUiState = VoiceSessionUiState(),
    val permissionHealth: PermissionHealthState = PermissionHealthState(),
    val voiceRecorderState: VoiceNotePlaybackState = VoiceNotePlaybackState.IDLE,
    val voiceRecorderElapsedSec: Int = 0,
    val voiceRecorderError: String? = null,
    val voiceErrorMessage: String? = null,
    val voicePrefillPatient: VoicePatientDraft? = null,
    val voicePrefillGuardian: VoiceGuardianDraft? = null,
    val voicePrefillMedicine: AddMedicineVoiceDraft? = null,
    val securityPrefs: SecurityPreferencesState = SecurityPreferencesState(),
    val securityPosture: SecurityPostureReport = SecurityPostureReport(emptyList(), 0, emptyList()),
    val securityAuditLog: List<SecurityAuditEntry> = emptyList(),
    val isAppLocked: Boolean = false,
    val unlockError: String? = null,
    val lockoutRemainingSec: Int = 0,
    val nlpInsightSummary: String? = null,
    val nlpInsightTips: List<String> = emptyList(),
    val isLoadingNlpInsight: Boolean = false,
    val nlpInsightError: String? = null
)

data class EarlyReminderBannerState(
    val dose: DoseEvent,
    val med: Medicine,
    val title: String,
    val subtitle: String
)

class CareDoseViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = CareDoseRepository(CareDoseDatabase.getInstance(appContext).careDoseDao())
    private val prefsStore = AccessibilityPreferencesStore(appContext)
    private val relayRepository = FirebaseRelayRepository(appContext)
    val soundEngine = SoundAndSpeechEngine(appContext)
    val voiceManager = VoiceCommandManager(appContext)
    val voiceNoteRecorder = VoiceNoteRecorderPlayer(appContext)
    val alertManager = AlertManager(appContext)

    private val _selectedPatientId = MutableStateFlow<String?>(null)
    private val _appMode = MutableStateFlow(AppMode.PATIENT)
    private val _activeTab = MutableStateFlow(UiTab.SCHEDULE)
    private val _dueDosePrompt = MutableStateFlow<Pair<DoseEvent, Medicine>?>(null)
    private val _dueTimedReminderPrompt = MutableStateFlow<TimedReminder?>(null)
    private val _bannerMessage = MutableStateFlow<String?>(null)
    private val _isDataLoaded = MutableStateFlow(false)
    private val _showFirstRunWizard = MutableStateFlow(false)
    private val _wizardCanCancel = MutableStateFlow(false)
    private val _wizardStartAsGuardian = MutableStateFlow(false)
    private val _showEditMyProfileModal = MutableStateFlow(false)
    private val _scannedJoinProfile = MutableStateFlow<DecodedJoinProfile?>(null)
    private val _pendingContinueAsGuardian = MutableStateFlow<DecodedJoinProfile?>(null)
    private val _pendingPostWizardJoinProfile = MutableStateFlow<DecodedJoinProfile?>(null)
    private val _showQrScanner = MutableStateFlow(false)
    private val _showOnboardingOverride = MutableStateFlow<Boolean?>(null)
    private val _showAccessibilityModal = MutableStateFlow(false)
    private val _showAuditGuide = MutableStateFlow(false)
    private val _showAddChoiceModal = MutableStateFlow(false)
    private val _showPatientModal = MutableStateFlow(false)
    private val _editingPatient = MutableStateFlow<PatientProfile?>(null)
    private val _showGuardianModal = MutableStateFlow(false)
    private val _showMedicineModal = MutableStateFlow(false)
    private val _editingMedicine = MutableStateFlow<Medicine?>(null)
    private val _nowTickMs = MutableStateFlow(System.currentTimeMillis())

    private val _firebaseUserUid = MutableStateFlow<String?>(null)
    private val _firebaseUserEmail = MutableStateFlow<String?>(null)
    private val _isNetworkOnline = MutableStateFlow(true)
    private val _isSendingPairRequest = MutableStateFlow(false)
    private val _incomingPairRequests = MutableStateFlow<List<IncomingPairRequestUi>>(emptyList())
    private val _activeSasVerification = MutableStateFlow<ActiveSasVerificationUi?>(null)

    private val _isAssistantPaused = MutableStateFlow(false)
    private val _hasMicPermission = MutableStateFlow(false)
    private val _isSpeechAvailable = MutableStateFlow(voiceManager.isAvailable())
    private val _assistantTestHeard = MutableStateFlow("")
    private val _assistantTestReply = MutableStateFlow("")
    private val _pendingDisambiguationOptions = MutableStateFlow<List<String>>(emptyList())
    private val _isAppInForeground = MutableStateFlow(true)
    private val _isRunningSelfTest = MutableStateFlow(false)
    private val _selfTestReport = MutableStateFlow<SelfTestReport?>(null)
    private val _activeEarlyReminder = MutableStateFlow<EarlyReminderBannerState?>(null)
    private val _addMedicineVoiceDraft = MutableStateFlow(AddMedicineVoiceDraft())
    private val _voiceSession = MutableStateFlow(VoiceSessionUiState())
    private val _permissionHealth = MutableStateFlow(PermissionHealthHelper.checkHealth(appContext))
    private val _voicePrefillPatient = MutableStateFlow<VoicePatientDraft?>(null)
    private val _voicePrefillGuardian = MutableStateFlow<VoiceGuardianDraft?>(null)
    private val _voicePrefillMedicine = MutableStateFlow<AddMedicineVoiceDraft?>(null)
    private val _hasNotificationPermission = MutableStateFlow(true)
    private val _notificationPermissionDenied = MutableStateFlow(false)
    private val _showNotificationRationaleDialog = MutableStateFlow(false)

    private val _isAppLocked = MutableStateFlow(false)
    private val _unlockError = MutableStateFlow<String?>(null)
    private val _lockoutRemainingSec = MutableStateFlow(0)
    private val _nlpInsightSummary = MutableStateFlow<String?>(null)
    private val _nlpInsightTips = MutableStateFlow<List<String>>(emptyList())
    private val _isLoadingNlpInsight = MutableStateFlow(false)
    private val _nlpInsightError = MutableStateFlow<String?>(null)
    private var backgroundedAtMs: Long = 0L
    private var lockoutTimerJob: Job? = null

    private val _devicePubKey = MutableStateFlow("")
    private val _devicePrivKey = MutableStateFlow("")
    private val _deviceFingerprint = MutableStateFlow("------")
    private val _pairingJson = MutableStateFlow("")
    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    private val _profileQrUrl = MutableStateFlow("")
    private val _profileQrBitmap = MutableStateFlow<Bitmap?>(null)
    private val _profileQrMedsDropped = MutableStateFlow(false)

    private val snoozedUntil = mutableMapOf<String, Long>()
    private val promptedDoseIds = mutableSetOf<String>()
    private val promptedTimedReminderIds = mutableSetOf<String>()
    private val earlyRemindedDoseIds = mutableSetOf<String>()
    private val pendingOutgoingJoinProfiles = mutableMapOf<String, Pair<DecodedJoinProfile, String>>()
    private val decryptedIncomingRequests = mutableMapOf<String, IncomingPairRequestUi>()
    private val processedAckIds = mutableSetOf<String>()
    private val sentReceiptAlertIds = mutableSetOf<String>()
    private val handledRevocations = mutableSetOf<String>()
    private var relayMasterJob: Job? = null
    private val channelListenerJobs = mutableMapOf<String, Job>()

    private data class PendingDisambiguation(
        val candidates: List<Pair<DoseEvent, Medicine>>,
        val intendedIntent: AssistantIntent,
        val expiresAtMs: Long
    )

    private var pendingDisambiguation: PendingDisambiguation? = null
    private var listeningWindowEndsAtMs: Long = 0L
    private var scheduledListenAfterTtsJob: Job? = null
    private var lastFallbackFromTestButton: Boolean = false
    private var lastFallbackRequireWakeWord: Boolean = false

    private val _systemSpeechFallbackRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val systemSpeechFallbackRequests: SharedFlow<Boolean> = _systemSpeechFallbackRequests.asSharedFlow()

    private data class AssistantLiveState(
        val availableVoices: List<TtsVoiceOption>,
        val voiceActions: List<VoiceActionLog>,
        val isPaused: Boolean,
        val hasMicPermission: Boolean,
        val isSpeechAvailable: Boolean,
        val testHeard: String,
        val testReply: String,
        val pendingOptions: List<String>
    )

    private val assistantFlagsFlow = combine(
        _isAssistantPaused,
        _hasMicPermission,
        _isSpeechAvailable,
        _assistantTestHeard,
        _assistantTestReply,
        _pendingDisambiguationOptions
    ) { values ->
        listOf(
            values[0] as Boolean,
            values[1] as Boolean,
            values[2] as Boolean,
            values[3] as String,
            values[4] as String,
            @Suppress("UNCHECKED_CAST")
            (values[5] as List<String>)
        )
    }

    private val assistantStateFlow = combine(
        soundEngine.availableVoices,
        repository.voiceActionsFlow,
        assistantFlagsFlow
    ) { voices, logs, flags ->
        @Suppress("UNCHECKED_CAST")
        AssistantLiveState(
            availableVoices = voices,
            voiceActions = logs,
            isPaused = flags[0] as Boolean,
            hasMicPermission = flags[1] as Boolean,
            isSpeechAvailable = flags[2] as Boolean,
            testHeard = flags[3] as String,
            testReply = flags[4] as String,
            pendingOptions = flags[5] as List<String>
        )
    }

    private data class NavigationState(
        val selectedPatientId: String?,
        val appMode: AppMode,
        val activeTab: UiTab,
        val dueDosePrompt: Pair<DoseEvent, Medicine>?,
        val bannerMessage: String?,
        val nowTickMs: Long
    )

    private data class ModalState(
        val showOnboardingOverride: Boolean?,
        val showAccessibilityModal: Boolean,
        val showAuditGuide: Boolean,
        val showAddChoiceModal: Boolean,
        val showPatientModal: Boolean,
        val editingPatient: PatientProfile?,
        val showGuardianModal: Boolean,
        val showMedicineModal: Boolean,
        val editingMedicine: Medicine?,
        val isDataLoaded: Boolean,
        val showFirstRunWizard: Boolean,
        val wizardCanCancel: Boolean,
        val showEditMyProfileModal: Boolean,
        val scannedJoinProfile: DecodedJoinProfile?
    )

    private data class DeviceCryptoState(
        val pubKey: String,
        val fingerprint: String,
        val payload: String,
        val bitmap: Bitmap?,
        val profileQrUrl: String,
        val profileQrBitmap: Bitmap?,
        val profileQrMedsDropped: Boolean
    )

    private data class LiveServiceState(
        val captionState: CaptionState,
        val ttsSupported: Boolean,
        val voiceStatus: VoiceListenStatus,
        val voiceTranscript: String,
        val localSyncState: LocalSyncState,
        val activeTransport: AlertChannel,
        val localSyncMessage: String
    )

    private data class RelayLiveState(
        val firebaseUid: String?,
        val firebaseEmail: String?,
        val isOnline: Boolean,
        val showQrScanner: Boolean,
        val wizardStartAsGuardian: Boolean,
        val pendingContinueAsGuardian: DecodedJoinProfile?,
        val isSendingPairRequest: Boolean,
        val incomingRequests: List<IncomingPairRequestUi>,
        val activeSasVerification: ActiveSasVerificationUi?,
        val pairings: List<PairingLink>
    )

    private val relayPairModalFlow = combine(
        _showQrScanner,
        _wizardStartAsGuardian,
        _pendingContinueAsGuardian,
        _isSendingPairRequest,
        _incomingPairRequests,
        _activeSasVerification
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        listOf(
            values[0] as Boolean,
            values[1] as Boolean,
            values[2] as DecodedJoinProfile?,
            values[3] as Boolean,
            values[4] as List<IncomingPairRequestUi>,
            values[5] as ActiveSasVerificationUi?
        )
    }

    private val relayStateFlow = combine(
        _firebaseUserUid,
        _firebaseUserEmail,
        _isNetworkOnline,
        repository.pairingsFlow,
        relayPairModalFlow
    ) { uid, email, online, pairings, pairModals ->
        @Suppress("UNCHECKED_CAST")
        RelayLiveState(
            firebaseUid = uid,
            firebaseEmail = email,
            isOnline = online,
            showQrScanner = pairModals[0] as Boolean,
            wizardStartAsGuardian = pairModals[1] as Boolean,
            pendingContinueAsGuardian = pairModals[2] as DecodedJoinProfile?,
            isSendingPairRequest = pairModals[3] as Boolean,
            incomingRequests = pairModals[4] as List<IncomingPairRequestUi>,
            activeSasVerification = pairModals[5] as ActiveSasVerificationUi?,
            pairings = pairings
        )
    }

    private val navFlow = combine(
        _selectedPatientId,
        _appMode,
        _activeTab,
        _dueDosePrompt,
        _bannerMessage,
        _nowTickMs
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val prompt = values[3] as Pair<DoseEvent, Medicine>?
        NavigationState(
            selectedPatientId = values[0] as String?,
            appMode = values[1] as AppMode,
            activeTab = values[2] as UiTab,
            dueDosePrompt = prompt,
            bannerMessage = values[4] as String?,
            nowTickMs = values[5] as Long
        )
    }

    private val wizardModalFlow = combine(
        _isDataLoaded,
        _showFirstRunWizard,
        _wizardCanCancel,
        _showEditMyProfileModal,
        _scannedJoinProfile
    ) { loaded, showWizard, canCancel, showEditMyProfile, scannedJoin ->
        listOf(loaded, showWizard, canCancel, showEditMyProfile, scannedJoin)
    }

    private val modalFlow = combine(
        _showOnboardingOverride,
        _showAccessibilityModal,
        _showAuditGuide,
        _showAddChoiceModal,
        _showPatientModal,
        _editingPatient,
        _showGuardianModal,
        _showMedicineModal,
        _editingMedicine,
        wizardModalFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val wiz = values[9] as List<Any?>
        ModalState(
            showOnboardingOverride = values[0] as Boolean?,
            showAccessibilityModal = values[1] as Boolean,
            showAuditGuide = values[2] as Boolean,
            showAddChoiceModal = values[3] as Boolean,
            showPatientModal = values[4] as Boolean,
            editingPatient = values[5] as PatientProfile?,
            showGuardianModal = values[6] as Boolean,
            showMedicineModal = values[7] as Boolean,
            editingMedicine = values[8] as Medicine?,
            isDataLoaded = wiz[0] as Boolean,
            showFirstRunWizard = wiz[1] as Boolean,
            wizardCanCancel = wiz[2] as Boolean,
            showEditMyProfileModal = wiz[3] as Boolean,
            scannedJoinProfile = wiz[4] as DecodedJoinProfile?
        )
    }

    private val cryptoFlow = combine(
        _devicePubKey,
        _deviceFingerprint,
        _pairingJson,
        _qrBitmap,
        _profileQrUrl,
        _profileQrBitmap,
        _profileQrMedsDropped
    ) { values ->
        DeviceCryptoState(
            pubKey = values[0] as String,
            fingerprint = values[1] as String,
            payload = values[2] as String,
            bitmap = values[3] as Bitmap?,
            profileQrUrl = values[4] as String,
            profileQrBitmap = values[5] as Bitmap?,
            profileQrMedsDropped = values[6] as Boolean
        )
    }

    private val serviceFlow = combine(
        soundEngine.captionState,
        soundEngine.ttsSupported,
        voiceManager.status,
        voiceManager.transcript,
        alertManager.syncState,
        alertManager.activeTransport,
        alertManager.lastSyncMessage
    ) { values ->
        LiveServiceState(
            captionState = values[0] as CaptionState,
            ttsSupported = values[1] as Boolean,
            voiceStatus = values[2] as VoiceListenStatus,
            voiceTranscript = values[3] as String,
            localSyncState = values[4] as LocalSyncState,
            activeTransport = values[5] as AlertChannel,
            localSyncMessage = values[6] as String
        )
    }

    private val dbFlow = combine(
        repository.patientsFlow,
        repository.guardiansFlow,
        repository.activeMedicinesFlow,
        repository.dosesFlow,
        repository.alertsFlow,
        prefsStore.settingsFlow,
        repository.myProfileFlow,
        prefsStore.appRolePrefsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        DbSnapshot(
            patients = values[0] as List<PatientProfile>,
            guardians = values[1] as List<GuardianProfile>,
            medicines = values[2] as List<Medicine>,
            doses = values[3] as List<DoseEvent>,
            alerts = values[4] as List<AlertLogItem>,
            settings = values[5] as AccessibilitySettings,
            myProfile = values[6] as MyProfile?,
            appRolePrefs = values[7] as AppRolePrefs
        )
    }

    private data class DbSnapshot(
        val patients: List<PatientProfile>,
        val guardians: List<GuardianProfile>,
        val medicines: List<Medicine>,
        val doses: List<DoseEvent>,
        val alerts: List<AlertLogItem>,
        val settings: AccessibilitySettings,
        val myProfile: MyProfile?,
        val appRolePrefs: AppRolePrefs
    )

    private val baseStateFlow = combine(
        dbFlow,
        navFlow,
        modalFlow,
        cryptoFlow,
        serviceFlow
    ) { db, nav, modals, crypto, svc ->
        val activePatient = db.patients.firstOrNull { it.id == nav.selectedPatientId }
            ?: db.patients.firstOrNull()
        val patientMeds = if (activePatient != null) {
            db.medicines.filter { it.patientId == activePatient.id }
        } else {
            emptyList()
        }

        val (startOfDay, endOfDay) = IndiaTime.dayBounds(nav.nowTickMs)
        val tomorrowEnd = endOfDay + 24L * 60L * 60L * 1000L
        val todayDoses = if (activePatient != null) {
            db.doses
                .filter { it.patientId == activePatient.id && it.scheduledTime in startOfDay until endOfDay }
                .sortedBy { it.scheduledTime }
        } else {
            emptyList()
        }
        val activeMedMap = patientMeds.associateBy { it.id }
        val upcomingTomorrowSummaries = if (activePatient != null) {
            db.doses
                .filter {
                    it.patientId == activePatient.id &&
                        it.status == DoseStatus.PENDING &&
                        it.scheduledTime in endOfDay until tomorrowEnd
                }
                .sortedBy { it.scheduledTime }
                .mapNotNull { dose ->
                    val med = activeMedMap[dose.medicineId] ?: return@mapNotNull null
                    "${med.name} at ${IndiaTime.format12Hour(dose.scheduledTime)} IST"
                }
                .distinct()
        } else {
            emptyList()
        }

        val activeAlerts = AlertLifecycle.getActiveAlerts(db.alerts, db.patients)
        val obsoleteCount = AlertLifecycle.countObsoleteAlerts(db.alerts, db.patients)
        val showOnboarding = modals.showOnboardingOverride ?: false

        CareDoseUiState(
            patients = db.patients,
            activePatient = activePatient,
            myProfile = db.myProfile,
            appRolePrefs = db.appRolePrefs,
            isDataLoaded = modals.isDataLoaded,
            showFirstRunWizard = modals.showFirstRunWizard,
            wizardCanCancel = modals.wizardCanCancel,
            showEditMyProfileModal = modals.showEditMyProfileModal,
            scannedJoinProfile = modals.scannedJoinProfile,
            profileQrUrl = crypto.profileQrUrl,
            profileQrBitmap = crypto.profileQrBitmap,
            profileQrMedicinesDropped = crypto.profileQrMedsDropped,
            guardians = db.guardians,
            medicines = patientMeds,
            allMedicines = db.medicines,
            doses = db.doses,
            todayDoses = todayDoses,
            upcomingTomorrowSummaries = upcomingTomorrowSummaries,
            alerts = db.alerts,
            activeAlerts = activeAlerts,
            settings = db.settings,
            appMode = nav.appMode,
            activeTab = nav.activeTab,
            dueDosePrompt = nav.dueDosePrompt,
            devicePublicKey = crypto.pubKey,
            deviceFingerprint = crypto.fingerprint,
            pairingJsonPayload = crypto.payload,
            qrCodeBitmap = crypto.bitmap,
            captionState = svc.captionState,
            ttsSupported = svc.ttsSupported,
            voiceStatus = svc.voiceStatus,
            voiceTranscript = svc.voiceTranscript,
            localSyncState = svc.localSyncState,
            activeTransport = svc.activeTransport,
            localSyncMessage = svc.localSyncMessage,
            bannerMessage = nav.bannerMessage,
            showOnboarding = showOnboarding,
            showAccessibilityModal = modals.showAccessibilityModal,
            showAuditGuide = modals.showAuditGuide,
            showAddChoiceModal = modals.showAddChoiceModal,
            showPatientModal = modals.showPatientModal,
            editingPatient = modals.editingPatient,
            showGuardianModal = modals.showGuardianModal,
            showMedicineModal = modals.showMedicineModal,
            editingMedicine = modals.editingMedicine,
            obsoleteAlertCount = obsoleteCount,
            nowTickMs = nav.nowTickMs
        )
    }

    private data class UiExtrasState(
        val isRunningSelfTest: Boolean,
        val selfTestReport: SelfTestReport?,
        val activeEarlyReminder: EarlyReminderBannerState?,
        val addMedicineVoiceDraft: AddMedicineVoiceDraft,
        val hasNotificationPermission: Boolean,
        val notificationPermissionDenied: Boolean,
        val showNotificationRationaleDialog: Boolean,
        val timedReminders: List<TimedReminder>,
        val dueTimedReminderPrompt: TimedReminder?,
        val voiceSession: VoiceSessionUiState,
        val permissionHealth: PermissionHealthState,
        val recorderState: VoiceNotePlaybackState,
        val recorderElapsedSec: Int,
        val recorderError: String?,
        val voiceErrorMessage: String?,
        val prefillPatient: VoicePatientDraft?,
        val prefillGuardian: VoiceGuardianDraft?,
        val prefillMedicine: AddMedicineVoiceDraft?
    )

    private val notifExtrasFlow = combine(
        _activeEarlyReminder,
        _addMedicineVoiceDraft,
        _hasNotificationPermission,
        _notificationPermissionDenied,
        _showNotificationRationaleDialog
    ) { early, draft, hasNotif, deniedNotif, showRationale ->
        listOf(early, draft, hasNotif, deniedNotif, showRationale)
    }

    private val voiceFeatureExtrasFlow = combine(
        repository.timedRemindersFlow,
        _dueTimedReminderPrompt,
        _voiceSession,
        _permissionHealth,
        voiceManager.errorMessage
    ) { timed, dueTimed, session, permHealth, voiceErr ->
        listOf(timed, dueTimed, session, permHealth, voiceErr)
    }

    private val recorderAndPrefillFlow = combine(
        voiceNoteRecorder.state,
        voiceNoteRecorder.elapsedSeconds,
        voiceNoteRecorder.lastError,
        _voicePrefillPatient,
        _voicePrefillGuardian,
        _voicePrefillMedicine
    ) { values ->
        listOf(values[0], values[1], values[2], values[3], values[4], values[5])
    }

    private val extrasStateFlow = combine(
        _isRunningSelfTest,
        _selfTestReport,
        notifExtrasFlow,
        voiceFeatureExtrasFlow,
        recorderAndPrefillFlow
    ) { running, report, n, vf, rp ->
        @Suppress("UNCHECKED_CAST")
        UiExtrasState(
            isRunningSelfTest = running,
            selfTestReport = report,
            activeEarlyReminder = n[0] as EarlyReminderBannerState?,
            addMedicineVoiceDraft = n[1] as AddMedicineVoiceDraft,
            hasNotificationPermission = n[2] as Boolean,
            notificationPermissionDenied = n[3] as Boolean,
            showNotificationRationaleDialog = n[4] as Boolean,
            timedReminders = vf[0] as List<TimedReminder>,
            dueTimedReminderPrompt = vf[1] as TimedReminder?,
            voiceSession = vf[2] as VoiceSessionUiState,
            permissionHealth = vf[3] as PermissionHealthState,
            voiceErrorMessage = vf[4] as String?,
            recorderState = rp[0] as VoiceNotePlaybackState,
            recorderElapsedSec = rp[1] as Int,
            recorderError = rp[2] as String?,
            prefillPatient = rp[3] as VoicePatientDraft?,
            prefillGuardian = rp[4] as VoiceGuardianDraft?,
            prefillMedicine = rp[5] as AddMedicineVoiceDraft?
        )
    }

    private data class SecurityAndNlpExtras(
        val securityPrefs: SecurityPreferencesState,
        val securityPosture: SecurityPostureReport,
        val auditLog: List<SecurityAuditEntry>,
        val isAppLocked: Boolean,
        val unlockError: String?,
        val lockoutRemainingSec: Int,
        val nlpSummary: String?,
        val nlpTips: List<String>,
        val isLoadingNlp: Boolean,
        val nlpError: String?
    )

    private val securityCoreFlow = combine(
        prefsStore.securityPrefsFlow,
        prefsStore.securityAuditFlow,
        _devicePubKey,
        _isAppLocked,
        _unlockError,
        _lockoutRemainingSec
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val secPrefs = values[0] as SecurityPreferencesState
        @Suppress("UNCHECKED_CAST")
        val audit = values[1] as List<SecurityAuditEntry>
        val pubKey = values[2] as String
        val locked = values[3] as Boolean
        val err = values[4] as String?
        val lockoutSec = values[5] as Int
        val posture = DeviceSecurityInspector.inspectPosture(
            context = appContext,
            securityPrefs = secPrefs,
            hasKeyPair = pubKey.isNotBlank()
        )
        listOf(secPrefs, posture, audit, locked, err, lockoutSec)
    }

    private val nlpExtrasFlow = combine(
        _nlpInsightSummary,
        _nlpInsightTips,
        _isLoadingNlpInsight,
        _nlpInsightError
    ) { summary, tips, loading, err ->
        listOf(summary, tips, loading, err)
    }

    private val securityAndNlpExtrasFlow = combine(
        securityCoreFlow,
        nlpExtrasFlow
    ) { sec, nlp ->
        @Suppress("UNCHECKED_CAST")
        SecurityAndNlpExtras(
            securityPrefs = sec[0] as SecurityPreferencesState,
            securityPosture = sec[1] as SecurityPostureReport,
            auditLog = sec[2] as List<SecurityAuditEntry>,
            isAppLocked = sec[3] as Boolean,
            unlockError = sec[4] as String?,
            lockoutRemainingSec = sec[5] as Int,
            nlpSummary = nlp[0] as String?,
            nlpTips = nlp[1] as List<String>,
            isLoadingNlp = nlp[2] as Boolean,
            nlpError = nlp[3] as String?
        )
    }

    val uiState: StateFlow<CareDoseUiState> = combine(
        baseStateFlow,
        relayStateFlow,
        assistantStateFlow,
        extrasStateFlow,
        securityAndNlpExtrasFlow
    ) { base, relay, assistant, extras, secNlp ->
        val activePairings = relay.pairings.filter { it.status == PairingStatus.PAIRED }
        val hasQueuedAlerts = base.alerts.any {
            it.archivedAt == null && !it.isDemo && it.status == AlertDeliveryStatus.QUEUED
        }
        val configured = relayRepository.isConfigured
        val computedRelayStatus = when {
            !configured -> RelayConnectionStatus.UNCONFIGURED
            relay.firebaseUid == null -> RelayConnectionStatus.SIGNED_OUT
            !relay.isOnline -> RelayConnectionStatus.OFFLINE
            activePairings.isEmpty() -> RelayConnectionStatus.NO_PAIRINGS
            hasQueuedAlerts -> RelayConnectionStatus.QUEUED
            else -> RelayConnectionStatus.CONNECTED
        }
        base.copy(
            pairings = relay.pairings,
            firebaseUserUid = relay.firebaseUid,
            firebaseUserEmail = relay.firebaseEmail,
            isRelayConfigured = configured,
            isNetworkOnline = relay.isOnline,
            relayStatus = computedRelayStatus,
            showQrScanner = relay.showQrScanner,
            wizardStartAsGuardian = relay.wizardStartAsGuardian,
            pendingContinueAsGuardian = relay.pendingContinueAsGuardian,
            isSendingPairRequest = relay.isSendingPairRequest,
            incomingPairRequests = relay.incomingRequests,
            activeSasVerification = relay.activeSasVerification,
            availableVoices = assistant.availableVoices,
            voiceActions = assistant.voiceActions,
            isAssistantPaused = assistant.isPaused,
            hasMicPermission = assistant.hasMicPermission,
            isSpeechRecognitionAvailable = assistant.isSpeechAvailable,
            assistantTestHeard = assistant.testHeard,
            assistantTestReply = assistant.testReply,
            pendingDisambiguationOptions = assistant.pendingOptions,
            isRunningSelfTest = extras.isRunningSelfTest,
            selfTestReport = extras.selfTestReport,
            activeEarlyReminder = extras.activeEarlyReminder,
            addMedicineVoiceDraft = extras.addMedicineVoiceDraft,
            hasNotificationPermission = extras.hasNotificationPermission,
            notificationPermissionDenied = extras.notificationPermissionDenied,
            showNotificationRationaleDialog = extras.showNotificationRationaleDialog,
            timedReminders = extras.timedReminders,
            dueTimedReminderPrompt = extras.dueTimedReminderPrompt,
            voiceSession = extras.voiceSession,
            permissionHealth = extras.permissionHealth,
            voiceRecorderState = extras.recorderState,
            voiceRecorderElapsedSec = extras.recorderElapsedSec,
            voiceRecorderError = extras.recorderError,
            voiceErrorMessage = extras.voiceErrorMessage,
            voicePrefillPatient = extras.prefillPatient,
            voicePrefillGuardian = extras.prefillGuardian,
            voicePrefillMedicine = extras.prefillMedicine,
            securityPrefs = secNlp.securityPrefs,
            securityPosture = secNlp.securityPosture,
            securityAuditLog = secNlp.auditLog,
            isAppLocked = secNlp.isAppLocked,
            unlockError = secNlp.unlockError,
            lockoutRemainingSec = secNlp.lockoutRemainingSec,
            nlpInsightSummary = secNlp.nlpSummary,
            nlpInsightTips = secNlp.nlpTips,
            isLoadingNlpInsight = secNlp.isLoadingNlp,
            nlpInsightError = secNlp.nlpError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CareDoseUiState(isRelayConfigured = relayRepository.isConfigured)
    )

    init {
        viewModelScope.launch {
            try {
                runCatching { AlertLifecycle.archiveOrphanAlerts(repository) }
                runCatching { initCryptoKeys() }
                val initialSec = runCatching { prefsStore.securityPrefsFlow.first() }.getOrNull()
                if (initialSec?.appLockEnabled == true) {
                    _isAppLocked.value = true
                    updateLockoutCountdown(initialSec.lockoutUntilMs)
                }
                initializeOnboardingAndRole()
                runCatching { alertManager.checkLocalTransportAvailability(repository.getAllGuardians()) }
                observeProfileQrUpdates()
                observeFirebaseAuthAndRelay()
                runCatching { evaluateScheduledDoses() }
                runCatching {
                    ReminderAlarmScheduler.scheduleAllUpcomingAlarms(
                        context = appContext,
                        medicines = repository.getAllMedicines(),
                        doses = repository.getAllDoses(),
                        nowMs = System.currentTimeMillis()
                    )
                    ReminderAlarmScheduler.scheduleAllTimedReminders(
                        context = appContext,
                        reminders = repository.getAllTimedReminders(),
                        nowMs = System.currentTimeMillis()
                    )
                }
                refreshPermissionHealth()
            } finally {
                _isDataLoaded.value = true
            }
        }
        startDoseSchedulerLoop()
        startWatchdogLoop()
    }

    private suspend fun initializeOnboardingAndRole() {
        val profileUuid = prefsStore.getOrCreateProfileUuid()
        val rolePrefs = prefsStore.appRolePrefsFlow.first()
        val existingPatients = repository.getAllPatients()
        val existingGuardians = repository.getAllGuardians()
        val existingMyProfile = repository.getMyProfile()

        if (!rolePrefs.careDoseOnboarded && (existingPatients.isNotEmpty() || existingGuardians.isNotEmpty() || existingMyProfile != null)) {
            // Existing device with saved data: skip Page 0 and preserve everything
            val inferredRole = if (existingPatients.isNotEmpty()) {
                UserRole.PATIENT
            } else {
                existingMyProfile?.role ?: UserRole.GUARDIAN
            }
            prefsStore.saveRoleAndOnboarding(inferredRole, true)
            if (existingMyProfile == null && existingPatients.isNotEmpty()) {
                val p = existingPatients.first()
                repository.upsertMyProfile(
                    MyProfile(
                        id = "my_profile_primary",
                        profileId = profileUuid,
                        role = UserRole.PATIENT,
                        name = p.name,
                        age = p.age,
                        dob = p.dob,
                        phone = p.phone,
                        condition = p.condition,
                        disabilities = p.disabilities,
                        disabilityOther = p.disabilityOther,
                        preferredLanguage = p.preferredLanguage
                    )
                )
            }
            _appMode.value = if (inferredRole == UserRole.GUARDIAN) AppMode.GUARDIAN else AppMode.PATIENT
            _activeTab.value = if (inferredRole == UserRole.GUARDIAN) UiTab.GUARDIANS else UiTab.SCHEDULE
            _showFirstRunWizard.value = false
        } else if (rolePrefs.careDoseOnboarded) {
            val savedRole = rolePrefs.role ?: existingMyProfile?.role ?: UserRole.PATIENT
            _appMode.value = if (savedRole == UserRole.GUARDIAN) AppMode.GUARDIAN else AppMode.PATIENT
            _activeTab.value = if (savedRole == UserRole.GUARDIAN) UiTab.GUARDIANS else UiTab.SCHEDULE
            _showFirstRunWizard.value = false
        } else {
            _showFirstRunWizard.value = true
        }
        _isDataLoaded.value = true
    }

    private fun observeProfileQrUpdates() {
        viewModelScope.launch {
            combine(
                repository.myProfileFlow,
                repository.patientsFlow,
                repository.activeMedicinesFlow,
                prefsStore.appRolePrefsFlow,
                _devicePubKey,
                _firebaseUserUid
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val myProf = values[0] as MyProfile?
                @Suppress("UNCHECKED_CAST")
                val patients = values[1] as List<PatientProfile>
                @Suppress("UNCHECKED_CAST")
                val meds = values[2] as List<Medicine>
                val rolePrefs = values[3] as AppRolePrefs
                val pubKey = values[4] as String
                val firebaseUid = values[5] as String?

                val activeP = patients.firstOrNull { it.id == _selectedPatientId.value } ?: patients.firstOrNull()
                val effectiveRole = myProf?.role ?: rolePrefs.role ?: UserRole.PATIENT
                val resolvedProfile = myProf ?: MyProfile(
                    id = "my_profile_primary",
                    profileId = rolePrefs.profileUuid.ifBlank { "default-profile" },
                    role = effectiveRole,
                    name = activeP?.name ?: "CareDose User",
                    age = activeP?.age,
                    dob = activeP?.dob,
                    phone = activeP?.phone,
                    condition = activeP?.condition,
                    disabilities = activeP?.disabilities.orEmpty(),
                    disabilityOther = activeP?.disabilityOther,
                    preferredLanguage = activeP?.preferredLanguage ?: "en"
                )
                val patientMeds = if (activeP != null) meds.filter { it.patientId == activeP.id } else meds
                listOf(resolvedProfile, activeP, patientMeds, rolePrefs.qrSharePrefs, pubKey, firebaseUid)
            }.collect { packed ->
                val resolvedProfile = packed[0] as MyProfile
                val activeP = packed[1] as PatientProfile?
                @Suppress("UNCHECKED_CAST")
                val patientMeds = packed[2] as List<Medicine>
                val sharePrefs = packed[3] as QrSharePreferences
                val pubKey = packed[4] as String
                val firebaseUid = packed[5] as String?

                val sas = if (pubKey.isNotBlank()) CryptoEngine.get6DigitVerificationCode(pubKey) else ""
                val payload = withContext(Dispatchers.Default) {
                    ProfileQrCodec.encodeProfileQr(
                        profile = resolvedProfile,
                        linkedPatient = activeP,
                        medicines = patientMeds,
                        sharePrefs = sharePrefs,
                        publicKeyBase64 = pubKey,
                        sasCode = sas,
                        ownerFirebaseUid = firebaseUid,
                        privateKeyBase64 = _devicePrivKey.value.ifBlank { null }
                    )
                }
                val bmp = withContext(Dispatchers.Default) {
                    QrCodeGenerator.generateQrBitmap(payload.url, 560)
                }
                _profileQrUrl.value = payload.url
                _profileQrBitmap.value = bmp
                _profileQrMedsDropped.value = payload.medicinesDropped

                if (!firebaseUid.isNullOrBlank() && pubKey.isNotBlank() && resolvedProfile.profileId.isNotBlank()) {
                    relayRepository.publishProfileDirectory(resolvedProfile.profileId, pubKey)
                }
            }
        }
    }

    private suspend fun initCryptoKeys() {
        withContext(Dispatchers.Default) {
            val pair = prefsStore.getOrSaveEcdhKeyPair {
                val kp = CryptoEngine.generateKeyPair()
                CryptoEngine.exportPublicKeyBase64(kp.public) to CryptoEngine.exportPrivateKeyBase64(kp.private)
            }
            updateQrState(pair.first, pair.second)
        }
    }

    fun rotatePairingKeys() {
        viewModelScope.launch(Dispatchers.Default) {
            val kp = CryptoEngine.generateKeyPair()
            val pubB64 = CryptoEngine.exportPublicKeyBase64(kp.public)
            val privB64 = CryptoEngine.exportPrivateKeyBase64(kp.private)
            prefsStore.saveEcdhKeyPair(pubB64, privB64)
            prefsStore.appendSecurityAudit("CRYPTO", "Rotated ECDH P-256 identity keypair & regenerated signed QR.")
            updateQrState(pubB64, privB64)
            showBanner("Rotated ECDH P-256 device keys and regenerated signed QR.")
        }
    }

    private fun updateQrState(pubBase64: String, privBase64: String) {
        _devicePubKey.value = pubBase64
        _devicePrivKey.value = privBase64
        val fp = CryptoEngine.get6DigitVerificationCode(pubBase64)
        _deviceFingerprint.value = fp
        val patientName = uiState.value.activePatient?.name ?: "CareDose Patient"
        val payload = JSONObject().apply {
            put("app", "CareDose")
            put("protocol", "ECDH-P256-AES256-GCM")
            put("patient", patientName)
            put("sas", fp)
            put("pubKey", pubBase64)
        }.toString()
        _pairingJson.value = payload
        _qrBitmap.value = QrCodeGenerator.generateQrBitmap(payload, 560)
    }

    private fun startDoseSchedulerLoop() {
        viewModelScope.launch {
            while (true) {
                delay(5_000L)
                evaluateScheduledDoses()
            }
        }
    }

    private fun startWatchdogLoop() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val now = System.currentTimeMillis()
                _nowTickMs.value = now
                val cal = IndiaTime.calendar(now)
                EscalationWatchdog.evaluateAllPatients(repository, alertManager, now)
                if (cal.get(Calendar.SECOND) < 16) {
                    flushQueuedAlertsAndSync()
                }
            }
        }
    }

    private suspend fun evaluateScheduledDoses() {
        val now = System.currentTimeMillis()
        _nowTickMs.value = now
        val patients = repository.getAllPatients()
        if (patients.isEmpty()) return
        val patientMap = patients.associateBy { it.id }
        val allMedicines = repository.getAllMedicines().filter { it.isActive }
        val medMap = allMedicines.associateBy { it.id }
        val settings = prefsStore.settingsFlow.first()

        // Ensure today's upcoming or catch-up doses exist for active medicines (never fabricate old missed doses)
        val existingDosesSnapshot = repository.getAllDoses()
        val existingIds = existingDosesSnapshot.map { it.id }.toMutableSet()
        val todayKey = IndiaTime.dateKey(now)
        for (med in allMedicines) {
            for (timeStr in med.scheduledTimes) {
                val scheduledMs = EarlyReminderScheduler.computeScheduledTimeMs(
                    hhmm = timeStr,
                    nowMs = now,
                    scheduleNextIfPastToday = false
                )
                val doseId = "dose_${med.id}_${todayKey}_$timeStr"
                if (doseId !in existingIds && scheduledMs + EarlyReminderScheduler.CATCH_UP_WINDOW_MS >= now) {
                    val hasMatchingFutureDose = existingDosesSnapshot.any {
                        it.medicineId == med.id &&
                            IndiaTime.formatHHmm(it.scheduledTime) == timeStr &&
                            it.scheduledTime >= now
                    }
                    // Do not backfill a past slot for a medicine created later today that already scheduled tomorrow
                    if (scheduledMs >= now || !hasMatchingFutureDose) {
                        val created = DoseEvent(
                            id = doseId,
                            medicineId = med.id,
                            patientId = med.patientId,
                            scheduledTime = scheduledMs,
                            status = DoseStatus.PENDING
                        )
                        repository.upsertDose(created)
                        existingIds.add(doseId)
                    }
                }
            }
        }

        val allDoses = repository.getAllDoses()
        val pendingDoses = allDoses.filter { it.status == DoseStatus.PENDING }.sortedBy { it.scheduledTime }
        val firedKeys = prefsStore.getFiredReminderKeys().toMutableSet()
        val newlyFired = mutableListOf<String>()

        for (dose in pendingDoses) {
            val med = medMap[dose.medicineId] ?: continue
            val patient = patientMap[dose.patientId] ?: continue
            val snoozeUntil = snoozedUntil[dose.id] ?: 0L
            if (now < snoozeUntil) continue

            if (_isAppInForeground.value) {
                val beforeKeys = firedKeys.toSet()
                val triggered = EarlyReminderScheduler.evaluateDueReminders(
                    dose = dose,
                    med = med,
                    nowMs = now,
                    firedKeys = firedKeys
                )
                newlyFired.addAll(firedKeys - beforeKeys)

                // Evaluate foreground in-app DueDoseModal independently of firedKeys so AlarmReceiver
                // marking DUE in firedKeys never suppresses the automatic in-app pop-up.
                val dueDelta = now - dose.scheduledTime
                val isDueNow = dueDelta in 0L until EarlyReminderScheduler.CATCH_UP_WINDOW_MS
                val shouldShowInAppDueModal = isDueNow &&
                    _dueDosePrompt.value == null &&
                    dose.id !in promptedDoseIds

                if (shouldShowInAppDueModal) {
                    promptedDoseIds.add(dose.id)
                    _activeEarlyReminder.value = null
                    triggerDueDosePrompt(dose, med)
                } else if (triggered.isNotEmpty()) {
                    if (DoseReminderType.DUE !in triggered) {
                        val stageTitle = if (DoseReminderType.ONE_MIN in triggered) {
                            "1 Minute Reminder"
                        } else {
                            "Upcoming in ${med.reminderMinutesBefore ?: 15} min"
                        }
                        val subtitle = "${med.name} • ${med.dosage.ifBlank { "1 dose" }} at ${IndiaTime.format12Hour(dose.scheduledTime)} IST"
                        _activeEarlyReminder.value = EarlyReminderBannerState(
                            dose = dose,
                            med = med,
                            title = stageTitle,
                            subtitle = subtitle
                        )
                        soundEngine.playReminderChime()
                        if (settings.vibrationEnabled) {
                            soundEngine.vibrate()
                        }
                        soundEngine.speak(
                            text = "$stageTitle. $subtitle",
                            enabled = settings.ttsEnabled,
                            speechLangCode = settings.language.speechLangCode,
                            rate = settings.ttsRate
                        )
                    }
                }
            }

            if (EarlyReminderScheduler.shouldMarkMissedAfterGrace(dose, med, now)) {
                val missed = dose.copy(status = DoseStatus.MISSED, alertStatus = DoseAlertStatus.QUEUED)
                repository.upsertDose(missed)
                alertManager.dispatchAlert(
                    repository = repository,
                    patient = patient,
                    type = AlertType.MISSED_DOSE,
                    details = "${patient.name} missed scheduled dose of ${med.name} (${med.dosage}).",
                    doseEventId = missed.id
                )
                flushQueuedAlertsAndSync()
            }
        }

        if (newlyFired.isNotEmpty()) {
            prefsStore.markReminderKeysFired(newlyFired)
        }
        ReminderAlarmScheduler.scheduleAllUpcomingAlarms(appContext, allMedicines, pendingDoses, now)

        val timedReminders = repository.getAllTimedReminders()
        for (reminder in timedReminders) {
            if (reminder.status == TimedReminderStatus.PENDING || reminder.status == TimedReminderStatus.SNOOZED) {
                val elapsedSinceTrigger = now - reminder.triggerAtMs
                if (elapsedSinceTrigger >= 0L && elapsedSinceTrigger < EarlyReminderScheduler.CATCH_UP_WINDOW_MS) {
                    if (_isAppInForeground.value && promptedTimedReminderIds.add(reminder.id)) {
                        _dueTimedReminderPrompt.value = reminder
                        soundEngine.playReminderChime()
                        if (settings.vibrationEnabled) {
                            soundEngine.vibrate()
                        }
                        val voicePath = reminder.voiceNotePath
                            ?: medMap[reminder.medicineId]?.voiceNotePath
                        val prefix = if (settings.caregiverAssistantEnabled) {
                            "${CaregiverAssistantEngine.effectiveName(settings.caregiverName)}: "
                        } else ""
                        val dosagePart = if (reminder.dosage.isNotBlank()) " ${reminder.dosage}" else ""
                        val speech = "${prefix}Reminder to take ${reminder.medicineName}$dosagePart."
                        playReminderAudioWithFallback(
                            voiceNotePath = voicePath,
                            fallbackSpeech = speech,
                            settings = settings,
                            speakerLabel = if (settings.caregiverAssistantEnabled) {
                                CaregiverAssistantEngine.effectiveName(settings.caregiverName)
                            } else "CareDose Reminder"
                        )
                    }
                }
            }
        }
        ReminderAlarmScheduler.scheduleAllTimedReminders(appContext, timedReminders, now)
    }

    fun selectPatient(patient: PatientProfile) {
        _selectedPatientId.value = patient.id
        viewModelScope.launch {
            if (_devicePubKey.value.isNotBlank()) {
                updateQrState(_devicePubKey.value, _devicePrivKey.value)
            }
        }
    }

    fun setAppMode(mode: AppMode) {
        _appMode.value = mode
        viewModelScope.launch {
            when (mode) {
                AppMode.PATIENT -> prefsStore.saveRoleOnly(UserRole.PATIENT)
                AppMode.GUARDIAN -> prefsStore.saveRoleOnly(UserRole.GUARDIAN)
                AppMode.DUAL -> Unit
            }
        }
        if (mode == AppMode.GUARDIAN && _activeTab.value == UiTab.SCHEDULE) {
            _activeTab.value = UiTab.GUARDIANS
        } else if (mode == AppMode.PATIENT && _activeTab.value == UiTab.GUARDIANS) {
            _activeTab.value = UiTab.SCHEDULE
        }
    }

    fun toggleDualTestMode(enabled: Boolean) {
        if (enabled) {
            _appMode.value = AppMode.DUAL
            showBanner("Dual (Test) Mode enabled.")
        } else {
            val baseRole = uiState.value.appRolePrefs.role ?: UserRole.PATIENT
            _appMode.value = if (baseRole == UserRole.GUARDIAN) AppMode.GUARDIAN else AppMode.PATIENT
            showBanner("Dual (Test) Mode disabled.")
        }
    }

    fun setActiveTab(tab: UiTab) {
        _activeTab.value = tab
    }

    fun setShowAccessibilityModal(show: Boolean) {
        _showAccessibilityModal.value = show
    }

    fun setShowOnboarding(show: Boolean) {
        _showOnboardingOverride.value = show
    }

    fun completeOnboarding(selectedSettings: AccessibilitySettings) {
        viewModelScope.launch {
            prefsStore.updateSettings {
                selectedSettings.copy(onboardingCompleted = true)
            }
            _showOnboardingOverride.value = false
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            prefsStore.updateSettings { it.copy(onboardingCompleted = true) }
            _showOnboardingOverride.value = false
        }
    }

    fun completePatientWizard(
        patient: PatientProfile,
        medicines: List<Medicine>,
        updatedSettings: AccessibilitySettings
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val profileUuid = prefsStore.getOrCreateProfileUuid()
            repository.upsertPatient(patient)
            _selectedPatientId.value = patient.id
            val savedMeds = mutableListOf<Medicine>()
            val allCreatedDoses = mutableListOf<DoseEvent>()
            medicines.forEach { med ->
                val savedMed = med.copy(patientId = patient.id)
                repository.upsertMedicine(savedMed)
                savedMeds.add(savedMed)
                allCreatedDoses.addAll(ensureTodayDosesForMedicine(savedMed, scheduleNextIfPastToday = true))
            }
            if (savedMeds.isNotEmpty()) {
                ReminderAlarmScheduler.scheduleAllUpcomingAlarms(
                    context = appContext,
                    medicines = savedMeds,
                    doses = allCreatedDoses,
                    nowMs = now
                )
            }
            val existingMy = repository.getMyProfile()
            repository.upsertMyProfile(
                MyProfile(
                    id = "my_profile_primary",
                    profileId = existingMy?.profileId?.ifBlank { profileUuid } ?: profileUuid,
                    role = UserRole.PATIENT,
                    name = patient.name,
                    age = patient.age,
                    dob = patient.dob,
                    phone = patient.phone,
                    condition = patient.condition,
                    disabilities = patient.disabilities,
                    disabilityOther = patient.disabilityOther,
                    preferredLanguage = patient.preferredLanguage,
                    updatedAt = now
                )
            )
            prefsStore.updateSettings { updatedSettings.copy(onboardingCompleted = true) }
            prefsStore.saveRoleAndOnboarding(UserRole.PATIENT, true)
            _appMode.value = AppMode.PATIENT
            _activeTab.value = UiTab.SCHEDULE
            _showFirstRunWizard.value = false
            _wizardCanCancel.value = false
            _wizardStartAsGuardian.value = false

            if (savedMeds.isNotEmpty() && !_hasNotificationPermission.value) {
                _showNotificationRationaleDialog.value = true
            }
            evaluateScheduledDoses()

            val (_, endOfTodayMs) = IndiaTime.dayBounds(now)
            val todayCount = allCreatedDoses.count { it.scheduledTime < endOfTodayMs }
            val tomorrowCount = allCreatedDoses.count { it.scheduledTime >= endOfTodayMs }
            val welcomeBanner = when {
                todayCount > 0 && tomorrowCount > 0 ->
                    "Welcome, ${patient.name}! $todayCount dose(s) added to Today's Regimen (IST) and $tomorrowCount past time(s) scheduled for tomorrow."
                todayCount > 0 ->
                    "Welcome, ${patient.name}! $todayCount dose(s) scheduled in Today's Regimen (IST)."
                tomorrowCount > 0 ->
                    "Welcome, ${patient.name}! Selected time(s) already passed today in IST, so $tomorrowCount dose(s) are scheduled for tomorrow."
                else -> "Welcome to CareDose, ${patient.name}!"
            }
            showBanner(welcomeBanner)
        }
    }

    fun completeGuardianWizard(
        guardianProfile: MyProfile,
        updatedSettings: AccessibilitySettings
    ) {
        viewModelScope.launch {
            val profileUuid = prefsStore.getOrCreateProfileUuid()
            val toSave = guardianProfile.copy(
                id = "my_profile_primary",
                profileId = guardianProfile.profileId.ifBlank { profileUuid }
            )
            repository.upsertMyProfile(toSave)
            prefsStore.updateSettings { updatedSettings.copy(onboardingCompleted = true) }
            prefsStore.saveRoleAndOnboarding(UserRole.GUARDIAN, true)
            _appMode.value = AppMode.GUARDIAN
            _activeTab.value = UiTab.GUARDIANS
            _showFirstRunWizard.value = false
            _wizardCanCancel.value = false
            _wizardStartAsGuardian.value = false

            val pendingJoin = _pendingPostWizardJoinProfile.value
            if (pendingJoin != null) {
                _pendingPostWizardJoinProfile.value = null
                _scannedJoinProfile.value = pendingJoin
            }
            showBanner("Guardian setup complete for ${toSave.name}!")
        }
    }

    fun reopenSetupWizard() {
        _wizardStartAsGuardian.value = false
        _wizardCanCancel.value = true
        _showFirstRunWizard.value = true
    }

    fun cancelSetupWizard() {
        if (_wizardCanCancel.value) {
            _showFirstRunWizard.value = false
            _wizardCanCancel.value = false
            _wizardStartAsGuardian.value = false
            _pendingPostWizardJoinProfile.value = null
        }
    }

    fun eraseEverythingAndReset() {
        viewModelScope.launch {
            repository.eraseAllData()
            prefsStore.clearAllRoleAndOnboarding()
            _selectedPatientId.value = null
            _dueDosePrompt.value = null
            _appMode.value = AppMode.PATIENT
            _activeTab.value = UiTab.SCHEDULE
            _wizardCanCancel.value = false
            _wizardStartAsGuardian.value = false
            _showFirstRunWizard.value = true
            showBanner("All CareDose data erased.")
        }
    }

    fun setShowEditMyProfileModal(show: Boolean) {
        _showEditMyProfileModal.value = show
    }

    fun saveMyProfile(profile: MyProfile) {
        viewModelScope.launch {
            val profileUuid = prefsStore.getOrCreateProfileUuid()
            val saved = profile.copy(
                id = "my_profile_primary",
                profileId = profile.profileId.ifBlank { profileUuid },
                updatedAt = System.currentTimeMillis()
            )
            repository.upsertMyProfile(saved)
            if (saved.role == UserRole.PATIENT) {
                val activeP = uiState.value.activePatient
                if (activeP != null) {
                    repository.upsertPatient(
                        activeP.copy(
                            name = saved.name,
                            age = saved.age,
                            dob = saved.dob ?: activeP.dob,
                            phone = saved.phone,
                            condition = saved.condition,
                            disabilities = saved.disabilities,
                            disabilityOther = saved.disabilityOther,
                            preferredLanguage = saved.preferredLanguage
                        )
                    )
                }
            }
            _showEditMyProfileModal.value = false
            showBanner("Profile saved.")
        }
    }

    fun updateQrSharePrefs(transform: (QrSharePreferences) -> QrSharePreferences) {
        viewModelScope.launch {
            prefsStore.updateQrSharePrefs(transform)
        }
    }

    fun setShowQrScanner(show: Boolean) {
        _showQrScanner.value = show
    }

    fun handleIncomingDeepLink(url: String?) {
        if (url.isNullOrBlank()) return
        if (!SecuritySanitizer.isAllowedJoinUrl(url)) {
            showBanner("Blocked invalid or oversized join link.")
            viewModelScope.launch {
                prefsStore.appendSecurityAudit("QR", "Blocked deep link failing scheme/size validation.", "WARN")
            }
            return
        }
        if (!ProfileQrCodec.isCareDoseJoinLink(url)) return
        val decoded = ProfileQrCodec.decodeStrictJoinLink(url)
        if (decoded != null) {
            onScannerDecodedProfile(decoded)
        } else {
            showBanner("This is not a CareDose QR code")
        }
    }

    fun onScannerDecodedProfile(decoded: DecodedJoinProfile) {
        val sec = uiState.value.securityPrefs
        if (sec.requireSignedQr) {
            if (!decoded.signatureVerified) {
                _showQrScanner.value = false
                showBanner("Strict QR policy rejected unsigned or tampered QR code.")
                viewModelScope.launch {
                    prefsStore.appendSecurityAudit("QR", "Rejected unsigned QR for profile ${decoded.profileId}.", "WARN")
                }
                return
            }
            if (decoded.isExpired) {
                _showQrScanner.value = false
                showBanner("QR code expired (>24h old). Ask sender to refresh their QR.")
                viewModelScope.launch {
                    prefsStore.appendSecurityAudit("QR", "Rejected expired QR for profile ${decoded.profileId}.", "WARN")
                }
                return
            }
        }
        viewModelScope.launch {
            val sigTag = when {
                decoded.signatureVerified && !decoded.isExpired -> "ECDSA-verified"
                decoded.isExpired -> "expired"
                else -> "unsigned legacy"
            }
            prefsStore.appendSecurityAudit("QR", "Scanned profile QR (${decoded.role.name}, $sigTag).")
        }
        _showQrScanner.value = false
        val onboarded = uiState.value.appRolePrefs.careDoseOnboarded
        if (!onboarded && decoded.role == UserRole.PATIENT) {
            _pendingContinueAsGuardian.value = decoded
        } else {
            _scannedJoinProfile.value = decoded
        }
    }

    fun confirmContinueAsGuardian() {
        val pending = _pendingContinueAsGuardian.value ?: return
        _pendingContinueAsGuardian.value = null
        _pendingPostWizardJoinProfile.value = pending
        _wizardStartAsGuardian.value = true
        _wizardCanCancel.value = true
        _showFirstRunWizard.value = true
    }

    fun dismissContinueAsGuardianPrompt() {
        _pendingContinueAsGuardian.value = null
    }

    fun dismissScannedJoinProfile() {
        _scannedJoinProfile.value = null
    }

    fun setShowAuditGuide(show: Boolean) {
        _showAuditGuide.value = show
    }

    fun setShowAddChoiceModal(show: Boolean) {
        _showAddChoiceModal.value = show
    }

    fun openPatientModal(patient: PatientProfile? = null) {
        _editingPatient.value = patient
        _showPatientModal.value = true
    }

    fun closePatientModal() {
        _showPatientModal.value = false
        _editingPatient.value = null
        _voicePrefillPatient.value = null
    }

    fun openGuardianModal(show: Boolean) {
        _showGuardianModal.value = show
        if (!show) {
            _voicePrefillGuardian.value = null
        }
    }

    fun openMedicineModal(medicine: Medicine? = null) {
        _editingMedicine.value = medicine
        _showMedicineModal.value = true
    }

    fun closeMedicineModal() {
        voiceNoteRecorder.stopAll()
        _showMedicineModal.value = false
        _editingMedicine.value = null
        _voicePrefillMedicine.value = null
    }

    fun updateSettings(transform: (AccessibilitySettings) -> AccessibilitySettings) {
        viewModelScope.launch {
            prefsStore.updateSettings(transform)
            syncAssistantListeningState()
        }
    }

    fun toggleTts() {
        updateSettings { it.copy(ttsEnabled = !it.ttsEnabled) }
    }

    fun toggleHighContrast() {
        viewModelScope.launch {
            var updatedSettings = uiState.value.settings
            prefsStore.updateSettings { current ->
                current.copy(highContrast = !current.highContrast).also { updatedSettings = it }
            }
            val message = if (updatedSettings.highContrast) {
                "High contrast mode enabled."
            } else {
                "High contrast mode disabled."
            }
            showBanner(message)
            if (updatedSettings.ttsEnabled) {
                soundEngine.speak(
                    text = message,
                    enabled = true,
                    speechLangCode = updatedSettings.language.speechLangCode,
                    rate = updatedSettings.ttsRate
                )
            }
        }
    }

    fun resetAccessibilityDefaults() {
        viewModelScope.launch {
            prefsStore.resetDefaults()
            showBanner("Accessibility defaults restored.")
        }
    }

    fun updateFloatingButtonOffset(dx: Float, dy: Float) {
        updateSettings {
            it.copy(
                floatingBtnOffsetX = (it.floatingBtnOffsetX + dx).coerceIn(-40f, 900f),
                floatingBtnOffsetY = (it.floatingBtnOffsetY + dy).coerceIn(-1600f, 60f)
            )
        }
    }

    fun resetFloatingButtonPosition() {
        updateSettings { it.copy(floatingBtnOffsetX = 0f, floatingBtnOffsetY = 0f) }
    }

    fun savePatient(patient: PatientProfile) {
        viewModelScope.launch {
            repository.upsertPatient(patient)
            _selectedPatientId.value = patient.id
            closePatientModal()
            showBanner("Saved patient profile: ${patient.name}")
        }
    }

    fun deletePatient(patientId: String) {
        viewModelScope.launch {
            AlertLifecycle.archiveAlertsForPatient(repository, patientId, "PATIENT_DELETED")
            repository.deletePatientCascade(patientId)
            if (_selectedPatientId.value == patientId) {
                _selectedPatientId.value = repository.getAllPatients().firstOrNull()?.id
            }
            showBanner("Patient profile deleted and alerts archived.")
        }
    }

    fun saveGuardian(name: String, phone: String, relationship: String, connectionType: ConnectionType) {
        viewModelScope.launch {
            val kp = withContext(Dispatchers.Default) { CryptoEngine.generateKeyPair() }
            val guardian = GuardianProfile(
                id = "guardian_${System.currentTimeMillis()}",
                name = name.trim(),
                phone = phone.trim().ifBlank { null },
                relationship = relationship.trim().ifBlank { "Caregiver" },
                pairingPublicKey = CryptoEngine.exportPublicKeyBase64(kp.public),
                connectionType = connectionType,
                pairingStatus = PairingStatus.PAIRED,
                pairedAt = System.currentTimeMillis()
            )
            repository.upsertGuardian(guardian)
            alertManager.checkLocalTransportAvailability(repository.getAllGuardians())
            openGuardianModal(false)
            showBanner("Saved local guardian: ${guardian.name}. Local contact only until QR pairing.")
        }
    }

    fun deleteGuardian(guardianId: String) {
        viewModelScope.launch {
            repository.deleteGuardian(guardianId)
            alertManager.checkLocalTransportAvailability(repository.getAllGuardians())
            showBanner("Guardian access revoked.")
        }
    }

    fun saveMedicine(medicine: Medicine, triggerImmediatePrompt: Boolean = false) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val hadExistingMeds = repository.getAllMedicines().isNotEmpty()
            var targetPatientId = medicine.patientId
            if (targetPatientId.isBlank() || repository.getPatient(targetPatientId) == null) {
                val existing = repository.getAllPatients().firstOrNull()
                if (existing != null) {
                    targetPatientId = existing.id
                } else {
                    val autoPatient = PatientProfile(
                        id = "patient_$now",
                        name = "My Care Profile",
                        preferredLanguage = uiState.value.settings.language.code,
                        lastQualifyingCheckIn = now,
                        createdAt = now
                    )
                    repository.upsertPatient(autoPatient)
                    _selectedPatientId.value = autoPatient.id
                    targetPatientId = autoPatient.id
                }
            }
            val isNewMedicine = repository.getMedicine(medicine.id) == null
            val savedMed = medicine.copy(patientId = targetPatientId)
            repository.upsertMedicine(savedMed)

            if (!isNewMedicine) {
                val activeTimeSet = savedMed.scheduledTimes.toSet()
                val stalePending = repository.getAllDoses().filter { dose ->
                    dose.medicineId == savedMed.id &&
                        dose.status == DoseStatus.PENDING &&
                        IndiaTime.formatHHmm(dose.scheduledTime) !in activeTimeSet
                }
                stalePending.forEach { repository.deleteDose(it.id) }
            }

            val createdDoses = ensureTodayDosesForMedicine(
                medicine = savedMed,
                scheduleNextIfPastToday = !triggerImmediatePrompt
            )
            ReminderAlarmScheduler.scheduleAllUpcomingAlarms(
                context = appContext,
                medicines = listOf(savedMed),
                doses = createdDoses,
                nowMs = now
            )
            closeMedicineModal()

            val (_, endOfTodayMs) = IndiaTime.dayBounds(now)
            val todaySlots = createdDoses
                .filter { it.scheduledTime < endOfTodayMs }
                .map { IndiaTime.format12Hour(it.scheduledTime) }
                .distinct()
            val tomorrowSlots = createdDoses
                .filter { it.scheduledTime >= endOfTodayMs }
                .map { IndiaTime.format12Hour(it.scheduledTime) }
                .distinct()

            val bannerMsg = when {
                tomorrowSlots.isNotEmpty() && todaySlots.isNotEmpty() -> {
                    "Saved ${savedMed.name} for today (${todaySlots.joinToString(", ")} IST). " +
                        "${tomorrowSlots.joinToString(", ")} IST already passed today, so scheduled for tomorrow."
                }
                tomorrowSlots.isNotEmpty() -> {
                    "Saved ${savedMed.name}. ${tomorrowSlots.joinToString(", ")} IST already passed today, so scheduled for tomorrow."
                }
                todaySlots.isNotEmpty() -> {
                    "Saved ${savedMed.name} (${savedMed.totalStock} ${savedMed.unitType}) for today at ${todaySlots.joinToString(", ")} IST."
                }
                else -> {
                    "Saved ${savedMed.name} (${savedMed.totalStock} ${savedMed.unitType})."
                }
            }
            showBanner(bannerMsg)

            // Prompt friendly notification explanation when the first medicine is added if permission isn't granted
            if (!hadExistingMeds && !_hasNotificationPermission.value) {
                _showNotificationRationaleDialog.value = true
            }

            if (triggerImmediatePrompt) {
                val firstDose = createdDoses.firstOrNull() ?: DoseEvent(
                    id = "dose_now_${System.currentTimeMillis()}",
                    medicineId = savedMed.id,
                    patientId = savedMed.patientId,
                    scheduledTime = System.currentTimeMillis(),
                    status = DoseStatus.PENDING
                ).also { repository.upsertDose(it) }
                triggerDueDosePrompt(firstDose, savedMed)
            } else {
                evaluateScheduledDoses()
            }
        }
    }

    private suspend fun ensureTodayDosesForMedicine(
        medicine: Medicine,
        scheduleNextIfPastToday: Boolean = false
    ): List<DoseEvent> {
        val now = System.currentTimeMillis()
        val existingDoses = repository.getAllDoses()
        val todayKey = IndiaTime.dateKey(now)
        val created = mutableListOf<DoseEvent>()

        for (timeStr in medicine.scheduledTimes) {
            val todayDoseId = "dose_${medicine.id}_${todayKey}_$timeStr"
            val existingToday = existingDoses.firstOrNull { it.id == todayDoseId }
            if (existingToday != null) {
                created.add(existingToday)
                continue
            }

            val scheduledMs = EarlyReminderScheduler.computeScheduledTimeMs(
                hhmm = timeStr,
                nowMs = now,
                scheduleNextIfPastToday = scheduleNextIfPastToday
            )
            val dateKey = IndiaTime.dateKey(scheduledMs)
            val doseId = "dose_${medicine.id}_${dateKey}_$timeStr"
            val existing = existingDoses.firstOrNull { it.id == doseId }
            if (existing == null) {
                val newDose = DoseEvent(
                    id = doseId,
                    medicineId = medicine.id,
                    patientId = medicine.patientId,
                    scheduledTime = scheduledMs,
                    status = DoseStatus.PENDING
                )
                repository.upsertDose(newDose)
                created.add(newDose)
            } else {
                created.add(existing)
            }
        }
        return created
    }

    fun deleteMedicine(medicineId: String) {
        viewModelScope.launch {
            val existing = repository.getMedicine(medicineId)
            existing?.voiceNotePath?.let { path ->
                voiceNoteRecorder.deleteVoiceNote(path)
            }
            repository.deleteMedicine(medicineId)
            showBanner("Medication removed from cabinet.")
        }
    }

    fun refillMedicine(medicine: Medicine, addTablets: Int) {
        if (addTablets <= 0) return
        viewModelScope.launch {
            val updated = medicine.copy(totalStock = medicine.totalStock + addTablets)
            repository.upsertMedicine(updated)
            showBanner("Refilled ${medicine.name}: +$addTablets tablets (now ${updated.totalStock}).")
        }
    }

    private fun playReminderAudioWithFallback(
        voiceNotePath: String?,
        fallbackSpeech: String,
        settings: AccessibilitySettings,
        speakerLabel: String = ""
    ) {
        val played = voiceNoteRecorder.playFile(
            path = voiceNotePath,
            useAlarmStream = false,
            onFallbackNeeded = {
                soundEngine.speak(
                    text = fallbackSpeech,
                    enabled = settings.ttsEnabled,
                    speechLangCode = settings.language.speechLangCode,
                    rate = if (settings.caregiverAssistantEnabled) settings.caregiverVoiceRate else settings.ttsRate,
                    voiceName = if (settings.caregiverAssistantEnabled) settings.caregiverVoiceName else "",
                    speakerLabel = speakerLabel
                )
            }
        )
        if (played) {
            soundEngine.showCaptionOnly(
                heardText = "",
                replyText = fallbackSpeech,
                speakerLabel = speakerLabel.ifBlank { "Recorded Reminder" }
            )
        }
    }

    fun replayMedicineReminderAudio(med: Medicine) {
        val settings = uiState.value.settings
        val speaker = if (settings.caregiverAssistantEnabled) {
            CaregiverAssistantEngine.effectiveName(settings.caregiverName)
        } else {
            ""
        }
        val speech = "${I18nService.t(TKey.TIME_FOR_MEDICINE, settings.language)}. ${med.name}, ${med.dosage}. ${med.instructions}"
        playReminderAudioWithFallback(
            voiceNotePath = med.voiceNotePath,
            fallbackSpeech = speech,
            settings = settings,
            speakerLabel = speaker
        )
    }

    fun triggerDueDosePrompt(dose: DoseEvent, med: Medicine) {
        runCatching { appContext.stopService(Intent(appContext, ReminderAlarmService::class.java)) }
        _dueDosePrompt.value = dose to med
        val settings = uiState.value.settings
        soundEngine.playReminderChime()
        if (settings.vibrationEnabled) {
            soundEngine.vibrate()
        }
        if (settings.caregiverAssistantEnabled) {
            val assistantName = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
            val promptSpeech = CaregiverAssistantEngine.buildDueAnnouncement(assistantName, med, settings.language)
            playReminderAudioWithFallback(
                voiceNotePath = med.voiceNotePath,
                fallbackSpeech = promptSpeech,
                settings = settings,
                speakerLabel = assistantName
            )
        } else {
            val promptSpeech = I18nService.t(TKey.TIME_FOR_MEDICINE, settings.language) +
                ". ${med.name}, ${med.dosage}. ${med.instructions}"
            playReminderAudioWithFallback(
                voiceNotePath = med.voiceNotePath,
                fallbackSpeech = promptSpeech,
                settings = settings
            )
        }
    }

    fun dismissDueDosePrompt() {
        scheduledListenAfterTtsJob?.cancel()
        listeningWindowEndsAtMs = 0L
        pendingDisambiguation = null
        _pendingDisambiguationOptions.value = emptyList()
        _dueDosePrompt.value = null
        syncAssistantListeningState()
    }

    fun snoozeDueDose(dose: DoseEvent) {
        runCatching { appContext.stopService(Intent(appContext, ReminderAlarmService::class.java)) }
        snoozedUntil[dose.id] = System.currentTimeMillis() + 5L * 60_000L
        promptedDoseIds.remove(dose.id)
        if (_activeEarlyReminder.value?.dose?.id == dose.id) {
            _activeEarlyReminder.value = null
        }
        dismissDueDosePrompt()
        viewModelScope.launch {
            val med = repository.getMedicine(dose.medicineId)
            ReminderAlarmScheduler.scheduleSnoozeAlarm(
                context = appContext,
                doseId = dose.id,
                medId = dose.medicineId,
                medName = med?.name ?: "Medicine",
                dosage = med?.dosage.orEmpty(),
                voiceNotePath = med?.voiceNotePath,
                isTimedReminder = false,
                timedReminderId = "",
                delayMs = 5L * 60_000L
            )
        }
        showBanner("Reminder snoozed for 5 minutes.")
    }

    fun confirmDose(
        dose: DoseEvent,
        med: Medicine,
        taken: Boolean,
        customSpokenText: String? = null,
        heardText: String = "",
        speakerLabel: String = ""
    ) {
        runCatching { appContext.stopService(Intent(appContext, ReminderAlarmService::class.java)) }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val settings = uiState.value.settings
            val wasTakenAlready = dose.status == DoseStatus.CONFIRMED_YES

            val updatedDose = dose.copy(
                status = if (taken) DoseStatus.CONFIRMED_YES else DoseStatus.CONFIRMED_NO,
                confirmedAt = now,
                alertStatus = if (taken) DoseAlertStatus.NOT_APPLICABLE else DoseAlertStatus.QUEUED
            )
            repository.upsertDose(updatedDose)

            var updatedMed = med
            if (taken) {
                if (!wasTakenAlready && med.totalStock > 0) {
                    updatedMed = med.copy(totalStock = (med.totalStock - 1).coerceAtLeast(0))
                    repository.upsertMedicine(updatedMed)
                }
                EscalationWatchdog.recordQualifyingCheckIn(repository, dose.patientId, now)
                // Resolve any active alerts for this dose
                for (alert in repository.getAllAlerts()) {
                    if (alert.doseEventId == dose.id && alert.archivedAt == null) {
                        alertManager.acknowledgeAlert(repository, alert.id, "patient_self_confirm")
                    }
                }
                soundEngine.playSuccessChime()
                val leftCount = updatedMed.totalStock
                val unit = updatedMed.unitType
                val spoken = customSpokenText ?: (
                    I18nService.t(
                        TKey.DOSE_SPOKEN_CONFIRMED,
                        settings.language,
                        mapOf("med" to updatedMed.name)
                    ) + " $leftCount $unit left."
                )
                soundEngine.speak(
                    text = spoken,
                    enabled = settings.ttsEnabled,
                    speechLangCode = settings.language.speechLangCode,
                    rate = if (customSpokenText != null) settings.caregiverVoiceRate else settings.ttsRate,
                    voiceName = if (customSpokenText != null) settings.caregiverVoiceName else "",
                    heardText = heardText,
                    speakerLabel = speakerLabel
                )
                val lowStockTag = if (leftCount <= updatedMed.lowStockThreshold) " Low stock!" else ""
                showBanner("Recorded ${updatedMed.name} as taken — $leftCount $unit left.$lowStockTag")
            } else {
                val patient = repository.getPatient(dose.patientId)
                if (patient != null) {
                    alertManager.dispatchAlert(
                        repository = repository,
                        patient = patient,
                        type = AlertType.DOSE_DECLINED,
                        details = "${patient.name} tapped NO for ${med.name} (${med.dosage}).",
                        doseEventId = updatedDose.id
                    )
                    flushQueuedAlertsAndSync()
                }
                soundEngine.playAlertChime()
                val spoken = customSpokenText ?: I18nService.t(TKey.DOSE_SPOKEN_DECLINED, settings.language)
                soundEngine.speak(
                    text = spoken,
                    enabled = settings.ttsEnabled,
                    speechLangCode = settings.language.speechLangCode,
                    rate = if (customSpokenText != null) settings.caregiverVoiceRate else settings.ttsRate,
                    voiceName = if (customSpokenText != null) settings.caregiverVoiceName else "",
                    heardText = heardText,
                    speakerLabel = speakerLabel
                )
            }

            _dueDosePrompt.value?.let { (d, _) ->
                if (d.id == dose.id) {
                    _dueDosePrompt.value = updatedDose to updatedMed
                }
            }
            if (_activeEarlyReminder.value?.dose?.id == dose.id) {
                _activeEarlyReminder.value = null
            }
        }
    }

    fun recordSafeCheckIn() {
        val patient = uiState.value.activePatient ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            EscalationWatchdog.recordQualifyingCheckIn(repository, patient.id, now)
            for (alert in repository.getAllAlerts()) {
                if (alert.patientId == patient.id && alert.type == AlertType.SILENCE_48H_ESCALATION && alert.archivedAt == null) {
                    alertManager.acknowledgeAlert(repository, alert.id, "patient_safe_checkin")
                }
            }
            soundEngine.playSuccessChime()
            showBanner("Conscious check-in recorded! 48-hour safety clock reset.")
        }
    }

    fun guardianAction(doseId: String?, action: GuardianActionType, alertId: String? = null) {
        viewModelScope.launch {
            val myName = uiState.value.myProfile?.name?.ifBlank { null }
                ?: uiState.value.guardians.firstOrNull()?.name
                ?: "Guardian"
            val guardianId = uiState.value.firebaseUserUid ?: uiState.value.guardians.firstOrNull()?.id ?: "guardian_local"
            if (doseId != null) {
                alertManager.guardianConfirmDose(repository, doseId, guardianId, action, alertId)
            } else {
                if (action == GuardianActionType.CONFIRMED_TAKEN) {
                    uiState.value.activePatient?.let { patient ->
                        EscalationWatchdog.recordQualifyingCheckIn(repository, patient.id, System.currentTimeMillis())
                    }
                }
                if (alertId != null) {
                    alertManager.acknowledgeAlert(repository, alertId, guardianId)
                }
            }
            if (alertId != null) {
                sendEncryptedAckForAlert(alertId = alertId, doseEventId = doseId, action = action, guardianId = guardianId, guardianName = myName)
            }
            soundEngine.playSuccessChime()
            showBanner("Guardian action saved: ${action.name}")
        }
    }

    fun acknowledgeAlertOnly(alertId: String) {
        viewModelScope.launch {
            val myName = uiState.value.myProfile?.name?.ifBlank { null }
                ?: uiState.value.guardians.firstOrNull()?.name
                ?: "Guardian"
            val guardianId = uiState.value.firebaseUserUid ?: uiState.value.guardians.firstOrNull()?.id ?: "guardian_local"
            val alert = repository.getAlert(alertId)
            alertManager.acknowledgeAlert(repository, alertId, guardianId)
            sendEncryptedAckForAlert(
                alertId = alertId,
                doseEventId = alert?.doseEventId,
                action = GuardianActionType.ACKNOWLEDGED_ONLY,
                guardianId = guardianId,
                guardianName = myName
            )
            showBanner("Alert acknowledged.")
        }
    }

    fun testLocalSync() {
        val result = alertManager.testLocalSync(uiState.value.guardians)
        showBanner(result)
    }

    fun pingGuardian(guardian: GuardianProfile) {
        viewModelScope.launch {
            val patient = uiState.value.activePatient
            if (patient != null) {
                alertManager.dispatchAlert(
                    repository = repository,
                    patient = patient,
                    type = AlertType.SYSTEM_TEST,
                    details = "Encrypted Ping verification to ${guardian.name} via ${guardian.connectionType.name}.",
                    preferChannel = if (guardian.connectionType == ConnectionType.WIFI_LAN) AlertChannel.WIFI_LAN else AlertChannel.BLUETOOTH
                )
            }
            soundEngine.playSuccessChime()
            showBanner("Ping verified for ${guardian.name} (ECDH SAS ${CryptoEngine.get6DigitVerificationCode(guardian.pairingPublicKey)}).")
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val todayKey = IndiaTime.dateKey(now)
            val maria = PatientProfile(
                id = "patient_maria",
                name = "Maria Silva",
                dob = "1951-04-18 (Age 75)",
                phone = "+1 555 014 8821",
                preferredLanguage = uiState.value.settings.language.code,
                highContrast = false,
                largeFont = false,
                screenReaderVoice = true,
                vibrationAlert = true,
                lastQualifyingCheckIn = now - 2L * 60 * 60 * 1000L,
                createdAt = now,
                isDemo = true
            )
            repository.upsertPatient(maria)

            val med1 = Medicine(
                id = "med_demo_1",
                patientId = maria.id,
                name = "Red Tablet (Lisinopril)",
                dosage = "10mg • 1 tablet",
                instructions = "Take after breakfast with water",
                scheduledTimes = listOf("08:00"),
                startDate = todayKey,
                pillColor = "Red",
                totalStock = 20,
                lowStockThreshold = 5
            )
            val med2 = Medicine(
                id = "med_demo_2",
                patientId = maria.id,
                name = "Metformin",
                dosage = "500mg • 1 tablet",
                instructions = "Take with lunch",
                scheduledTimes = listOf("13:00"),
                startDate = todayKey,
                pillColor = "White",
                totalStock = 30,
                lowStockThreshold = 5
            )
            val med3 = Medicine(
                id = "med_demo_3",
                patientId = maria.id,
                name = "Calcium + Vitamin D3",
                dosage = "600mg • 1 tablet",
                instructions = "Take after dinner",
                scheduledTimes = listOf("20:00"),
                startDate = todayKey,
                pillColor = "Blue",
                totalStock = 15,
                lowStockThreshold = 5
            )
            repository.upsertMedicine(med1)
            repository.upsertMedicine(med2)
            repository.upsertMedicine(med3)

            val guardianKp = withContext(Dispatchers.Default) { CryptoEngine.generateKeyPair() }
            val elena = GuardianProfile(
                id = "guardian_elena",
                name = "Elena Silva",
                phone = "+1 555 019 3340",
                relationship = "Daughter",
                pairingPublicKey = CryptoEngine.exportPublicKeyBase64(guardianKp.public),
                connectionType = ConnectionType.BLUETOOTH,
                pairingStatus = PairingStatus.PAIRED,
                pairedAt = now
            )
            repository.upsertGuardian(elena)

            fun todayAt(hour: Int, minute: Int): Long = IndiaTime.calendar(now).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            repository.upsertDose(
                DoseEvent(
                    id = "dose_demo_1_$todayKey",
                    medicineId = med1.id,
                    patientId = maria.id,
                    scheduledTime = todayAt(8, 0),
                    status = DoseStatus.CONFIRMED_YES,
                    confirmedAt = todayAt(8, 2)
                )
            )
            repository.upsertDose(
                DoseEvent(
                    id = "dose_demo_2_$todayKey",
                    medicineId = med2.id,
                    patientId = maria.id,
                    scheduledTime = todayAt(13, 0),
                    status = DoseStatus.PENDING
                )
            )
            repository.upsertDose(
                DoseEvent(
                    id = "dose_demo_3_$todayKey",
                    medicineId = med3.id,
                    patientId = maria.id,
                    scheduledTime = todayAt(20, 0),
                    status = DoseStatus.PENDING
                )
            )

            // Seed past 6 days adherence history for the 7-day chart
            for (dayOffset in 1..6) {
                val cal = IndiaTime.calendar(now).apply {
                    add(Calendar.DAY_OF_YEAR, -dayOffset)
                }
                val dKey = IndiaTime.dateKey(cal.timeInMillis)
                val ts = cal.apply {
                    set(Calendar.HOUR_OF_DAY, 9)
                    set(Calendar.MINUTE, 0)
                }.timeInMillis
                repository.upsertDose(
                    DoseEvent(
                        id = "dose_hist_${dayOffset}_a_$dKey",
                        medicineId = med1.id,
                        patientId = maria.id,
                        scheduledTime = ts,
                        status = DoseStatus.CONFIRMED_YES,
                        confirmedAt = ts + 60_000L
                    )
                )
                repository.upsertDose(
                    DoseEvent(
                        id = "dose_hist_${dayOffset}_b_$dKey",
                        medicineId = med2.id,
                        patientId = maria.id,
                        scheduledTime = ts + 4 * 3600_000L,
                        status = if (dayOffset == 2) DoseStatus.MISSED else DoseStatus.CONFIRMED_YES,
                        confirmedAt = if (dayOffset == 2) null else ts + 4 * 3600_000L + 120_000L
                    )
                )
            }

            _selectedPatientId.value = maria.id
            alertManager.checkLocalTransportAvailability(repository.getAllGuardians())
            showBanner("Loaded Sample Demo: Maria Silva, 3 medications, and Guardian Elena Silva.")
        }
    }

    // --- 6 Simulation & Audit Scenarios ---
    fun runScenario1ImmediateDueDose() {
        viewModelScope.launch {
            val patient = uiState.value.activePatient
            if (patient == null) {
                showBanner("Add a patient or load Sample Demo first.")
                return@launch
            }
            val med = uiState.value.medicines.firstOrNull() ?: Medicine(
                id = "med_sim_${System.currentTimeMillis()}",
                patientId = patient.id,
                name = "Lisinopril Test",
                dosage = "10mg • 1 tablet",
                instructions = "Take with a glass of water after food",
                scheduledTimes = listOf("08:00"),
                totalStock = 20
            ).also { repository.upsertMedicine(it) }

            val dose = DoseEvent(
                id = "dose_sim_${System.currentTimeMillis()}",
                medicineId = med.id,
                patientId = patient.id,
                scheduledTime = System.currentTimeMillis(),
                status = DoseStatus.PENDING
            )
            repository.upsertDose(dose)
            triggerDueDosePrompt(dose, med)
        }
    }

    fun runScenario2Simulate5MinMissedDose() {
        viewModelScope.launch {
            val patient = uiState.value.activePatient
            if (patient == null) {
                showBanner("Add a patient or load Sample Demo first.")
                return@launch
            }
            val med = uiState.value.medicines.firstOrNull() ?: Medicine(
                id = "med_sim_miss_${System.currentTimeMillis()}",
                patientId = patient.id,
                name = "Metformin Test",
                dosage = "500mg",
                totalStock = 20
            ).also { repository.upsertMedicine(it) }

            val now = System.currentTimeMillis()
            val missedDose = DoseEvent(
                id = "dose_missed_sim_$now",
                medicineId = med.id,
                patientId = patient.id,
                scheduledTime = now - 6L * 60_000L,
                status = DoseStatus.MISSED,
                alertStatus = DoseAlertStatus.QUEUED
            )
            repository.upsertDose(missedDose)
            alertManager.dispatchAlert(
                repository = repository,
                patient = patient,
                type = AlertType.MISSED_DOSE,
                details = "[SIMULATION] +5m Missed Dose escalation for ${patient.name}: ${med.name}.",
                doseEventId = missedDose.id
            )
            flushQueuedAlertsAndSync()
            soundEngine.playAlertChime()
            showBanner("Simulated +5m Missed Dose alert queued for Guardian.")
        }
    }

    fun runScenario3Simulate49hSilence() {
        viewModelScope.launch {
            val patient = uiState.value.activePatient
            if (patient == null) {
                showBanner("Add a patient or load Sample Demo first.")
                return@launch
            }
            val now = System.currentTimeMillis()
            if (uiState.value.medicines.isEmpty()) {
                repository.upsertMedicine(
                    Medicine(
                        id = "med_watchdog_${System.currentTimeMillis()}",
                        patientId = patient.id,
                        name = "Daily Maintenance Med",
                        dosage = "1 tablet",
                        totalStock = 20
                    )
                )
            }
            val backdated = patient.copy(lastQualifyingCheckIn = now - 49L * 60 * 60 * 1000L)
            repository.upsertPatient(backdated)
            val triggered = EscalationWatchdog.evaluateAllPatients(repository, alertManager, now)
            flushQueuedAlertsAndSync()
            _nowTickMs.value = now
            soundEngine.playAlertChime()
            showBanner("Simulated 49h silence: ${triggered.size} escalation alert(s) triggered.")
        }
    }

    fun runScenario4TestAudioChimes() {
        soundEngine.playReminderChime()
        if (uiState.value.settings.vibrationEnabled) soundEngine.vibrate()
        val lang = uiState.value.settings.language
        soundEngine.speak(
            "CareDose offline audio chime and speech check in ${lang.displayName}.",
            uiState.value.settings.ttsEnabled,
            lang.speechLangCode,
            uiState.value.settings.ttsRate
        )
        showBanner("Offline AudioTrack PCM chimes & TTS triggered.")
    }

    fun runScenario5CryptoRoundtrip(): String {
        val payload = "CareDose:ALERT|patient=Maria|dose=Lisinopril_10mg|ts=${System.currentTimeMillis()}"
        val result = CryptoEngine.runSelfTest(payload)
        showBanner(if (result.passed) "ECDH P-256 + AES-256-GCM Roundtrip PASSED" else "Crypto test failed")
        return buildString {
            appendLine("ECDH P-256 + AES-256-GCM Verification")
            appendLine("Status: ${if (result.passed) "PASSED (Zero-Knowledge Verified)" else "FAILED"}")
            appendLine("SAS Code: ${result.sasCode}")
            appendLine("Ciphertext Preview: ${result.ciphertextPreview}")
            appendLine("Decrypted Match: ${result.decryptedText}")
        }
    }

    fun runScenario6ArchiveObsoleteAlerts() {
        viewModelScope.launch {
            val archived = AlertLifecycle.archiveObsoleteAlerts(repository)
            showBanner("Archived $archived obsolete demo/orphan alert(s).")
        }
    }

    fun saveBottlePhoto(uri: Uri): String? {
        return runCatching {
            val dir = File(appContext.filesDir, "med_photos").apply { mkdirs() }
            val dest = File(dir, "med_${System.currentTimeMillis()}.jpg")
            require(SecuritySanitizer.isSafeInternalFile(dir, dest.absolutePath)) { "Unsafe photo file destination" }
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            dest.canonicalPath
        }.getOrNull()
    }

    fun buildAuditJsonExport(): String {
        val state = uiState.value
        return JSONObject().apply {
            put("app", "CareDose")
            put("exportedAt", IndiaTime.format("yyyy-MM-dd'T'HH:mm:ssZ"))
            put("patientsCount", state.patients.size)
            put("medicinesCount", state.allMedicines.size)
            put("alerts", JSONArray().apply {
                state.alerts.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("patientId", a.patientId)
                        put("type", a.type.name)
                        put("status", a.status.name)
                        put("channel", a.channelUsed.name)
                        put("timestamp", a.timestamp)
                        put("details", a.details)
                        put("archivedReason", a.archivedReason ?: JSONObject.NULL)
                    })
                }
            })
            put("doses", JSONArray().apply {
                state.doses.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("medicineId", d.medicineId)
                        put("status", d.status.name)
                        put("scheduledTime", d.scheduledTime)
                        put("confirmedAt", d.confirmedAt ?: JSONObject.NULL)
                    })
                }
            })
            put("voiceActions", JSONArray().apply {
                state.voiceActions.forEach { v ->
                    put(JSONObject().apply {
                        put("id", v.id)
                        put("assistantName", v.assistantName)
                        put("heardText", v.heardText)
                        put("intent", v.intent.name)
                        put("replyText", v.replyText)
                        put("outcomeSummary", v.outcomeSummary)
                        put("timestamp", v.timestamp)
                    })
                }
            })
        }.toString(2)
    }

    fun setNetworkOnline(online: Boolean) {
        val wasOffline = !_isNetworkOnline.value
        _isNetworkOnline.value = online
        if (online && wasOffline) {
            flushQueuedAlertsAndSync()
        }
    }

    fun signOutGoogleRelay(credentialManager: CredentialManager) {
        GoogleAuthHelper.signOut(
            credentialManager = credentialManager,
            scope = viewModelScope,
            onBeforeAuthSignOut = {
                stopAllRelayListeners()
            },
            onSignOutComplete = {
                showBanner("Signed out of Google live relay.")
            }
        )
    }

    private fun stopAllRelayListeners() {
        relayMasterJob?.cancel()
        relayMasterJob = null
        channelListenerJobs.values.forEach { it.cancel() }
        channelListenerJobs.clear()
        decryptedIncomingRequests.clear()
        _incomingPairRequests.value = emptyList()
    }

    private fun observeFirebaseAuthAndRelay() {
        viewModelScope.launch {
            GoogleAuthHelper.authStateFlow().collect { user ->
                _firebaseUserUid.value = user?.uid
                _firebaseUserEmail.value = user?.email
                stopAllRelayListeners()
                if (user != null && relayRepository.isConfigured) {
                    val pub = _devicePubKey.value
                    val myProfile = repository.getMyProfile()
                    val profileId = myProfile?.profileId?.ifBlank { null }
                        ?: prefsStore.getOrCreateProfileUuid()
                    if (pub.isNotBlank() && profileId.isNotBlank()) {
                        relayRepository.publishProfileDirectory(profileId, pub)
                    }
                    startRelayListeners(user.uid)
                    flushQueuedAlertsAndSync()
                }
            }
        }
    }

    private fun startRelayListeners(uid: String) {
        relayMasterJob?.cancel()
        relayMasterJob = viewModelScope.launch {
            launch {
                relayRepository.observePairRequests(uid).collect { docs ->
                    handlePairRequestDocs(uid, docs)
                }
            }
            launch {
                relayRepository.observePairingChannels(uid).collect { channels ->
                    val activeChannels = channels.filter { it.status == "PAIRED" }
                    val revokedChannels = channels.filter { it.status == "REVOKED" }

                    for (revoked in revokedChannels) {
                        if (handledRevocations.add(revoked.id)) {
                            handleRemoteRevocation(revoked.id)
                        }
                    }

                    val activeIds = activeChannels.map { it.id }.toSet()
                    val staleJobs = channelListenerJobs.keys.filter { it !in activeIds }
                    staleJobs.forEach { oldId ->
                        channelListenerJobs.remove(oldId)?.cancel()
                    }

                    val localPairings = repository.getAllPairings().associateBy { it.pairingId }
                    for (channel in activeChannels) {
                        val local = localPairings[channel.id]
                        if (local != null && local.status == PairingStatus.PAIRED && !local.sharedSecretBase64.isNullOrBlank()) {
                            if (!channelListenerJobs.containsKey(channel.id)) {
                                channelListenerJobs[channel.id] = launch {
                                    relayRepository.observeChannelMessages(channel.id, uid).collect { msgs ->
                                        handleChannelMessages(channel.id, uid, msgs)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun handlePairRequestDocs(uid: String, docs: List<PairRequestDoc>) {
        val incomingList = mutableListOf<IncomingPairRequestUi>()
        val myPub = _devicePubKey.value
        val myPriv = _devicePrivKey.value
        if (myPub.isBlank() || myPriv.isBlank()) return

        for (doc in docs) {
            if (doc.recipientUid == uid) {
                val decodedUi = decryptedIncomingRequests.getOrPut(doc.id) {
                    val decryptedMeta = runCatching {
                        val sharedKey = CryptoEngine.deriveSharedSecret(
                            CryptoEngine.importPrivateKey(myPriv),
                            CryptoEngine.importPublicKey(doc.guardianPublicKey)
                        )
                        val json = CryptoEngine.decryptPayload(sharedKey, doc.iv, doc.ciphertext)
                        RelayPayloadCodec.decodePairMeta(json)
                    }.getOrNull()
                    val sas = CryptoEngine.get6DigitVerificationCode(myPub, doc.guardianPublicKey)
                    IncomingPairRequestUi(
                        pairingId = doc.id,
                        senderUid = doc.senderUid,
                        recipientUid = doc.recipientUid,
                        targetProfileId = doc.targetProfileId,
                        guardianPublicKey = doc.guardianPublicKey,
                        guardianName = decryptedMeta?.guardianName ?: "Guardian",
                        guardianPhone = decryptedMeta?.guardianPhone,
                        guardianRelationship = decryptedMeta?.guardianRelationship ?: "Caregiver",
                        guardianProfileId = decryptedMeta?.guardianProfileId.orEmpty(),
                        sasCode = sas,
                        status = doc.status,
                        patientConfirmed = doc.patientConfirmed,
                        guardianConfirmed = doc.guardianConfirmed
                    )
                }.copy(
                    status = doc.status,
                    patientConfirmed = doc.patientConfirmed,
                    guardianConfirmed = doc.guardianConfirmed
                )
                decryptedIncomingRequests[doc.id] = decodedUi

                if (doc.status == "PENDING") {
                    incomingList.add(decodedUi)
                }

                val currentSas = _activeSasVerification.value
                if (currentSas?.pairingId == doc.id) {
                    val trustedNow = doc.patientConfirmed && doc.guardianConfirmed
                    _activeSasVerification.value = currentSas.copy(
                        localConfirmed = doc.patientConfirmed,
                        peerConfirmed = doc.guardianConfirmed,
                        isTrusted = trustedNow
                    )
                }

                if (doc.patientConfirmed && doc.guardianConfirmed && doc.status != "DECLINED") {
                    finalizeTrustedPatientPairing(decodedUi)
                }
            } else if (doc.senderUid == uid) {
                val currentSas = _activeSasVerification.value
                if (currentSas?.pairingId == doc.id) {
                    if (doc.status == "DECLINED") {
                        _activeSasVerification.value = null
                        pendingOutgoingJoinProfiles.remove(doc.id)
                        showBanner("${currentSas.peerName} declined the pairing request.")
                    } else {
                        val trustedNow = doc.patientConfirmed && doc.guardianConfirmed
                        _activeSasVerification.value = currentSas.copy(
                            localConfirmed = doc.guardianConfirmed,
                            peerConfirmed = doc.patientConfirmed,
                            isTrusted = trustedNow
                        )
                    }
                }
                if (doc.patientConfirmed && doc.guardianConfirmed && doc.status != "DECLINED") {
                    finalizeTrustedGuardianPairing(doc)
                }
            }
        }
        _incomingPairRequests.value = incomingList
    }

    fun connectAsGuardianOfScannedPatient(decoded: DecodedJoinProfile, relationship: String) {
        viewModelScope.launch {
            val uid = _firebaseUserUid.value
            if (!relayRepository.isConfigured || uid.isNullOrBlank()) {
                showBanner("Sign in with Google first to send a pairing request.")
                return@launch
            }
            val patientPub = decoded.publicKey
            if (patientPub.isNullOrBlank()) {
                showBanner("This QR code is missing an encryption public key.")
                return@launch
            }

            _isSendingPairRequest.value = true
            try {
                val patientUid = decoded.ownerUid?.ifBlank { null }
                    ?: relayRepository.lookupProfileDirectory(decoded.profileId).getOrNull()?.ownerUid
                if (patientUid.isNullOrBlank()) {
                    showBanner("Could not reach ${decoded.name ?: "this patient"} yet. Ask them to sign in once on CareDose.")
                    return@launch
                }

                val myProfile = repository.getMyProfile()
                val myProfileId = myProfile?.profileId?.ifBlank { null }
                    ?: prefsStore.getOrCreateProfileUuid()
                val guardianName = myProfile?.name?.ifBlank { null } ?: "Guardian"
                val rel = relationship.ifBlank { myProfile?.relationship ?: "Caregiver" }
                val pairingId = "pair_${UUID.randomUUID().toString().replace("-", "").take(16)}"

                val myPub = _devicePubKey.value
                val myPriv = _devicePrivKey.value
                val packet = withContext(Dispatchers.Default) {
                    val sharedKey = CryptoEngine.deriveSharedSecret(
                        CryptoEngine.importPrivateKey(myPriv),
                        CryptoEngine.importPublicKey(patientPub)
                    )
                    val metaJson = RelayPayloadCodec.encodePairMeta(
                        RelayPayloadCodec.EncryptedPairMeta(
                            guardianName = guardianName,
                            guardianPhone = myProfile?.phone,
                            guardianRelationship = rel,
                            guardianProfileId = myProfileId
                        )
                    )
                    CryptoEngine.encryptPayload(sharedKey, metaJson)
                }
                val iv = packet.ivBase64
                val cipher = packet.cipherBase64

                val res = relayRepository.sendPairRequest(
                    pairingId = pairingId,
                    recipientUid = patientUid,
                    targetProfileId = decoded.profileId.ifBlank { "profile_patient" },
                    guardianPublicKey = myPub,
                    ivBase64 = iv,
                    cipherBase64 = cipher
                )
                if (res.isFailure) {
                    showBanner("Could not send pairing request: ${res.exceptionOrNull()?.localizedMessage ?: "Network error"}")
                    return@launch
                }

                pendingOutgoingJoinProfiles[pairingId] = decoded to rel
                val sasCode = CryptoEngine.get6DigitVerificationCode(myPub, patientPub)
                _scannedJoinProfile.value = null
                _activeSasVerification.value = ActiveSasVerificationUi(
                    pairingId = pairingId,
                    localRole = UserRole.GUARDIAN,
                    peerName = decoded.name?.ifBlank { null } ?: "Patient",
                    peerPhone = decoded.phone,
                    peerRelationship = rel,
                    peerUid = patientUid,
                    peerProfileId = decoded.profileId,
                    peerPublicKey = patientPub,
                    sasCode = sasCode,
                    localConfirmed = false,
                    peerConfirmed = false,
                    isTrusted = false
                )
            } finally {
                _isSendingPairRequest.value = false
            }
        }
    }

    fun acceptIncomingPairRequest(req: IncomingPairRequestUi) {
        _activeSasVerification.value = ActiveSasVerificationUi(
            pairingId = req.pairingId,
            localRole = UserRole.PATIENT,
            peerName = req.guardianName,
            peerPhone = req.guardianPhone,
            peerRelationship = req.guardianRelationship,
            peerUid = req.senderUid,
            peerProfileId = req.guardianProfileId,
            peerPublicKey = req.guardianPublicKey,
            sasCode = req.sasCode,
            localConfirmed = req.patientConfirmed,
            peerConfirmed = req.guardianConfirmed,
            isTrusted = req.patientConfirmed && req.guardianConfirmed
        )
    }

    fun declineIncomingPairRequest(req: IncomingPairRequestUi) {
        viewModelScope.launch {
            relayRepository.declinePairRequest(req.pairingId)
            _incomingPairRequests.value = _incomingPairRequests.value.filterNot { it.pairingId == req.pairingId }
            if (_activeSasVerification.value?.pairingId == req.pairingId) {
                _activeSasVerification.value = null
            }
            showBanner("Declined pairing request from ${req.guardianName}.")
        }
    }

    fun confirmActiveSasVerification() {
        val current = _activeSasVerification.value ?: return
        viewModelScope.launch {
            val res = if (current.localRole == UserRole.PATIENT) {
                relayRepository.confirmPairRequestAsPatient(current.pairingId, current.peerConfirmed)
            } else {
                relayRepository.confirmPairRequestAsGuardian(current.pairingId, current.peerConfirmed)
            }
            if (res.isSuccess) {
                _activeSasVerification.value = current.copy(
                    localConfirmed = true,
                    isTrusted = current.peerConfirmed
                )
            } else {
                showBanner("Could not confirm pairing code right now.")
            }
        }
    }

    fun dismissActiveSasVerification() {
        _activeSasVerification.value = null
    }

    private suspend fun finalizeTrustedPatientPairing(req: IncomingPairRequestUi) {
        val existing = repository.getPairing(req.pairingId)
        if (existing != null && existing.status == PairingStatus.PAIRED && !existing.sharedSecretBase64.isNullOrBlank()) {
            return
        }
        val myUid = _firebaseUserUid.value ?: return
        val myPriv = _devicePrivKey.value
        val myPub = _devicePubKey.value
        if (myPriv.isBlank() || myPub.isBlank()) return

        val sharedSecretB64 = withContext(Dispatchers.Default) {
            CryptoEngine.deriveSharedSecretBase64(myPriv, req.guardianPublicKey)
        }

        relayRepository.ensureTrustedPairingChannel(
            pairingId = req.pairingId,
            patientUid = myUid,
            guardianUid = req.senderUid,
            patientPublicKey = myPub,
            guardianPublicKey = req.guardianPublicKey
        )

        val now = System.currentTimeMillis()
        repository.upsertPairing(
            PairingLink(
                pairingId = req.pairingId,
                peerRole = UserRole.GUARDIAN,
                peerName = req.guardianName,
                peerPhone = req.guardianPhone,
                peerRelationship = req.guardianRelationship,
                peerProfileId = req.guardianProfileId,
                peerUid = req.senderUid,
                peerPublicKey = req.guardianPublicKey,
                sharedSecretBase64 = sharedSecretB64,
                status = PairingStatus.PAIRED,
                linkedPatientId = uiState.value.activePatient?.id,
                sasCode = req.sasCode,
                createdAt = now,
                updatedAt = now
            )
        )
        repository.upsertGuardian(
            GuardianProfile(
                id = "guardian_e2ee_${req.pairingId}",
                name = req.guardianName,
                phone = req.guardianPhone,
                relationship = req.guardianRelationship,
                pairingPublicKey = req.guardianPublicKey,
                sharedSecret = sharedSecretB64,
                connectionType = ConnectionType.REMOTE,
                pairingStatus = PairingStatus.PAIRED,
                pairedAt = now
            )
        )
        alertManager.checkLocalTransportAvailability(repository.getAllGuardians())
        flushQueuedAlertsAndSync()
        showBanner("Trusted pairing established with ${req.guardianName}!")
    }

    private suspend fun finalizeTrustedGuardianPairing(doc: PairRequestDoc) {
        val existing = repository.getPairing(doc.id)
        if (existing != null && existing.status == PairingStatus.PAIRED && !existing.sharedSecretBase64.isNullOrBlank()) {
            return
        }
        val myUid = _firebaseUserUid.value ?: return
        val myPriv = _devicePrivKey.value
        val myPub = _devicePubKey.value
        if (myPriv.isBlank() || myPub.isBlank()) return

        val pendingPair = pendingOutgoingJoinProfiles[doc.id]
        val decodedPatient = pendingPair?.first
        val rel = pendingPair?.second ?: "Caregiver"
        val patientPub = decodedPatient?.publicKey ?: _activeSasVerification.value?.peerPublicKey ?: return
        val patientName = decodedPatient?.name?.ifBlank { null } ?: _activeSasVerification.value?.peerName ?: "Patient"
        val patientPhone = decodedPatient?.phone ?: _activeSasVerification.value?.peerPhone

        val sharedSecretB64 = withContext(Dispatchers.Default) {
            CryptoEngine.deriveSharedSecretBase64(myPriv, patientPub)
        }
        val sas = CryptoEngine.get6DigitVerificationCode(myPub, patientPub)

        relayRepository.ensureTrustedPairingChannel(
            pairingId = doc.id,
            patientUid = doc.recipientUid,
            guardianUid = myUid,
            patientPublicKey = patientPub,
            guardianPublicKey = myPub
        )

        val now = System.currentTimeMillis()
        val linkedPatientId = "patient_paired_${doc.targetProfileId.ifBlank { doc.id }}"
        repository.upsertPatient(
            PatientProfile(
                id = linkedPatientId,
                name = patientName,
                dob = decodedPatient?.age?.let { "Age $it" },
                age = decodedPatient?.age,
                phone = patientPhone,
                condition = decodedPatient?.condition,
                disabilities = decodedPatient?.disabilities.orEmpty(),
                disabilityOther = decodedPatient?.disabilityOther,
                lastQualifyingCheckIn = now,
                createdAt = now,
                isDemo = false
            )
        )
        _selectedPatientId.value = linkedPatientId

        decodedPatient?.medicines?.forEachIndexed { idx, sharedMed ->
            repository.upsertMedicine(
                Medicine(
                    id = "med_paired_${doc.id}_$idx",
                    patientId = linkedPatientId,
                    name = sharedMed.name,
                    dosage = sharedMed.dosage,
                    instructions = sharedMed.instructions,
                    scheduledTimes = sharedMed.scheduledTimes.ifEmpty { listOf("08:00") },
                    pillColor = sharedMed.pillColor
                )
            )
        }

        repository.upsertPairing(
            PairingLink(
                pairingId = doc.id,
                peerRole = UserRole.PATIENT,
                peerName = patientName,
                peerPhone = patientPhone,
                peerRelationship = rel,
                peerProfileId = doc.targetProfileId,
                peerUid = doc.recipientUid,
                peerPublicKey = patientPub,
                sharedSecretBase64 = sharedSecretB64,
                status = PairingStatus.PAIRED,
                linkedPatientId = linkedPatientId,
                sasCode = sas,
                createdAt = now,
                updatedAt = now
            )
        )
        pendingOutgoingJoinProfiles.remove(doc.id)
        showBanner("Trusted pairing complete! You are now Guardian of $patientName.")
    }

    fun revokeOrLeavePairing(pairingId: String) {
        viewModelScope.launch {
            channelListenerJobs.remove(pairingId)?.cancel()
            val pairing = repository.getPairing(pairingId)
            if (pairing != null) {
                if (relayRepository.isConfigured && _firebaseUserUid.value != null) {
                    relayRepository.revokePairingChannel(pairingId)
                }
                repository.upsertPairing(
                    pairing.copy(
                        sharedSecretBase64 = null,
                        status = PairingStatus.REVOKED,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                if (pairing.peerRole == UserRole.GUARDIAN) {
                    repository.deleteGuardian("guardian_e2ee_$pairingId")
                    alertManager.checkLocalTransportAvailability(repository.getAllGuardians())
                    showBanner("Revoked guardian access for ${pairing.peerName}. Encryption key deleted.")
                } else {
                    pairing.linkedPatientId?.let { pid ->
                        AlertLifecycle.archiveAlertsForPatient(repository, pid, "GUARDIAN_LEFT")
                    }
                    showBanner("Left ${pairing.peerName}'s care circle. Encryption key deleted.")
                }
            }
        }
    }

    private suspend fun handleRemoteRevocation(pairingId: String) {
        channelListenerJobs.remove(pairingId)?.cancel()
        val pairing = repository.getPairing(pairingId) ?: return
        if (pairing.status == PairingStatus.REVOKED && pairing.sharedSecretBase64 == null) return

        repository.upsertPairing(
            pairing.copy(
                sharedSecretBase64 = null,
                status = PairingStatus.REVOKED,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (pairing.peerRole == UserRole.GUARDIAN) {
            repository.deleteGuardian("guardian_e2ee_$pairingId")
            alertManager.checkLocalTransportAvailability(repository.getAllGuardians())
        }
        showBanner("Pairing with ${pairing.peerName} was revoked. Keys cleared.")
    }

    fun flushQueuedAlertsAndSync() {
        viewModelScope.launch {
            val uid = _firebaseUserUid.value ?: return@launch
            if (!relayRepository.isConfigured || !_isNetworkOnline.value) return@launch

            val pairings = repository.getAllPairings().filter {
                it.status == PairingStatus.PAIRED &&
                    !it.sharedSecretBase64.isNullOrBlank() &&
                    it.peerRole == UserRole.GUARDIAN
            }
            if (pairings.isEmpty()) return@launch

            val queuedAlerts = repository.getAllAlerts().filter {
                it.archivedAt == null && !it.isDemo && it.status == AlertDeliveryStatus.QUEUED
            }
            if (queuedAlerts.isEmpty()) return@launch

            val patientsById = repository.getAllPatients().associateBy { it.id }
            val dosesById = repository.getAllDoses().associateBy { it.id }
            val medsById = repository.getAllMedicines().associateBy { it.id }

            for (alert in queuedAlerts) {
                val patient = patientsById[alert.patientId]
                val dose = alert.doseEventId?.let { dosesById[it] }
                val med = dose?.let { medsById[it.medicineId] }
                val packet = RelayPayloadCodec.DecryptedRelayEnvelope.AlertPacket(
                    alertId = alert.id,
                    patientId = alert.patientId,
                    patientName = patient?.name ?: uiState.value.myProfile?.name ?: "Patient",
                    patientPhone = patient?.phone ?: uiState.value.myProfile?.phone,
                    medicineName = med?.name,
                    dosage = med?.dosage,
                    scheduledTimeText = dose?.let { IndiaTime.format12HourPadded(it.scheduledTime) },
                    alertType = alert.type,
                    doseEventId = alert.doseEventId,
                    details = alert.details,
                    timestamp = alert.timestamp
                )
                val packetJson = RelayPayloadCodec.encodeAlertPacket(packet)

                for (pairing in pairings) {
                    val secretB64 = pairing.sharedSecretBase64 ?: continue
                    val encrypted = withContext(Dispatchers.Default) {
                        val key = CryptoEngine.importSecretKey(secretB64)
                        CryptoEngine.encryptPayload(key, packetJson)
                    }
                    val members = listOf(uid, pairing.peerUid)
                    relayRepository.sendEncryptedMessage(
                        pairingId = pairing.pairingId,
                        messageId = "alert_${alert.id}",
                        memberUids = members,
                        ivBase64 = encrypted.ivBase64,
                        cipherBase64 = encrypted.cipherBase64
                    )
                }
            }
        }
    }

    private suspend fun handleChannelMessages(
        pairingId: String,
        uid: String,
        messages: List<com.example.data.remote.RelayMessageDoc>
    ) {
        val pairing = repository.getPairing(pairingId) ?: return
        if (pairing.status != PairingStatus.PAIRED) return
        val secretB64 = pairing.sharedSecretBase64 ?: return
        val aesKey = runCatching { CryptoEngine.importSecretKey(secretB64) }.getOrNull() ?: return
        val myName = uiState.value.myProfile?.name?.ifBlank { null } ?: "Guardian"

        for (msg in messages) {
            if (msg.senderUid == uid) continue
            val plaintext = runCatching {
                CryptoEngine.decryptPayload(aesKey, msg.iv, msg.ciphertext)
            }.getOrNull() ?: continue

            when (val env = RelayPayloadCodec.decodeEnvelope(plaintext)) {
                is RelayPayloadCodec.DecryptedRelayEnvelope.AlertPacket -> {
                    val newlyInserted = alertManager.onRemoteAlertReceived(
                        repository = repository,
                        alertId = env.alertId,
                        patientId = pairing.linkedPatientId ?: env.patientId,
                        patientName = env.patientName,
                        patientPhone = env.patientPhone,
                        type = env.alertType,
                        details = env.details,
                        doseEventId = env.doseEventId,
                        timestamp = env.timestamp
                    )
                    if (newlyInserted) {
                        soundEngine.playAlertChime()
                        if (uiState.value.settings.vibrationEnabled) {
                            soundEngine.vibrate()
                        }
                        showBanner("Alert from ${env.patientName}: ${env.medicineName ?: env.alertType.name}")
                    }
                    if (sentReceiptAlertIds.add("${pairingId}_${env.alertId}")) {
                        val receiptJson = RelayPayloadCodec.encodeReceiptPacket(
                            RelayPayloadCodec.DecryptedRelayEnvelope.ReceiptPacket(
                                alertId = env.alertId,
                                receivedAt = System.currentTimeMillis(),
                                guardianName = myName
                            )
                        )
                        val encrypted = withContext(Dispatchers.Default) {
                            CryptoEngine.encryptPayload(aesKey, receiptJson)
                        }
                        relayRepository.sendEncryptedMessage(
                            pairingId = pairingId,
                            messageId = "rcpt_${env.alertId}_${uid.take(8)}",
                            memberUids = listOf(uid, pairing.peerUid),
                            ivBase64 = encrypted.ivBase64,
                            cipherBase64 = encrypted.cipherBase64
                        )
                    }
                }
                is RelayPayloadCodec.DecryptedRelayEnvelope.ReceiptPacket -> {
                    alertManager.markAlertDeliveredOnReceipt(
                        repository = repository,
                        alertId = env.alertId,
                        guardianName = env.guardianName
                    )
                }
                is RelayPayloadCodec.DecryptedRelayEnvelope.AckPacket -> {
                    if (processedAckIds.add(msg.id)) {
                        if (env.doseEventId != null) {
                            alertManager.guardianConfirmDose(
                                repository = repository,
                                doseId = env.doseEventId,
                                guardianId = env.guardianId,
                                action = env.action,
                                alertId = env.alertId
                            )
                        } else {
                            alertManager.acknowledgeAlert(repository, env.alertId, env.guardianId)
                        }
                        soundEngine.playSuccessChime()
                        showBanner("${env.guardianName} responded: ${env.action.name}")
                    }
                }
                null -> Unit
            }
        }
    }

    private suspend fun sendEncryptedAckForAlert(
        alertId: String,
        doseEventId: String?,
        action: GuardianActionType,
        guardianId: String,
        guardianName: String
    ) {
        val uid = _firebaseUserUid.value ?: return
        val alert = repository.getAlert(alertId) ?: return
        val pairings = repository.getAllPairings().filter {
            it.status == PairingStatus.PAIRED &&
                !it.sharedSecretBase64.isNullOrBlank() &&
                (it.linkedPatientId == alert.patientId || it.peerRole == UserRole.PATIENT)
        }
        val ackJson = RelayPayloadCodec.encodeAckPacket(
            RelayPayloadCodec.DecryptedRelayEnvelope.AckPacket(
                alertId = alertId,
                doseEventId = doseEventId,
                action = action,
                guardianId = guardianId,
                guardianName = guardianName,
                ackAt = System.currentTimeMillis()
            )
        )
        for (pairing in pairings) {
            val secretB64 = pairing.sharedSecretBase64 ?: continue
            val encrypted = withContext(Dispatchers.Default) {
                val key = CryptoEngine.importSecretKey(secretB64)
                CryptoEngine.encryptPayload(key, ackJson)
            }
            relayRepository.sendEncryptedMessage(
                pairingId = pairing.pairingId,
                messageId = "ack_${alertId}_${action.name}",
                memberUids = listOf(uid, pairing.peerUid),
                ivBase64 = encrypted.ivBase64,
                cipherBase64 = encrypted.cipherBase64
            )
        }
    }

    // --- Caregiver Voice Assistant, Timed Reminders, Voice Notes & Permissions ---

    fun refreshPermissionHealth() {
        val health = PermissionHealthHelper.checkHealth(appContext)
        _permissionHealth.value = health
        _hasMicPermission.value = health.microphoneGranted
        _hasNotificationPermission.value = health.notificationsGranted
    }

    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
        if (inForeground) {
            soundEngine.refreshAvailableVoices()
            _isSpeechAvailable.value = voiceManager.isAvailable()
            refreshPermissionHealth()
            viewModelScope.launch {
                syncPromptsFromExternalAction()
                evaluateScheduledDoses()
            }
        } else {
            scheduledListenAfterTtsJob?.cancel()
            voiceManager.stopListening()
            voiceNoteRecorder.stopAll()
        }
    }

    suspend fun syncPromptsFromExternalAction() {
        _dueDosePrompt.value?.let { (dose, _) ->
            val freshDose = repository.getDose(dose.id)
            if (freshDose == null || freshDose.status == DoseStatus.CONFIRMED_YES || freshDose.status == DoseStatus.CONFIRMED_NO) {
                _dueDosePrompt.value = null
            }
        }
        _dueTimedReminderPrompt.value?.let { rem ->
            val freshRem = repository.getTimedReminder(rem.id)
            if (freshRem == null || (freshRem.status != TimedReminderStatus.PENDING && freshRem.status != TimedReminderStatus.SNOOZED)) {
                _dueTimedReminderPrompt.value = null
            }
        }
    }

    fun setHasMicPermission(granted: Boolean) {
        _hasMicPermission.value = granted
        refreshPermissionHealth()
    }

    fun updateNotificationPermissionState(granted: Boolean, markedDenied: Boolean = false) {
        _hasNotificationPermission.value = granted
        _notificationPermissionDenied.value = !granted && markedDenied
        refreshPermissionHealth()
    }

    fun dismissNotificationRationale() {
        _showNotificationRationaleDialog.value = false
    }

    fun requestNotificationRationaleFromSettings() {
        _showNotificationRationaleDialog.value = true
    }

    fun dismissEarlyReminderBanner() {
        _activeEarlyReminder.value = null
    }

    fun cancelAddMedicineVoiceFlow() {
        cancelVoiceSession()
    }

    fun openDoseFromNotification(
        doseId: String?,
        isTimedReminder: Boolean = false,
        timedReminderId: String? = null
    ) {
        viewModelScope.launch {
            if (isTimedReminder && !timedReminderId.isNullOrBlank()) {
                val reminder = repository.getTimedReminder(timedReminderId) ?: return@launch
                if (reminder.status == TimedReminderStatus.PENDING || reminder.status == TimedReminderStatus.SNOOZED) {
                    _dueTimedReminderPrompt.value = reminder
                    val settings = uiState.value.settings
                    val medVoice = reminder.medicineId?.let { repository.getMedicine(it)?.voiceNotePath }
                    playReminderAudioWithFallback(
                        voiceNotePath = reminder.voiceNotePath ?: medVoice,
                        fallbackSpeech = "Reminder to take ${reminder.medicineName} ${reminder.dosage}".trim(),
                        settings = settings
                    )
                }
                return@launch
            }
            if (doseId.isNullOrBlank()) return@launch
            val dose = repository.getAllDoses().firstOrNull { it.id == doseId } ?: return@launch
            val med = repository.getMedicine(dose.medicineId) ?: return@launch
            _activeEarlyReminder.value = null
            triggerDueDosePrompt(dose, med)
        }
    }

    fun saveTimedReminder(
        medicineName: String,
        dosage: String,
        triggerAtMs: Long,
        voiceNotePath: String? = null,
        medicineId: String? = null
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val patientId = uiState.value.activePatient?.id ?: "patient_default"
            val matchedMed = if (medicineId != null) {
                repository.getMedicine(medicineId)
            } else {
                repository.getAllMedicines().firstOrNull {
                    it.isActive && it.name.equals(medicineName.trim(), ignoreCase = true)
                }
            }
            val reminder = TimedReminder(
                id = "timed_${now}_${(100..999).random()}",
                patientId = patientId,
                medicineId = matchedMed?.id ?: medicineId,
                medicineName = medicineName.trim(),
                dosage = dosage.trim().ifBlank { matchedMed?.dosage.orEmpty() },
                triggerAtMs = triggerAtMs,
                status = TimedReminderStatus.PENDING,
                voiceNotePath = voiceNotePath ?: matchedMed?.voiceNotePath,
                createdAt = now
            )
            repository.upsertTimedReminder(reminder)
            ReminderAlarmScheduler.scheduleTimedReminderAlarm(appContext, reminder, now)
            val timeStr = CaregiverAssistantEngine.formatShortTime(reminder.triggerAtMs)
            showBanner("One-time reminder set for ${reminder.medicineName} at $timeStr.")
        }
    }

    fun confirmTimedReminder(reminder: TimedReminder, taken: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val settings = uiState.value.settings
            ReminderAlarmScheduler.cancelTimedReminderAlarm(appContext, reminder.id)
            val updated = reminder.copy(
                status = if (taken) TimedReminderStatus.TAKEN else TimedReminderStatus.NOT_TAKEN
            )
            repository.upsertTimedReminder(updated)
            if (taken) {
                reminder.medicineId?.let { medId ->
                    repository.getMedicine(medId)?.let { med ->
                        if (med.totalStock > 0) {
                            repository.upsertMedicine(med.copy(totalStock = (med.totalStock - 1).coerceAtLeast(0)))
                        }
                    }
                }
                EscalationWatchdog.recordQualifyingCheckIn(repository, reminder.patientId, now)
                soundEngine.playSuccessChime()
                showBanner("Marked ${reminder.medicineName} reminder as taken.")
            } else {
                soundEngine.playAlertChime()
                showBanner("Marked ${reminder.medicineName} reminder as not taken.")
            }
            if (_dueTimedReminderPrompt.value?.id == reminder.id) {
                _dueTimedReminderPrompt.value = null
            }
            val reply = if (taken) {
                "Okay, marked ${reminder.medicineName} as taken."
            } else {
                "Okay, noted that you have not taken ${reminder.medicineName} yet."
            }
            soundEngine.speak(
                text = reply,
                enabled = settings.ttsEnabled,
                speechLangCode = settings.language.speechLangCode,
                rate = settings.ttsRate
            )
        }
    }

    fun snoozeTimedReminder(reminder: TimedReminder) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val snoozed = reminder.copy(
                status = TimedReminderStatus.PENDING,
                triggerAtMs = now + 5L * 60_000L
            )
            repository.upsertTimedReminder(snoozed)
            ReminderAlarmScheduler.scheduleTimedReminderAlarm(appContext, snoozed, now)
            promptedTimedReminderIds.remove(reminder.id)
            if (_dueTimedReminderPrompt.value?.id == reminder.id) {
                _dueTimedReminderPrompt.value = null
            }
            showBanner("Reminder snoozed for 5 minutes.")
        }
    }

    fun dismissTimedReminderPrompt() {
        _dueTimedReminderPrompt.value = null
    }

    fun deleteTimedReminder(reminderId: String) {
        viewModelScope.launch {
            ReminderAlarmScheduler.cancelTimedReminderAlarm(appContext, reminderId)
            repository.deleteTimedReminder(reminderId)
            if (_dueTimedReminderPrompt.value?.id == reminderId) {
                _dueTimedReminderPrompt.value = null
            }
            showBanner("One-time reminder deleted.")
        }
    }

    fun replayTimedReminderAudio(reminder: TimedReminder) {
        val settings = uiState.value.settings
        val medVoice = reminder.medicineId?.let { id ->
            uiState.value.allMedicines.firstOrNull { it.id == id }?.voiceNotePath
        }
        playReminderAudioWithFallback(
            voiceNotePath = reminder.voiceNotePath ?: medVoice,
            fallbackSpeech = "Reminder to take ${reminder.medicineName} ${reminder.dosage}".trim(),
            settings = settings
        )
    }

    // --- Private Voice Note Recorder Controls ---

    fun startVoiceNoteRecording(medKey: String = "med"): File? {
        scheduledListenAfterTtsJob?.cancel()
        voiceManager.stopListening()
        soundEngine.stopSpeechAndAudio()
        return voiceNoteRecorder.startRecording(medKey)
    }

    fun stopVoiceNoteRecording(): String? {
        val path = voiceNoteRecorder.stopRecording()
        if (!path.isNullOrBlank() && _voiceSession.value.isOpen && _voiceSession.value.addKind == VoiceAddKind.MEDICINE) {
            val cur = _voiceSession.value
            val updatedDraft = cur.medicineDraft.copy(voiceNotePath = path)
            _voiceSession.value = cur.copy(medicineDraft = updatedDraft)
            if (_showMedicineModal.value) {
                _voicePrefillMedicine.value = updatedDraft
            }
        }
        return path
    }

    fun playVoiceNotePreview(path: String?) {
        scheduledListenAfterTtsJob?.cancel()
        voiceManager.stopListening()
        soundEngine.stopSpeechAndAudio()
        voiceNoteRecorder.playFile(
            path = path,
            useAlarmStream = false,
            onFallbackNeeded = { reason -> showBanner(reason) }
        )
    }

    fun stopVoiceNoteAudio() {
        voiceNoteRecorder.stopAll()
    }

    fun deleteVoiceNoteFile(path: String?) {
        voiceNoteRecorder.deleteVoiceNote(path)
        if (_voiceSession.value.isOpen && _voiceSession.value.medicineDraft.voiceNotePath == path) {
            val cur = _voiceSession.value
            val updatedDraft = cur.medicineDraft.copy(voiceNotePath = null)
            _voiceSession.value = cur.copy(medicineDraft = updatedDraft)
            if (_showMedicineModal.value) {
                _voicePrefillMedicine.value = updatedDraft
            }
        }
    }

    fun toggleAssistantPaused() {
        _isAssistantPaused.value = !_isAssistantPaused.value
        if (_isAssistantPaused.value) {
            scheduledListenAfterTtsJob?.cancel()
            voiceManager.stopListening()
        }
    }

    // --- Tap-to-Talk Voice Assistant Session ---

    fun openVoiceAssistantModal() {
        scheduledListenAfterTtsJob?.cancel()
        soundEngine.stopSpeechAndAudio()
        voiceNoteRecorder.stopAll()
        voiceManager.reset()
        _isSpeechAvailable.value = voiceManager.isAvailable()

        if (!_isSpeechAvailable.value) {
            _voiceSession.value = VoiceSessionUiState(
                isOpen = true,
                phase = VoiceModalPhase.ERROR,
                errorText = "Speech recognition is unavailable on this device. Type your command below (e.g. 'add BP medicine' or 'add Metformin 500 mg at 8 PM')."
            )
            return
        }
        if (!_hasMicPermission.value) {
            _voiceSession.value = VoiceSessionUiState(
                isOpen = true,
                phase = VoiceModalPhase.ERROR,
                errorText = "Microphone permission is required to listen, or type your command below."
            )
            return
        }

        _voiceSession.value = VoiceSessionUiState(
            isOpen = true,
            phase = VoiceModalPhase.LISTENING,
            replyText = "Listening... speak clearly in English or Hindi."
        )
        startVoiceSessionListenInternal(fromVoiceModal = true, fromTestButton = false)
    }

    fun onSystemSpeechFallbackFailed(message: String) {
        voiceManager.stopListening()
        val cur = _voiceSession.value
        if (cur.isOpen) {
            _voiceSession.value = cur.copy(
                phase = VoiceModalPhase.ERROR,
                errorText = message
            )
        } else {
            showBanner(message)
        }
    }

    fun retryVoiceSessionListen() {
        if (!_voiceSession.value.isOpen) {
            openVoiceAssistantModal()
            return
        }
        _isSpeechAvailable.value = voiceManager.isAvailable()
        if (!_isSpeechAvailable.value) {
            _voiceSession.value = _voiceSession.value.copy(
                phase = VoiceModalPhase.ERROR,
                errorText = "Speech recognition is unavailable on this device. Type your command below."
            )
            return
        }
        if (!_hasMicPermission.value) {
            _voiceSession.value = _voiceSession.value.copy(
                phase = VoiceModalPhase.ERROR,
                errorText = "Microphone permission is required. Tap Allow Mic or type your command below."
            )
            return
        }
        voiceManager.clearErrorAndIdle()
        val cur = _voiceSession.value
        _voiceSession.value = cur.copy(
            phase = VoiceModalPhase.LISTENING,
            errorText = ""
        )
        startVoiceSessionListenInternal(fromVoiceModal = true, fromTestButton = false)
    }

    fun cancelVoiceSession() {
        scheduledListenAfterTtsJob?.cancel()
        voiceManager.reset()
        soundEngine.stopSpeechAndAudio()
        voiceNoteRecorder.stopAll()
        pendingDisambiguation = null
        _pendingDisambiguationOptions.value = emptyList()
        _addMedicineVoiceDraft.value = AddMedicineVoiceDraft()
        _voiceSession.value = VoiceSessionUiState(isOpen = false)
    }

    fun confirmAndSaveVoiceSession() {
        val cur = _voiceSession.value
        if (!cur.isOpen) return
        when (cur.addKind) {
            VoiceAddKind.MEDICINE -> {
                val d = cur.medicineDraft
                if (d.name.isBlank() || d.dosage.isBlank() || d.timeHHmm.isBlank()) {
                    _voiceSession.value = cur.copy(
                        phase = VoiceModalPhase.ERROR,
                        errorText = "Missing medicine details. Please fill or speak all required fields."
                    )
                    return
                }
                val newMed = Medicine(
                    id = "med_voice_${System.currentTimeMillis()}",
                    patientId = uiState.value.activePatient?.id ?: "patient_default",
                    name = d.name.trim(),
                    dosage = d.dosage.trim(),
                    scheduledTimes = listOf(d.timeHHmm),
                    startDate = IndiaTime.dateKey(),
                    pillColor = d.pillColor?.ifBlank { null } ?: "Red",
                    voiceNotePath = d.voiceNotePath,
                    reminderMinutesBefore = 30
                )
                saveMedicine(newMed, triggerImmediatePrompt = false)
                cancelVoiceSession()
            }
            VoiceAddKind.PATIENT -> {
                val d = cur.patientDraft
                if (d.name.isBlank()) {
                    _voiceSession.value = cur.copy(
                        phase = VoiceModalPhase.ERROR,
                        errorText = "Patient name is required."
                    )
                    return
                }
                val now = System.currentTimeMillis()
                val newPatient = PatientProfile(
                    id = "patient_voice_$now",
                    name = d.name,
                    dob = d.ageText.ifBlank { null },
                    age = d.ageText.toIntOrNull(),
                    phone = d.phone.ifBlank { null },
                    condition = d.condition.ifBlank { null },
                    preferredLanguage = uiState.value.settings.language.code,
                    lastQualifyingCheckIn = now,
                    createdAt = now
                )
                savePatient(newPatient)
                cancelVoiceSession()
            }
            VoiceAddKind.GUARDIAN -> {
                val d = cur.guardianDraft
                if (d.name.isBlank()) {
                    _voiceSession.value = cur.copy(
                        phase = VoiceModalPhase.ERROR,
                        errorText = "Guardian name is required."
                    )
                    return
                }
                saveGuardian(
                    name = d.name,
                    phone = d.phone,
                    relationship = d.relationship.ifBlank { "Caregiver" },
                    connectionType = d.connectionType
                )
                cancelVoiceSession()
            }
            VoiceAddKind.TIMED_REMINDER -> {
                val d = cur.timedReminderDraft
                if (d.medicineName.isBlank() || d.triggerAtMs <= 0L) {
                    _voiceSession.value = cur.copy(
                        phase = VoiceModalPhase.ERROR,
                        errorText = "Missing medicine name or reminder time."
                    )
                    return
                }
                saveTimedReminder(
                    medicineName = d.medicineName,
                    dosage = d.dosage,
                    triggerAtMs = d.triggerAtMs
                )
                cancelVoiceSession()
            }
            VoiceAddKind.NONE -> cancelVoiceSession()
        }
    }

    private fun startVoiceSessionListenInternal(fromVoiceModal: Boolean, fromTestButton: Boolean) {
        val settings = uiState.value.settings
        scheduledListenAfterTtsJob?.cancel()
        scheduledListenAfterTtsJob = viewModelScope.launch {
            if (soundEngine.isCurrentlySpeaking()) {
                soundEngine.awaitSpeechFinished(maxWaitMs = 5500L)
            } else {
                delay(120L)
            }
            soundEngine.stopSpeechAndAudio()
            voiceNoteRecorder.stopAll()
            if (!_isAppInForeground.value) return@launch
            if (fromVoiceModal && !_voiceSession.value.isOpen) return@launch

            if (!voiceManager.isInlineRecognizerAvailable() && voiceManager.hasVoiceActivityFallback()) {
                lastFallbackFromTestButton = fromTestButton
                lastFallbackRequireWakeWord = false
                _systemSpeechFallbackRequests.tryEmit(fromTestButton)
                return@launch
            }

            voiceManager.startAssistantListening(
                speechLangCode = settings.language.speechLangCode,
                durationMs = VoiceCommandManager.COMMAND_TIMEOUT_MS,
                continuous = false,
                onTimeout = { handleVoiceCommandTimeout(fromTestButton = fromTestButton, fromVoiceModal = fromVoiceModal) },
                onError = { code, message ->
                    handleVoiceRecognizerError(
                        errorCode = code,
                        humanMessage = message,
                        fromTestButton = fromTestButton,
                        requireWakeWord = false,
                        allowActivityFallback = true,
                        fromVoiceModal = fromVoiceModal
                    )
                }
            ) { candidates ->
                if (fromVoiceModal && _voiceSession.value.isOpen) {
                    handleVoiceModalCandidates(candidates)
                } else {
                    handleAssistantCandidates(candidates, fromTestButton = fromTestButton, requireWakeWord = false)
                }
            }
        }
    }

    private fun handleVoiceCommandTimeout(fromTestButton: Boolean, fromVoiceModal: Boolean = false) {
        try {
            val settings = uiState.value.settings
            val assistantName = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
            val msg = "No speech heard within 10 seconds. Tap Retry to try again."
            val isReviewFormOpen = _voiceSession.value.phase == VoiceModalPhase.REVIEW_CONFIRM &&
                (_showMedicineModal.value || _showPatientModal.value || _showGuardianModal.value)
            if (fromVoiceModal && _voiceSession.value.isOpen && !isReviewFormOpen) {
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.ERROR,
                    errorText = msg
                )
            }
            if (fromTestButton) {
                _assistantTestHeard.value = "Timed out (no response within 10s)"
                _assistantTestReply.value = msg
            }
            if (fromTestButton) {
                showBanner(msg)
                runCatching {
                    soundEngine.speak(
                        text = msg,
                        enabled = settings.ttsEnabled,
                        speechLangCode = settings.language.speechLangCode,
                        rate = settings.caregiverVoiceRate,
                        voiceName = settings.caregiverVoiceName,
                        speakerLabel = assistantName
                    )
                }
            }
        } finally {
            voiceManager.stopListening()
        }
    }

    fun startManualAssistantListen(durationMs: Long = VoiceCommandManager.COMMAND_TIMEOUT_MS) {
        val state = uiState.value
        val settings = state.settings
        _isSpeechAvailable.value = voiceManager.isAvailable()
        if (!_isSpeechAvailable.value) {
            showBanner("Voice recognition is not supported on this device. Touch controls still work.")
            return
        }
        if (!_hasMicPermission.value) {
            showBanner("Microphone permission is needed for voice commands.")
            return
        }
        if (_isAssistantPaused.value) {
            _isAssistantPaused.value = false
        }
        scheduledListenAfterTtsJob?.cancel()
        soundEngine.stopSpeechAndAudio()
        voiceNoteRecorder.stopAll()
        listeningWindowEndsAtMs = System.currentTimeMillis() + durationMs

        if (!voiceManager.isInlineRecognizerAvailable() && voiceManager.hasVoiceActivityFallback()) {
            lastFallbackFromTestButton = false
            lastFallbackRequireWakeWord = false
            _systemSpeechFallbackRequests.tryEmit(false)
            return
        }

        voiceManager.startAssistantListening(
            speechLangCode = settings.language.speechLangCode,
            durationMs = durationMs,
            continuous = false,
            onTimeout = { handleVoiceCommandTimeout(fromTestButton = false) },
            onError = { code, message ->
                handleVoiceRecognizerError(
                    errorCode = code,
                    humanMessage = message,
                    fromTestButton = false,
                    requireWakeWord = false,
                    allowActivityFallback = true
                )
            }
        ) { candidates ->
            handleAssistantCandidates(candidates, fromTestButton = false, requireWakeWord = false)
        }
    }

    fun testAssistantOnce() {
        val state = uiState.value
        val settings = state.settings
        _isSpeechAvailable.value = voiceManager.isAvailable()
        if (!_isSpeechAvailable.value) {
            val msg = "Voice recognition is not supported on this device. YES/NO buttons and Add Medicine form still work."
            _assistantTestReply.value = msg
            showBanner(msg)
            return
        }
        if (!_hasMicPermission.value) {
            val msg = "Microphone permission is required to listen."
            _assistantTestReply.value = msg
            showBanner(msg)
            return
        }
        scheduledListenAfterTtsJob?.cancel()
        soundEngine.stopSpeechAndAudio()
        voiceNoteRecorder.stopAll()
        _assistantTestHeard.value = "Listening..."
        _assistantTestReply.value = ""

        if (!voiceManager.isInlineRecognizerAvailable() && voiceManager.hasVoiceActivityFallback()) {
            lastFallbackFromTestButton = true
            lastFallbackRequireWakeWord = false
            _systemSpeechFallbackRequests.tryEmit(true)
            return
        }

        voiceManager.startAssistantListening(
            speechLangCode = settings.language.speechLangCode,
            durationMs = VoiceCommandManager.COMMAND_TIMEOUT_MS,
            continuous = false,
            onTimeout = { handleVoiceCommandTimeout(fromTestButton = true) },
            onError = { code, message ->
                handleVoiceRecognizerError(
                    errorCode = code,
                    humanMessage = message,
                    fromTestButton = true,
                    requireWakeWord = false,
                    allowActivityFallback = true
                )
            }
        ) { candidates ->
            handleAssistantCandidates(candidates, fromTestButton = true, requireWakeWord = false)
        }
    }

    fun previewAssistantVoice() {
        val settings = uiState.value.settings
        val name = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
        val preview = when (settings.language) {
            SupportedLanguage.HI -> "नमस्ते, मैं $name बोल रहा हूँ। मैं आपकी दवाइयों में मदद करने के लिए तैयार हूँ।"
            else -> "$name here. I am ready to help you with your medicines."
        }
        soundEngine.speak(
            text = preview,
            enabled = true,
            speechLangCode = settings.language.speechLangCode,
            rate = settings.caregiverVoiceRate,
            voiceName = settings.caregiverVoiceName,
            speakerLabel = name
        )
    }

    fun handleSystemVoiceFallbackResults(candidates: List<String>, fromTestButton: Boolean) {
        if (candidates.isEmpty()) {
            handleVoiceCommandTimeout(
                fromTestButton = fromTestButton || lastFallbackFromTestButton,
                fromVoiceModal = _voiceSession.value.isOpen
            )
            return
        }
        if (_voiceSession.value.isOpen) {
            handleVoiceModalCandidates(candidates)
            return
        }
        val effectiveFromTest = fromTestButton || lastFallbackFromTestButton
        handleAssistantCandidates(
            candidates = candidates,
            fromTestButton = effectiveFromTest,
            requireWakeWord = false
        )
    }

    private fun handleVoiceRecognizerError(
        errorCode: Int,
        humanMessage: String,
        fromTestButton: Boolean,
        requireWakeWord: Boolean,
        allowActivityFallback: Boolean,
        fromVoiceModal: Boolean = _voiceSession.value.isOpen
    ) {
        val canTryDialogFallback = allowActivityFallback &&
            (errorCode == SpeechRecognizer.ERROR_CLIENT || errorCode == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) &&
            voiceManager.hasVoiceActivityFallback()
        if (canTryDialogFallback) {
            lastFallbackFromTestButton = fromTestButton
            lastFallbackRequireWakeWord = requireWakeWord
            _systemSpeechFallbackRequests.tryEmit(fromTestButton)
            return
        }
        val isReviewFormOpen = _voiceSession.value.phase == VoiceModalPhase.REVIEW_CONFIRM &&
            (_showMedicineModal.value || _showPatientModal.value || _showGuardianModal.value)
        if (fromVoiceModal && _voiceSession.value.isOpen && !isReviewFormOpen) {
            _voiceSession.value = _voiceSession.value.copy(
                phase = VoiceModalPhase.ERROR,
                errorText = humanMessage
            )
        }
        if (fromTestButton) {
            _assistantTestHeard.value = "Error"
            _assistantTestReply.value = humanMessage
        }
        soundEngine.showCaptionOnly(
            heardText = "",
            replyText = humanMessage,
            speakerLabel = CaregiverAssistantEngine.effectiveName(uiState.value.settings.caregiverName)
        )
        if (!fromVoiceModal) {
            showBanner(humanMessage)
        }
    }

    private fun scheduleAssistantListeningAfterTts(
        durationMs: Long = VoiceCommandManager.COMMAND_TIMEOUT_MS,
        requireWakeWord: Boolean = false,
        fromTestButton: Boolean = false,
        fromVoiceModal: Boolean = false
    ) {
        scheduledListenAfterTtsJob?.cancel()
        scheduledListenAfterTtsJob = viewModelScope.launch {
            soundEngine.awaitSpeechFinished(maxWaitMs = 5500L)
            soundEngine.stopSpeechAndAudio()
            voiceNoteRecorder.stopAll()
            if (!_isAppInForeground.value || !_hasMicPermission.value) return@launch
            if (fromVoiceModal && !_voiceSession.value.isOpen) return@launch
            val settings = uiState.value.settings
            if (!voiceManager.isInlineRecognizerAvailable()) {
                if (voiceManager.hasVoiceActivityFallback()) {
                    lastFallbackFromTestButton = fromTestButton
                    lastFallbackRequireWakeWord = requireWakeWord
                    _systemSpeechFallbackRequests.tryEmit(fromTestButton)
                }
                return@launch
            }
            if (fromVoiceModal) {
                _voiceSession.value = _voiceSession.value.copy(phase = VoiceModalPhase.LISTENING, errorText = "")
            }
            voiceManager.startAssistantListening(
                speechLangCode = settings.language.speechLangCode,
                durationMs = durationMs,
                continuous = false,
                onTimeout = { handleVoiceCommandTimeout(fromTestButton = fromTestButton, fromVoiceModal = fromVoiceModal) },
                onError = { code, message ->
                    handleVoiceRecognizerError(
                        errorCode = code,
                        humanMessage = message,
                        fromTestButton = fromTestButton,
                        requireWakeWord = requireWakeWord,
                        allowActivityFallback = true,
                        fromVoiceModal = fromVoiceModal
                    )
                }
            ) { candidates ->
                if (fromVoiceModal && _voiceSession.value.isOpen) {
                    handleVoiceModalCandidates(candidates)
                } else {
                    handleAssistantCandidates(
                        candidates = candidates,
                        fromTestButton = fromTestButton,
                        requireWakeWord = requireWakeWord
                    )
                }
            }
        }
    }

    private fun syncAssistantListeningState() {
        // Strict tap-to-talk: never run background or continuous listening loops automatically.
        if (!_isAppInForeground.value || (_isAssistantPaused.value && !_voiceSession.value.isOpen)) {
            scheduledListenAfterTtsJob?.cancel()
            voiceManager.stopListening()
        }
    }

    fun handleAssistantTranscript(
        rawText: String,
        fromTestButton: Boolean = false,
        requireWakeWord: Boolean = false
    ) {
        val cleaned = rawText.trim()
        if (cleaned.isBlank()) return
        if (_voiceSession.value.isOpen) {
            handleVoiceModalCandidates(listOf(cleaned))
        } else {
            handleAssistantCandidates(
                candidates = listOf(cleaned),
                fromTestButton = fromTestButton,
                requireWakeWord = requireWakeWord
            )
        }
    }

    private fun handleVoiceModalCandidates(candidates: List<String>) {
        val rawBest = candidates.firstOrNull { it.isNotBlank() }?.trim() ?: return
        val cur = _voiceSession.value
        val settings = uiState.value.settings
        val secPrefs = uiState.value.securityPrefs
        val lang = settings.language
        val assistantName = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
        val now = System.currentTimeMillis()

        if (CaregiverAssistantEngine.isCancelCommand(rawBest)) {
            cancelVoiceSession()
            showBanner("Voice command cancelled.")
            return
        }

        val processingEngineLabel = if (secPrefs.strictLocalNlpOnly) {
            "Local Offline NLP"
        } else {
            "Gemini NLP (App Check)"
        }
        _voiceSession.value = cur.copy(
            phase = VoiceModalPhase.PROCESSING,
            heardText = rawBest,
            errorText = "",
            nlpEngineLabel = processingEngineLabel,
            nlpErrorDetail = null
        )

        fun speakModalPrompt(text: String, listenAfter: Boolean = true) {
            soundEngine.speak(
                text = text,
                enabled = settings.ttsEnabled,
                speechLangCode = lang.speechLangCode,
                rate = settings.caregiverVoiceRate,
                voiceName = settings.caregiverVoiceName,
                heardText = rawBest,
                speakerLabel = assistantName
            )
            if (listenAfter && _hasMicPermission.value && voiceManager.isAvailable()) {
                scheduleAssistantListeningAfterTts(
                    durationMs = VoiceCommandManager.COMMAND_TIMEOUT_MS,
                    requireWakeWord = false,
                    fromTestButton = false,
                    fromVoiceModal = true
                )
            }
        }

        val isDraftComplete = when (cur.addKind) {
            VoiceAddKind.NONE -> false
            VoiceAddKind.MEDICINE -> cur.medicineDraft.name.isNotBlank() &&
                cur.medicineDraft.dosage.isNotBlank() &&
                cur.medicineDraft.timeHHmm.isNotBlank()
            VoiceAddKind.PATIENT -> cur.patientDraft.name.isNotBlank()
            VoiceAddKind.GUARDIAN -> cur.guardianDraft.name.isNotBlank()
            VoiceAddKind.TIMED_REMINDER -> cur.timedReminderDraft.medicineName.isNotBlank() &&
                cur.timedReminderDraft.triggerAtMs > 0L
        }
        val isReviewState = cur.addKind != VoiceAddKind.NONE &&
            (cur.phase == VoiceModalPhase.REVIEW_CONFIRM || isDraftComplete)
        val isPromptMissingState = cur.addKind != VoiceAddKind.NONE && !isReviewState

        // Fast-path exact confirmation / correction in review state without network wait
        if (isReviewState) {
            val correction = CaregiverAssistantEngine.parseFieldCorrection(rawBest)
            if (correction != null) {
                applyVoiceModalCorrection(cur, correction.field, correction.value, rawBest, now, ::speakModalPrompt)
                return
            }

            when (CaregiverAssistantEngine.parseSpokenYesNo(rawBest)) {
                true -> {
                    confirmAndSaveVoiceSession()
                    soundEngine.speak(
                        text = if (lang == SupportedLanguage.HI) "सेव हो गया।" else "Saved.",
                        enabled = settings.ttsEnabled,
                        speechLangCode = lang.speechLangCode,
                        rate = settings.caregiverVoiceRate,
                        voiceName = settings.caregiverVoiceName,
                        heardText = rawBest,
                        speakerLabel = assistantName
                    )
                    return
                }
                false -> {
                    cancelVoiceSession()
                    showBanner("Cancelled without saving.")
                    return
                }
                null -> Unit
            }
        }

        viewModelScope.launch {
            val nlp: NlpCommandResult = CareDoseNlpService.understandNaturalCommand(
                rawText = rawBest,
                activeFlow = cur.addKind,
                missingFieldPrompt = cur.missingFieldPrompt,
                language = lang,
                strictLocalOnly = secPrefs.strictLocalNlpOnly,
                redactPii = secPrefs.redactCloudNlpPii
            )
            val engineLabel = if (nlp.usedCloudGemini) "Gemini NLP (App Check)" else "Local Offline NLP"
            _voiceSession.value = _voiceSession.value.copy(
                nlpEngineLabel = engineLabel,
                nlpRedactedCount = nlp.redactedCount,
                nlpErrorDetail = nlp.errorDetail
            )
            if (nlp.redactedCount > 0) {
                prefsStore.appendSecurityAudit(
                    category = "NLP_PRIVACY",
                    message = "Redacted ${nlp.redactedCount} sensitive item(s) before Gemini NLP."
                )
            }

            if (isReviewState) {
                if (nlp.intent == NlpIntentKind.CORRECTION && !nlp.correctionField.isNullOrBlank() && !nlp.correctionValue.isNullOrBlank()) {
                    applyVoiceModalCorrection(_voiceSession.value, nlp.correctionField, nlp.correctionValue, rawBest, now, ::speakModalPrompt)
                    return@launch
                }
                if (nlp.intent == NlpIntentKind.CONFIRM_YES) {
                    confirmAndSaveVoiceSession()
                    soundEngine.speak(
                        text = if (lang == SupportedLanguage.HI) "सेव हो गया।" else "Saved.",
                        enabled = settings.ttsEnabled,
                        speechLangCode = lang.speechLangCode,
                        rate = settings.caregiverVoiceRate,
                        voiceName = settings.caregiverVoiceName,
                        heardText = rawBest,
                        speakerLabel = assistantName
                    )
                    return@launch
                }
                if (nlp.intent == NlpIntentKind.CONFIRM_NO || nlp.intent == NlpIntentKind.CANCEL) {
                    cancelVoiceSession()
                    showBanner("Cancelled without saving.")
                    return@launch
                }
                val isExplicitFreshAdd = nlp.intent in setOf(
                    NlpIntentKind.ADD_MEDICINE,
                    NlpIntentKind.ADD_PATIENT,
                    NlpIntentKind.ADD_GUARDIAN,
                    NlpIntentKind.TIMED_REMINDER
                )
                if (!isExplicitFreshAdd) {
                    val prompt = nlp.assistantReply?.ifBlank { null }
                        ?: "Please say yes to save, say what to change, or tap Save or Cancel."
                    _voiceSession.value = _voiceSession.value.copy(
                        phase = VoiceModalPhase.REVIEW_CONFIRM,
                        heardText = rawBest,
                        replyText = prompt
                    )
                    speakModalPrompt(prompt, true)
                    return@launch
                }
            }

            if (isPromptMissingState) {
                when (cur.addKind) {
                    VoiceAddKind.MEDICINE -> {
                        val enriched = cur.medicineDraft.copy(
                            name = cur.medicineDraft.name.ifBlank { nlp.medicineName.orEmpty() },
                            dosage = cur.medicineDraft.dosage.ifBlank { nlp.dosage.orEmpty() },
                            timeHHmm = cur.medicineDraft.timeHHmm.ifBlank { nlp.timeHHmm.orEmpty() },
                            pillColor = cur.medicineDraft.pillColor ?: nlp.pillColor
                        )
                        val alreadyAdvanced = enriched != cur.medicineDraft
                        advanceMedicineVoiceDraft(
                            enriched,
                            inputText = if (alreadyAdvanced) null else rawBest,
                            lang = lang,
                            assistantName = assistantName,
                            speakAndListen = ::speakModalPrompt
                        )
                        return@launch
                    }
                    VoiceAddKind.PATIENT -> {
                        val enriched = cur.patientDraft.copy(
                            name = cur.patientDraft.name.ifBlank { nlp.personName.orEmpty() },
                            ageText = cur.patientDraft.ageText.ifBlank { nlp.ageYears?.toString().orEmpty() },
                            phone = cur.patientDraft.phone.ifBlank { nlp.phone.orEmpty() },
                            condition = cur.patientDraft.condition.ifBlank { nlp.condition.orEmpty() }
                        )
                        val alreadyAdvanced = enriched != cur.patientDraft
                        advancePatientVoiceDraft(
                            enriched,
                            inputText = if (alreadyAdvanced) null else rawBest,
                            lang = lang,
                            assistantName = assistantName,
                            speakAndListen = ::speakModalPrompt
                        )
                        return@launch
                    }
                    VoiceAddKind.GUARDIAN -> {
                        val enriched = cur.guardianDraft.copy(
                            name = cur.guardianDraft.name.ifBlank { nlp.personName.orEmpty() },
                            relationship = nlp.relationship ?: cur.guardianDraft.relationship,
                            phone = cur.guardianDraft.phone.ifBlank { nlp.phone.orEmpty() }
                        )
                        val alreadyAdvanced = enriched.name.isNotBlank()
                        advanceGuardianVoiceDraft(
                            enriched,
                            inputText = if (alreadyAdvanced) null else rawBest,
                            lang = lang,
                            assistantName = assistantName,
                            speakAndListen = ::speakModalPrompt
                        )
                        return@launch
                    }
                    VoiceAddKind.TIMED_REMINDER -> {
                        val nlpTriggerMs = when {
                            nlp.delayMinutes != null -> now + nlp.delayMinutes * 60_000L
                            !nlp.timeHHmm.isNullOrBlank() -> EarlyReminderScheduler.computeScheduledTimeMs(
                                nlp.timeHHmm, now, scheduleNextIfPastToday = true
                            )
                            else -> null
                        }
                        val nlpLabel = when {
                            nlp.delayMinutes != null -> "in ${nlp.delayMinutes} min"
                            nlpTriggerMs != null -> "at ${CaregiverAssistantEngine.formatShortTime(nlpTriggerMs)}"
                            else -> ""
                        }
                        val enriched = cur.timedReminderDraft.copy(
                            medicineName = cur.timedReminderDraft.medicineName.ifBlank { nlp.medicineName.orEmpty() },
                            dosage = cur.timedReminderDraft.dosage.ifBlank { nlp.dosage.orEmpty() },
                            triggerAtMs = if (cur.timedReminderDraft.triggerAtMs > 0L) cur.timedReminderDraft.triggerAtMs else (nlpTriggerMs ?: 0L),
                            delayLabel = cur.timedReminderDraft.delayLabel.ifBlank { nlpLabel }
                        )
                        val alreadyAdvanced = enriched != cur.timedReminderDraft
                        advanceTimedReminderVoiceDraft(
                            enriched,
                            inputText = if (alreadyAdvanced) null else rawBest,
                            nowMs = now,
                            lang = lang,
                            assistantName = assistantName,
                            speakAndListen = ::speakModalPrompt
                        )
                        return@launch
                    }
                    VoiceAddKind.NONE -> Unit
                }
            }

            // Fresh intent classification combining Gemini NLP + deterministic local extraction
            val parsedLocal = CaregiverAssistantEngine.pickBestParsedUtterance(
                candidates = candidates,
                caregiverName = settings.caregiverName,
                hasPendingDisambiguation = false,
                hasPendingAddMedicine = false,
                requireWakeWord = false
            )?.second

            val resolvedIntent = when (nlp.intent) {
                NlpIntentKind.ADD_MEDICINE -> AssistantIntent.ADD_MEDICINE
                NlpIntentKind.ADD_PATIENT -> AssistantIntent.ADD_PATIENT
                NlpIntentKind.ADD_GUARDIAN -> AssistantIntent.ADD_GUARDIAN
                NlpIntentKind.TIMED_REMINDER -> AssistantIntent.TIMED_REMINDER
                NlpIntentKind.CONFIRM_TAKEN -> AssistantIntent.CONFIRM_TAKEN
                NlpIntentKind.DECLINE_NOT_TAKEN -> AssistantIntent.DECLINE_NOT_TAKEN
                NlpIntentKind.QUERY_NEXT_MEDICINE -> AssistantIntent.QUERY_NEXT_MEDICINE
                NlpIntentKind.QUERY_MISSED_TODAY -> AssistantIntent.QUERY_MISSED_TODAY
                NlpIntentKind.CHECK_IN_SAFE -> AssistantIntent.CHECK_IN_SAFE
                else -> parsedLocal?.intent ?: AssistantIntent.UNCLEAR
            }

            when (resolvedIntent) {
                AssistantIntent.ADD_MEDICINE -> {
                    val fields = CaregiverAssistantEngine.extractMedicineFieldsFromSentence(rawBest)
                    val initialDraft = AddMedicineVoiceDraft(
                        name = nlp.medicineName?.ifBlank { null } ?: fields.name.orEmpty(),
                        dosage = nlp.dosage?.ifBlank { null } ?: fields.dosage.orEmpty(),
                        timeHHmm = nlp.timeHHmm?.ifBlank { null } ?: fields.timeHHmm.orEmpty(),
                        pillColor = nlp.pillColor?.ifBlank { null } ?: fields.pillColor
                    )
                    advanceMedicineVoiceDraft(initialDraft, inputText = null, lang = lang, assistantName = assistantName, speakAndListen = ::speakModalPrompt)
                }
                AssistantIntent.ADD_PATIENT -> {
                    val fields = CaregiverAssistantEngine.extractPatientFieldsFromSentence(rawBest)
                    val initialDraft = VoicePatientDraft(
                        name = nlp.personName?.ifBlank { null } ?: fields.name.orEmpty(),
                        ageText = nlp.ageYears?.toString() ?: fields.ageText.orEmpty(),
                        phone = nlp.phone?.ifBlank { null } ?: fields.phone.orEmpty(),
                        condition = nlp.condition?.ifBlank { null } ?: fields.condition.orEmpty()
                    )
                    advancePatientVoiceDraft(initialDraft, inputText = null, lang = lang, assistantName = assistantName, speakAndListen = ::speakModalPrompt)
                }
                AssistantIntent.ADD_GUARDIAN -> {
                    val fields = CaregiverAssistantEngine.extractGuardianFieldsFromSentence(rawBest)
                    val initialDraft = VoiceGuardianDraft(
                        name = nlp.personName?.ifBlank { null } ?: fields.name.orEmpty(),
                        relationship = nlp.relationship?.ifBlank { null } ?: fields.relationship ?: "Caregiver",
                        phone = nlp.phone?.ifBlank { null } ?: fields.phone.orEmpty()
                    )
                    advanceGuardianVoiceDraft(initialDraft, inputText = null, lang = lang, assistantName = assistantName, speakAndListen = ::speakModalPrompt)
                }
                AssistantIntent.TIMED_REMINDER -> {
                    val parsedTimed = CaregiverAssistantEngine.parseTimedReminderCommand(rawBest, now)
                    val nlpTriggerMs = when {
                        nlp.delayMinutes != null -> now + nlp.delayMinutes * 60_000L
                        !nlp.timeHHmm.isNullOrBlank() -> EarlyReminderScheduler.computeScheduledTimeMs(
                            nlp.timeHHmm, now, scheduleNextIfPastToday = true
                        )
                        else -> null
                    }
                    val nlpLabel = when {
                        nlp.delayMinutes != null -> "in ${nlp.delayMinutes} min"
                        nlpTriggerMs != null -> "at ${CaregiverAssistantEngine.formatShortTime(nlpTriggerMs)}"
                        else -> ""
                    }
                    val initialDraft = VoiceTimedReminderDraft(
                        medicineName = nlp.medicineName?.ifBlank { null } ?: parsedTimed.medicineName.orEmpty(),
                        dosage = nlp.dosage?.ifBlank { null } ?: parsedTimed.dosage,
                        triggerAtMs = parsedTimed.triggerAtMs ?: nlpTriggerMs ?: 0L,
                        delayLabel = parsedTimed.delayLabel.ifBlank { nlpLabel },
                        rawCommand = rawBest
                    )
                    advanceTimedReminderVoiceDraft(initialDraft, inputText = null, nowMs = now, lang = lang, assistantName = assistantName, speakAndListen = ::speakModalPrompt)
                }
                AssistantIntent.CONFIRM_TAKEN,
                AssistantIntent.DECLINE_NOT_TAKEN,
                AssistantIntent.QUERY_NEXT_MEDICINE,
                AssistantIntent.QUERY_MISSED_TODAY,
                AssistantIntent.CHECK_IN_SAFE -> {
                    executeResolvedAssistantIntent(resolvedIntent, rawBest, fromTestButton = false)
                    cancelVoiceSession()
                }
                else -> {
                    val clarify = nlp.assistantReply?.ifBlank { null }
                        ?: "Heard \"$rawBest\", but I did not catch a command. Try \"add BP medicine\", \"add Metformin 500 mg at 8 PM\", or \"remind me in 5 minutes\"."
                    _voiceSession.value = _voiceSession.value.copy(
                        phase = VoiceModalPhase.ERROR,
                        heardText = rawBest,
                        errorText = clarify,
                        replyText = clarify
                    )
                }
            }
        }
    }

    private fun applyVoiceModalCorrection(
        cur: VoiceSessionUiState,
        field: String,
        value: String,
        rawBest: String,
        now: Long,
        speakModalPrompt: (String, Boolean) -> Unit
    ) {
        when (cur.addKind) {
            VoiceAddKind.MEDICINE -> {
                val old = cur.medicineDraft
                val updated = when (field) {
                    "time" -> old.copy(timeHHmm = value)
                    "dosage" -> old.copy(dosage = value)
                    "name" -> old.copy(name = value)
                    "color" -> old.copy(pillColor = value)
                    else -> old
                }
                _voicePrefillMedicine.value = updated
                val timeText = CaregiverAssistantEngine.formatTime12Hour(updated.timeHHmm)
                val colorPart = updated.pillColor?.let { ", color $it" }.orEmpty()
                val summary = "Updated ${updated.name}, ${updated.dosage}$colorPart at $timeText. Say yes to save, or tap Save."
                _voiceSession.value = cur.copy(
                    phase = VoiceModalPhase.REVIEW_CONFIRM,
                    heardText = rawBest,
                    replyText = summary,
                    medicineDraft = updated
                )
                speakModalPrompt(summary, true)
            }
            VoiceAddKind.PATIENT -> {
                val old = cur.patientDraft
                val updated = when (field) {
                    "name" -> old.copy(name = value)
                    "phone" -> old.copy(phone = value)
                    else -> old
                }
                _voicePrefillPatient.value = updated
                val summary = "Updated patient ${updated.name}. Say yes to save, or tap Save."
                _voiceSession.value = cur.copy(
                    phase = VoiceModalPhase.REVIEW_CONFIRM,
                    heardText = rawBest,
                    replyText = summary,
                    patientDraft = updated
                )
                speakModalPrompt(summary, true)
            }
            VoiceAddKind.GUARDIAN -> {
                val old = cur.guardianDraft
                val updated = when (field) {
                    "name" -> old.copy(name = value)
                    "phone" -> old.copy(phone = value)
                    "relationship" -> old.copy(relationship = value)
                    else -> old
                }
                _voicePrefillGuardian.value = updated
                val summary = "Updated guardian ${updated.name} (${updated.relationship}). Local contact until QR pairing. Say yes to save."
                _voiceSession.value = cur.copy(
                    phase = VoiceModalPhase.REVIEW_CONFIRM,
                    heardText = rawBest,
                    replyText = summary,
                    guardianDraft = updated
                )
                speakModalPrompt(summary, true)
            }
            VoiceAddKind.TIMED_REMINDER -> {
                val old = cur.timedReminderDraft
                var updated = old
                if (field == "name") {
                    updated = old.copy(medicineName = value)
                } else if (field == "dosage") {
                    updated = old.copy(dosage = value)
                } else if (field == "time") {
                    val nextMs = EarlyReminderScheduler.computeScheduledTimeMs(value, now, scheduleNextIfPastToday = true)
                    updated = old.copy(
                        triggerAtMs = nextMs,
                        delayLabel = "at ${CaregiverAssistantEngine.formatTime12Hour(value)}"
                    )
                }
                val summary = "Updated one-time reminder for ${updated.medicineName} ${updated.delayLabel}. Say yes to save."
                _voiceSession.value = cur.copy(
                    phase = VoiceModalPhase.REVIEW_CONFIRM,
                    heardText = rawBest,
                    replyText = summary,
                    timedReminderDraft = updated
                )
                speakModalPrompt(summary, true)
            }
            VoiceAddKind.NONE -> Unit
        }
    }

    private fun advanceMedicineVoiceDraft(
        currentDraft: AddMedicineVoiceDraft,
        inputText: String?,
        lang: SupportedLanguage,
        @Suppress("UNUSED_PARAMETER") assistantName: String,
        speakAndListen: (String, Boolean) -> Unit
    ) {
        var draft = currentDraft
        var heardForUi = inputText.orEmpty()
        if (inputText != null) {
            val extracted = CaregiverAssistantEngine.extractMedicineFieldsFromSentence(inputText)
            when {
                draft.name.isBlank() -> {
                    val parsedName = extracted.name ?: CaregiverAssistantEngine.parseSpokenMedicineName(inputText)
                    if (parsedName != null) {
                        draft = draft.copy(
                            name = parsedName,
                            dosage = draft.dosage.ifBlank { extracted.dosage.orEmpty() },
                            timeHHmm = draft.timeHHmm.ifBlank { extracted.timeHHmm.orEmpty() },
                            pillColor = draft.pillColor ?: extracted.pillColor,
                            invalidAttemptsOnCurrentStep = 0
                        )
                    } else if (draft.invalidAttemptsOnCurrentStep == 0) {
                        draft = draft.copy(invalidAttemptsOnCurrentStep = 1)
                        val reask = if (lang == SupportedLanguage.HI) {
                            "मुझे दवाई का नाम समझ नहीं आया। कृपया नाम फिर से बोलें।"
                        } else {
                            "I did not catch the medicine name. Please say the medicine name."
                        }
                        _voiceSession.value = _voiceSession.value.copy(
                            phase = VoiceModalPhase.PROMPT_MISSING,
                            addKind = VoiceAddKind.MEDICINE,
                            missingFieldPrompt = reask,
                            replyText = reask,
                            medicineDraft = draft
                        )
                        speakAndListen(reask, true)
                        return
                    } else {
                        _voiceSession.value = _voiceSession.value.copy(
                            phase = VoiceModalPhase.ERROR,
                            errorText = "Could not capture medicine name. Tap Retry or type in the form."
                        )
                        return
                    }
                }
                draft.dosage.isBlank() -> {
                    val parsedDosage = extracted.dosage ?: CaregiverAssistantEngine.parseSpokenDosage(inputText)
                    if (parsedDosage != null) {
                        draft = draft.copy(
                            dosage = parsedDosage,
                            timeHHmm = draft.timeHHmm.ifBlank { extracted.timeHHmm.orEmpty() },
                            pillColor = draft.pillColor ?: extracted.pillColor,
                            invalidAttemptsOnCurrentStep = 0
                        )
                    } else if (draft.invalidAttemptsOnCurrentStep == 0) {
                        draft = draft.copy(invalidAttemptsOnCurrentStep = 1)
                        val reask = "Please say a dosage like 500 mg or 1 tablet."
                        _voiceSession.value = _voiceSession.value.copy(
                            phase = VoiceModalPhase.PROMPT_MISSING,
                            addKind = VoiceAddKind.MEDICINE,
                            missingFieldPrompt = reask,
                            replyText = reask,
                            medicineDraft = draft
                        )
                        speakAndListen(reask, true)
                        return
                    } else {
                        _voiceSession.value = _voiceSession.value.copy(
                            phase = VoiceModalPhase.ERROR,
                            errorText = "Could not capture dosage. Tap Retry or enter it manually."
                        )
                        return
                    }
                }
                draft.timeHHmm.isBlank() -> {
                    val parsedTime = extracted.timeHHmm ?: CaregiverAssistantEngine.parseSpokenTimeToHHmm(inputText)
                    if (parsedTime != null) {
                        draft = draft.copy(timeHHmm = parsedTime, invalidAttemptsOnCurrentStep = 0)
                    } else if (draft.invalidAttemptsOnCurrentStep == 0) {
                        draft = draft.copy(invalidAttemptsOnCurrentStep = 1)
                        val reask = "Please say a clear time like 8 AM or 8:30 PM."
                        _voiceSession.value = _voiceSession.value.copy(
                            phase = VoiceModalPhase.PROMPT_MISSING,
                            addKind = VoiceAddKind.MEDICINE,
                            missingFieldPrompt = reask,
                            replyText = reask,
                            medicineDraft = draft
                        )
                        speakAndListen(reask, true)
                        return
                    } else {
                        _voiceSession.value = _voiceSession.value.copy(
                            phase = VoiceModalPhase.ERROR,
                            errorText = "Could not capture time. Tap Retry or pick AM/PM in the form."
                        )
                        return
                    }
                }
            }
        }

        // Ask ONLY for the next missing required field (never guess!)
        when {
            draft.name.isBlank() -> {
                val prompt = if (lang == SupportedLanguage.HI) "दवाई का नाम क्या है?" else "What is the medicine name?"
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.PROMPT_MISSING,
                    addKind = VoiceAddKind.MEDICINE,
                    missingFieldPrompt = prompt,
                    replyText = prompt,
                    medicineDraft = draft
                )
                speakAndListen(prompt, true)
            }
            draft.dosage.isBlank() -> {
                val prompt = if (lang == SupportedLanguage.HI) {
                    "${draft.name} की खुराक क्या है, जैसे 500 मिलीग्राम या 1 गोली?"
                } else {
                    "What is the dosage for ${draft.name}, for example 500 mg or 1 tablet?"
                }
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.PROMPT_MISSING,
                    addKind = VoiceAddKind.MEDICINE,
                    missingFieldPrompt = prompt,
                    replyText = prompt,
                    medicineDraft = draft
                )
                speakAndListen(prompt, true)
            }
            draft.timeHHmm.isBlank() -> {
                val prompt = if (lang == SupportedLanguage.HI) {
                    "${draft.name} किस समय लेनी है, जैसे सुबह 8 बजे या रात 8 बजे?"
                } else {
                    "What time should you take ${draft.name}, for example 8 AM or 8 PM?"
                }
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.PROMPT_MISSING,
                    addKind = VoiceAddKind.MEDICINE,
                    missingFieldPrompt = prompt,
                    replyText = prompt,
                    medicineDraft = draft
                )
                speakAndListen(prompt, true)
            }
            else -> {
                // Fill the existing MedicineModal form, read back, and wait for YES or Save tap
                val finalDraft = draft.copy(step = AddMedicineVoiceStep.CONFIRM_SAVE)
                _voicePrefillMedicine.value = finalDraft
                _editingMedicine.value = null
                _showMedicineModal.value = true
                val timeDisplay = CaregiverAssistantEngine.formatTime12Hour(finalDraft.timeHHmm)
                val summary = if (lang == SupportedLanguage.HI) {
                    "${finalDraft.name}, ${finalDraft.dosage}, समय $timeDisplay। सेव करने के लिए हाँ बोलें या सेव बटन दबाएँ।"
                } else {
                    "Filled ${finalDraft.name}, ${finalDraft.dosage} at $timeDisplay. Say yes to save, or tap Save Medicine."
                }
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.REVIEW_CONFIRM,
                    addKind = VoiceAddKind.MEDICINE,
                    missingFieldPrompt = "",
                    replyText = summary,
                    heardText = heardForUi.ifBlank { _voiceSession.value.heardText },
                    medicineDraft = finalDraft
                )
                speakAndListen(summary, true)
            }
        }
    }

    private fun advancePatientVoiceDraft(
        currentDraft: VoicePatientDraft,
        inputText: String?,
        lang: SupportedLanguage,
        @Suppress("UNUSED_PARAMETER") assistantName: String,
        speakAndListen: (String, Boolean) -> Unit
    ) {
        var draft = currentDraft
        if (inputText != null) {
            val extracted = CaregiverAssistantEngine.extractPatientFieldsFromSentence(inputText)
            val parsedName = extracted.name ?: CaregiverAssistantEngine.parseSpokenPersonName(inputText)
            if (draft.name.isBlank() && parsedName != null) {
                draft = draft.copy(
                    name = parsedName,
                    ageText = draft.ageText.ifBlank { extracted.ageText.orEmpty() },
                    phone = draft.phone.ifBlank { extracted.phone.orEmpty() }
                )
            } else if (draft.name.isBlank()) {
                val reask = if (lang == SupportedLanguage.HI) "मरीज़ का नाम स्पष्ट बोलें।" else "Please say the patient's full name."
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.PROMPT_MISSING,
                    addKind = VoiceAddKind.PATIENT,
                    missingFieldPrompt = reask,
                    replyText = reask,
                    patientDraft = draft
                )
                speakAndListen(reask, true)
                return
            }
        }

        if (draft.name.isBlank()) {
            val prompt = if (lang == SupportedLanguage.HI) "नए मरीज़ का नाम क्या है?" else "What is the new patient's name?"
            _voiceSession.value = _voiceSession.value.copy(
                phase = VoiceModalPhase.PROMPT_MISSING,
                addKind = VoiceAddKind.PATIENT,
                missingFieldPrompt = prompt,
                replyText = prompt,
                patientDraft = draft
            )
            speakAndListen(prompt, true)
        } else {
            _voicePrefillPatient.value = draft
            _editingPatient.value = null
            _showPatientModal.value = true
            val agePart = if (draft.ageText.isNotBlank()) ", age ${draft.ageText}" else ""
            val summary = if (lang == SupportedLanguage.HI) {
                "मरीज़ ${draft.name} का फ़ॉर्म भर दिया है। सेव करने के लिए हाँ बोलें या सेव दबाएँ।"
            } else {
                "Ready to save patient ${draft.name}$agePart. Say yes to save, or tap Save Patient."
            }
            _voiceSession.value = _voiceSession.value.copy(
                phase = VoiceModalPhase.REVIEW_CONFIRM,
                addKind = VoiceAddKind.PATIENT,
                missingFieldPrompt = "",
                replyText = summary,
                patientDraft = draft
            )
            speakAndListen(summary, true)
        }
    }

    private fun advanceGuardianVoiceDraft(
        currentDraft: VoiceGuardianDraft,
        inputText: String?,
        lang: SupportedLanguage,
        @Suppress("UNUSED_PARAMETER") assistantName: String,
        speakAndListen: (String, Boolean) -> Unit
    ) {
        var draft = currentDraft
        if (inputText != null) {
            val extracted = CaregiverAssistantEngine.extractGuardianFieldsFromSentence(inputText)
            val parsedName = extracted.name ?: CaregiverAssistantEngine.parseSpokenPersonName(inputText)
            if (draft.name.isBlank() && parsedName != null) {
                draft = draft.copy(
                    name = parsedName,
                    relationship = extracted.relationship ?: draft.relationship,
                    phone = draft.phone.ifBlank { extracted.phone.orEmpty() }
                )
            } else if (draft.name.isBlank()) {
                val reask = if (lang == SupportedLanguage.HI) "अभिभावक का नाम बोलें।" else "Please say the guardian's name."
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.PROMPT_MISSING,
                    addKind = VoiceAddKind.GUARDIAN,
                    missingFieldPrompt = reask,
                    replyText = reask,
                    guardianDraft = draft
                )
                speakAndListen(reask, true)
                return
            }
        }

        if (draft.name.isBlank()) {
            val prompt = if (lang == SupportedLanguage.HI) "नए अभिभावक का नाम क्या है?" else "What is the guardian's name?"
            _voiceSession.value = _voiceSession.value.copy(
                phase = VoiceModalPhase.PROMPT_MISSING,
                addKind = VoiceAddKind.GUARDIAN,
                missingFieldPrompt = prompt,
                replyText = prompt,
                guardianDraft = draft
            )
            speakAndListen(prompt, true)
        } else {
            _voicePrefillGuardian.value = draft
            _showGuardianModal.value = true
            val summary = if (lang == SupportedLanguage.HI) {
                "अभिभावक ${draft.name} (${draft.relationship}) का फ़ॉर्म भर दिया है। ध्यान दें: QR पेयरिंग तक यह केवल लोकल संपर्क रहेगा। सेव के लिए हाँ बोलें।"
            } else {
                "Ready to save guardian ${draft.name} (${draft.relationship}). Note: this is a local contact until QR pairing. Say yes to save or tap Save."
            }
            _voiceSession.value = _voiceSession.value.copy(
                phase = VoiceModalPhase.REVIEW_CONFIRM,
                addKind = VoiceAddKind.GUARDIAN,
                missingFieldPrompt = "",
                replyText = summary,
                guardianDraft = draft
            )
            speakAndListen(summary, true)
        }
    }

    private fun advanceTimedReminderVoiceDraft(
        currentDraft: VoiceTimedReminderDraft,
        inputText: String?,
        nowMs: Long,
        lang: SupportedLanguage,
        @Suppress("UNUSED_PARAMETER") assistantName: String,
        speakAndListen: (String, Boolean) -> Unit
    ) {
        var draft = currentDraft
        if (inputText != null) {
            val reparsed = CaregiverAssistantEngine.parseTimedReminderCommand(inputText, nowMs)
            if (draft.medicineName.isBlank()) {
                val candidateMed = reparsed.medicineName ?: CaregiverAssistantEngine.parseSpokenMedicineName(inputText)
                if (!candidateMed.isNullOrBlank()) {
                    draft = draft.copy(
                        medicineName = candidateMed,
                        dosage = draft.dosage.ifBlank { reparsed.dosage },
                        triggerAtMs = if (draft.triggerAtMs > 0L) draft.triggerAtMs else (reparsed.triggerAtMs ?: 0L),
                        delayLabel = draft.delayLabel.ifBlank { reparsed.delayLabel }
                    )
                }
            }
            if (draft.triggerAtMs <= 0L) {
                val trigger = reparsed.triggerAtMs ?: CaregiverAssistantEngine.parseSpokenTimeToHHmm(inputText)?.let { hhmm ->
                    EarlyReminderScheduler.computeScheduledTimeMs(hhmm, nowMs, scheduleNextIfPastToday = true)
                }
                if (trigger != null && trigger > 0L) {
                    val label = reparsed.delayLabel.ifBlank { "at ${CaregiverAssistantEngine.formatShortTime(trigger)}" }
                    draft = draft.copy(triggerAtMs = trigger, delayLabel = label)
                }
            }
        }

        when {
            draft.medicineName.isBlank() -> {
                val prompt = if (lang == SupportedLanguage.HI) "किस दवाई का रिमाइंडर लगाना है?" else "Which medicine should I remind you to take?"
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.PROMPT_MISSING,
                    addKind = VoiceAddKind.TIMED_REMINDER,
                    missingFieldPrompt = prompt,
                    replyText = prompt,
                    timedReminderDraft = draft
                )
                speakAndListen(prompt, true)
            }
            draft.triggerAtMs <= 0L -> {
                val prompt = if (lang == SupportedLanguage.HI) {
                    "${draft.medicineName} का रिमाइंडर कब लगाना है, जैसे 5 मिनट में या रात 8 बजे?"
                } else {
                    "When should I remind you to take ${draft.medicineName}, for example in 5 minutes or at 8 PM?"
                }
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.PROMPT_MISSING,
                    addKind = VoiceAddKind.TIMED_REMINDER,
                    missingFieldPrompt = prompt,
                    replyText = prompt,
                    timedReminderDraft = draft
                )
                speakAndListen(prompt, true)
            }
            else -> {
                val timeStr = CaregiverAssistantEngine.formatShortTime(draft.triggerAtMs)
                val summary = if (lang == SupportedLanguage.HI) {
                    "${draft.medicineName} का वन-टाइम रिमाइंडर $timeStr (${draft.delayLabel}) के लिए सेट करें? इससे आपका दैनिक शेड्यूल नहीं बदलेगा। हाँ बोलें या सेव दबाएँ।"
                } else {
                    "Set a one-time reminder for ${draft.medicineName} at $timeStr (${draft.delayLabel})? Your daily schedule stays unchanged. Say yes to save."
                }
                _voiceSession.value = _voiceSession.value.copy(
                    phase = VoiceModalPhase.REVIEW_CONFIRM,
                    addKind = VoiceAddKind.TIMED_REMINDER,
                    missingFieldPrompt = "",
                    replyText = summary,
                    timedReminderDraft = draft
                )
                speakAndListen(summary, true)
            }
        }
    }

    fun handleAssistantCandidates(
        candidates: List<String>,
        fromTestButton: Boolean = false,
        requireWakeWord: Boolean = false
    ) {
        val state = uiState.value
        val settings = state.settings
        val lang = settings.language
        val assistantName = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
        val now = System.currentTimeMillis()

        val activeDisambig = pendingDisambiguation?.takeIf { now <= it.expiresAtMs }
        if (pendingDisambiguation != null && activeDisambig == null) {
            pendingDisambiguation = null
            _pendingDisambiguationOptions.value = emptyList()
        }

        val hasActiveAddFlow = _addMedicineVoiceDraft.value.step != AddMedicineVoiceStep.IDLE
        val bestMatch = CaregiverAssistantEngine.pickBestParsedUtterance(
            candidates = candidates,
            caregiverName = settings.caregiverName,
            hasPendingDisambiguation = activeDisambig != null,
            hasPendingAddMedicine = hasActiveAddFlow,
            requireWakeWord = requireWakeWord
        ) ?: return

        val (cleanedRaw, parsed) = bestMatch

        if (parsed.intent == AssistantIntent.IGNORED) {
            val ignoredMsg = "Heard \"$cleanedRaw\". Try tapping the Mic button or saying \"$assistantName, I took my medicine\"."
            if (fromTestButton) {
                _assistantTestHeard.value = cleanedRaw
                _assistantTestReply.value = ignoredMsg
            }
            soundEngine.showCaptionOnly(
                heardText = cleanedRaw,
                replyText = ignoredMsg,
                speakerLabel = assistantName
            )
            return
        }

        if (parsed.intent == AssistantIntent.UNCLEAR && !state.securityPrefs.strictLocalNlpOnly) {
            viewModelScope.launch {
                val nlp = CareDoseNlpService.understandNaturalCommand(
                    rawText = cleanedRaw,
                    activeFlow = VoiceAddKind.NONE,
                    missingFieldPrompt = "",
                    language = lang,
                    strictLocalOnly = state.securityPrefs.strictLocalNlpOnly,
                    redactPii = state.securityPrefs.redactCloudNlpPii
                )
                val mapped = when (nlp.intent) {
                    NlpIntentKind.CONFIRM_TAKEN -> AssistantIntent.CONFIRM_TAKEN
                    NlpIntentKind.DECLINE_NOT_TAKEN -> AssistantIntent.DECLINE_NOT_TAKEN
                    NlpIntentKind.QUERY_NEXT_MEDICINE -> AssistantIntent.QUERY_NEXT_MEDICINE
                    NlpIntentKind.QUERY_MISSED_TODAY -> AssistantIntent.QUERY_MISSED_TODAY
                    NlpIntentKind.CHECK_IN_SAFE -> AssistantIntent.CHECK_IN_SAFE
                    NlpIntentKind.ADD_MEDICINE -> AssistantIntent.ADD_MEDICINE
                    NlpIntentKind.ADD_PATIENT -> AssistantIntent.ADD_PATIENT
                    NlpIntentKind.ADD_GUARDIAN -> AssistantIntent.ADD_GUARDIAN
                    NlpIntentKind.TIMED_REMINDER -> AssistantIntent.TIMED_REMINDER
                    else -> AssistantIntent.UNCLEAR
                }
                if (mapped in setOf(
                        AssistantIntent.ADD_MEDICINE,
                        AssistantIntent.ADD_PATIENT,
                        AssistantIntent.ADD_GUARDIAN,
                        AssistantIntent.TIMED_REMINDER
                    )
                ) {
                    _voiceSession.value = VoiceSessionUiState(isOpen = true, heardText = cleanedRaw)
                    handleVoiceModalCandidates(listOf(cleanedRaw))
                } else {
                    executeResolvedAssistantIntent(mapped, cleanedRaw, fromTestButton, parsed.commandText)
                }
            }
            return
        }

        executeResolvedAssistantIntent(parsed.intent, cleanedRaw, fromTestButton, parsed.commandText)
    }

    private fun executeResolvedAssistantIntent(
        intent: AssistantIntent,
        cleanedRaw: String,
        fromTestButton: Boolean,
        commandText: String = cleanedRaw
    ) {
        val state = uiState.value
        val settings = state.settings
        val lang = settings.language
        val assistantName = CaregiverAssistantEngine.effectiveName(settings.caregiverName)
        val now = System.currentTimeMillis()
        val activeDisambig = pendingDisambiguation?.takeIf { now <= it.expiresAtMs }
        viewModelScope.launch {
            val patientId = state.activePatient?.id ?: "patient_default"
            val medMap = state.medicines.associateBy { it.id }

            fun collectDueCandidatePairs(forTakenYes: Boolean): List<Pair<DoseEvent, Medicine>> {
                val list = mutableListOf<Pair<DoseEvent, Medicine>>()
                state.dueDosePrompt?.let { (d, m) ->
                    if (d.status == DoseStatus.PENDING || (forTakenYes && d.status == DoseStatus.CONFIRMED_NO)) {
                        list.add(d to m)
                    }
                }
                state.todayDoses.forEach { d ->
                    val m = medMap[d.medicineId] ?: return@forEach
                    val isDueNow = d.status == DoseStatus.PENDING && d.scheduledTime <= now + 15L * 60_000L
                    if (isDueNow && list.none { it.first.id == d.id }) {
                        list.add(d to m)
                    }
                }
                return list.sortedBy { it.first.scheduledTime }
            }

            suspend fun logAndUpdateTest(
                intent: AssistantIntent,
                replyText: String,
                outcomeSummary: String,
                speakLocally: Boolean
            ) {
                if (speakLocally) {
                    soundEngine.speak(
                        text = replyText,
                        enabled = settings.ttsEnabled,
                        speechLangCode = lang.speechLangCode,
                        rate = settings.caregiverVoiceRate,
                        voiceName = settings.caregiverVoiceName,
                        heardText = cleanedRaw,
                        speakerLabel = assistantName
                    )
                }
                if (fromTestButton) {
                    _assistantTestHeard.value = cleanedRaw
                    _assistantTestReply.value = replyText
                }
                repository.upsertVoiceAction(
                    VoiceActionLog(
                        id = "voice_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        patientId = patientId,
                        assistantName = assistantName,
                        heardText = cleanedRaw,
                        intent = intent,
                        replyText = replyText,
                        outcomeSummary = outcomeSummary,
                        timestamp = now
                    )
                )
            }

            when (intent) {
                AssistantIntent.DISAMBIGUATION_CHOICE -> {
                    val disambig = activeDisambig ?: return@launch
                    val chosen = CaregiverAssistantEngine.resolveDueDoseSelection(
                        disambig.candidates,
                        commandText
                    )
                    if (chosen != null) {
                        val (dose, med) = chosen
                        val taken = disambig.intendedIntent == AssistantIntent.CONFIRM_TAKEN
                        pendingDisambiguation = null
                        _pendingDisambiguationOptions.value = emptyList()
                        val nextStock = if (dose.status != DoseStatus.CONFIRMED_YES && med.totalStock > 0) med.totalStock - 1 else med.totalStock
                        val reply = if (taken) {
                            CaregiverAssistantEngine.buildConfirmedYesReply(assistantName, med, lang, nextStock)
                        } else {
                            CaregiverAssistantEngine.buildDeclinedNoReply(assistantName, med, lang)
                        }
                        confirmDose(
                            dose = dose,
                            med = med,
                            taken = taken,
                            customSpokenText = reply,
                            heardText = cleanedRaw,
                            speakerLabel = assistantName
                        )
                        logAndUpdateTest(
                            intent = disambig.intendedIntent,
                            replyText = reply,
                            outcomeSummary = "${if (taken) "Confirmed YES" else "Recorded NO"} for ${med.name} (selected by voice)",
                            speakLocally = false
                        )
                    } else {
                        val question = CaregiverAssistantEngine.buildDisambiguationQuestion(
                            assistantName,
                            disambig.candidates,
                            lang
                        )
                        logAndUpdateTest(
                            intent = AssistantIntent.UNCLEAR,
                            replyText = question,
                            outcomeSummary = "Clarification requested (ambiguous choice)",
                            speakLocally = true
                        )
                    }
                }

                AssistantIntent.CONFIRM_TAKEN,
                AssistantIntent.DECLINE_NOT_TAKEN -> {
                    val taken = intent == AssistantIntent.CONFIRM_TAKEN
                    val candidates = collectDueCandidatePairs(forTakenYes = taken)
                    when {
                        candidates.isEmpty() -> {
                            val reply = CaregiverAssistantEngine.buildNoDoseDueReply(assistantName, lang)
                            logAndUpdateTest(
                                intent = intent,
                                replyText = reply,
                                outcomeSummary = "No dose due right now (unchanged)",
                                speakLocally = true
                            )
                        }
                        candidates.size == 1 -> {
                            val (dose, med) = candidates.first()
                            val nextStock = if (dose.status != DoseStatus.CONFIRMED_YES && med.totalStock > 0) med.totalStock - 1 else med.totalStock
                            val reply = if (taken) {
                                CaregiverAssistantEngine.buildConfirmedYesReply(assistantName, med, lang, nextStock)
                            } else {
                                CaregiverAssistantEngine.buildDeclinedNoReply(assistantName, med, lang)
                            }
                            confirmDose(
                                dose = dose,
                                med = med,
                                taken = taken,
                                customSpokenText = reply,
                                heardText = cleanedRaw,
                                speakerLabel = assistantName
                            )
                            logAndUpdateTest(
                                intent = intent,
                                replyText = reply,
                                outcomeSummary = "${if (taken) "Confirmed YES ($nextStock ${med.unitType} left)" else "Recorded NO & alerted guardian"} for ${med.name}",
                                speakLocally = false
                            )
                        }
                        else -> {
                            val directMatch = CaregiverAssistantEngine.resolveDueDoseSelection(candidates, commandText)
                            if (directMatch != null) {
                                val (dose, med) = directMatch
                                val nextStock = if (dose.status != DoseStatus.CONFIRMED_YES && med.totalStock > 0) med.totalStock - 1 else med.totalStock
                                val reply = if (taken) {
                                    CaregiverAssistantEngine.buildConfirmedYesReply(assistantName, med, lang, nextStock)
                                } else {
                                    CaregiverAssistantEngine.buildDeclinedNoReply(assistantName, med, lang)
                                }
                                confirmDose(
                                    dose = dose,
                                    med = med,
                                    taken = taken,
                                    customSpokenText = reply,
                                    heardText = cleanedRaw,
                                    speakerLabel = assistantName
                                )
                                logAndUpdateTest(
                                    intent = intent,
                                    replyText = reply,
                                    outcomeSummary = "${if (taken) "Confirmed YES ($nextStock ${med.unitType} left)" else "Recorded NO"} for ${med.name}",
                                    speakLocally = false
                                )
                            } else {
                                pendingDisambiguation = PendingDisambiguation(
                                    candidates = candidates,
                                    intendedIntent = intent,
                                    expiresAtMs = now + 90_000L
                                )
                                _pendingDisambiguationOptions.value = candidates.take(3).map { (d, m) ->
                                    "${m.name} (${CaregiverAssistantEngine.formatShortTime(d.scheduledTime)})"
                                }
                                val question = CaregiverAssistantEngine.buildDisambiguationQuestion(
                                    assistantName,
                                    candidates,
                                    lang
                                )
                                logAndUpdateTest(
                                    intent = intent,
                                    replyText = question,
                                    outcomeSummary = "Asked which of ${candidates.size} due doses",
                                    speakLocally = true
                                )
                            }
                        }
                    }
                }

                AssistantIntent.QUERY_NEXT_MEDICINE -> {
                    val reply = CaregiverAssistantEngine.buildNextMedicineAnswer(
                        assistantName = assistantName,
                        todayDoses = state.todayDoses,
                        medicines = state.medicines,
                        nowMs = now,
                        language = lang
                    )
                    logAndUpdateTest(
                        intent = AssistantIntent.QUERY_NEXT_MEDICINE,
                        replyText = reply,
                        outcomeSummary = "Answered next scheduled medicine",
                        speakLocally = true
                    )
                }

                AssistantIntent.QUERY_MISSED_TODAY -> {
                    val reply = CaregiverAssistantEngine.buildMissedTodayAnswer(
                        assistantName = assistantName,
                        todayDoses = state.todayDoses,
                        medicines = state.medicines,
                        nowMs = now,
                        language = lang
                    )
                    logAndUpdateTest(
                        intent = AssistantIntent.QUERY_MISSED_TODAY,
                        replyText = reply,
                        outcomeSummary = "Answered today's missed/overdue doses",
                        speakLocally = true
                    )
                }

                AssistantIntent.CHECK_IN_SAFE -> {
                    recordSafeCheckIn()
                    val reply = CaregiverAssistantEngine.buildSafeCheckInAnswer(assistantName, lang)
                    logAndUpdateTest(
                        intent = AssistantIntent.CHECK_IN_SAFE,
                        replyText = reply,
                        outcomeSummary = "Recorded safe check-in (48h clock reset)",
                        speakLocally = true
                    )
                }

                AssistantIntent.ADD_MEDICINE,
                AssistantIntent.ADD_PATIENT,
                AssistantIntent.ADD_GUARDIAN,
                AssistantIntent.TIMED_REMINDER -> {
                    _voiceSession.value = VoiceSessionUiState(isOpen = true, heardText = cleanedRaw)
                    handleVoiceModalCandidates(listOf(cleanedRaw))
                }

                AssistantIntent.ADD_MEDICINE_STEP,
                AssistantIntent.VOICE_FLOW_STEP -> {
                    _voiceSession.value = VoiceSessionUiState(isOpen = true, heardText = cleanedRaw)
                    handleVoiceModalCandidates(listOf(cleanedRaw))
                }

                AssistantIntent.UNCLEAR -> {
                    val reply = CaregiverAssistantEngine.buildUnclearReply(assistantName, lang)
                    logAndUpdateTest(
                        intent = AssistantIntent.UNCLEAR,
                        replyText = reply,
                        outcomeSummary = "Unclear command — asked again, no dose changed",
                        speakLocally = true
                    )
                }

                AssistantIntent.IGNORED -> Unit
            }
        }
    }

    // ---- Security Center, App Lock, Audit, Panic Wipe & Gemini NLP Insights ----

    private fun updateLockoutCountdown(lockoutUntilMs: Long) {
        lockoutTimerJob?.cancel()
        val now = System.currentTimeMillis()
        if (lockoutUntilMs <= now) {
            _lockoutRemainingSec.value = 0
            return
        }
        lockoutTimerJob = viewModelScope.launch {
            while (true) {
                val remMs = lockoutUntilMs - System.currentTimeMillis()
                if (remMs <= 0L) {
                    _lockoutRemainingSec.value = 0
                    break
                }
                _lockoutRemainingSec.value = ((remMs + 999L) / 1000L).toInt()
                delay(1000L)
            }
        }
    }

    fun setCustomAppPin(pin: String) {
        val clean = pin.trim()
        if (!clean.all { it.isDigit() } || clean.length !in 4..8) {
            showBanner("PIN must be 4 to 8 digits.")
            return
        }
        viewModelScope.launch {
            val record = withContext(Dispatchers.Default) {
                LocalSecureVault.hashPin(clean)
            }
            prefsStore.savePinHashRecord(record)
            prefsStore.updateSecurityPrefs { it.copy(appLockEnabled = true, failedUnlockAttempts = 0, lockoutUntilMs = 0L) }
            prefsStore.appendSecurityAudit("APP_LOCK", "Configured PBKDF2-SHA256 App PIN and enabled App Lock.")
            _unlockError.value = null
            _lockoutRemainingSec.value = 0
            showBanner("App PIN saved and App Lock enabled.")
        }
    }

    fun removeCustomAppPin() {
        viewModelScope.launch {
            prefsStore.clearCustomPin()
            val canUseDeviceBiometrics = DeviceSecurityInspector.canUseDeviceBiometrics(appContext)
            if (!canUseDeviceBiometrics) {
                prefsStore.updateSecurityPrefs { it.copy(appLockEnabled = false) }
            }
            prefsStore.appendSecurityAudit("APP_LOCK", "Removed custom App PIN.")
            showBanner("Custom App PIN removed.")
        }
    }

    fun unlockWithPin(candidatePin: String) {
        viewModelScope.launch {
            val sec = prefsStore.securityPrefsFlow.first()
            val now = System.currentTimeMillis()
            if (sec.lockoutUntilMs > now) {
                updateLockoutCountdown(sec.lockoutUntilMs)
                _unlockError.value = "Too many failed attempts. Wait before trying again."
                return@launch
            }
            val record = prefsStore.getPinHashRecord()
            if (record == null) {
                _unlockError.value = "No PIN configured."
                return@launch
            }
            val matched = withContext(Dispatchers.Default) {
                LocalSecureVault.verifyPin(candidatePin.trim(), record.saltBase64, record.hashBase64)
            }
            if (matched) {
                prefsStore.updateSecurityPrefs { it.copy(failedUnlockAttempts = 0, lockoutUntilMs = 0L) }
                prefsStore.appendSecurityAudit("APP_LOCK", "Unlocked CareDose with PIN.")
                _unlockError.value = null
                _lockoutRemainingSec.value = 0
                _isAppLocked.value = false
            } else {
                val nextAttempts = sec.failedUnlockAttempts + 1
                val cooldownSec = when {
                    nextAttempts >= 7 -> 120
                    nextAttempts >= 6 -> 60
                    nextAttempts >= 5 -> 30
                    else -> 0
                }
                val lockoutUntil = if (cooldownSec > 0) now + cooldownSec * 1000L else 0L
                prefsStore.updateSecurityPrefs {
                    it.copy(failedUnlockAttempts = nextAttempts, lockoutUntilMs = lockoutUntil)
                }
                updateLockoutCountdown(lockoutUntil)
                _unlockError.value = if (cooldownSec > 0) {
                    "Incorrect PIN ($nextAttempts failed attempts). Locked for ${cooldownSec}s."
                } else {
                    "Incorrect PIN (${5 - nextAttempts} tries left before cooldown)."
                }
                prefsStore.appendSecurityAudit("APP_LOCK", "Failed PIN unlock attempt #$nextAttempts.", "WARN")
            }
        }
    }

    fun unlockWithBiometricSuccess() {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(failedUnlockAttempts = 0, lockoutUntilMs = 0L) }
            prefsStore.appendSecurityAudit("APP_LOCK", "Unlocked CareDose via device biometric / credential.")
            _unlockError.value = null
            _lockoutRemainingSec.value = 0
            _isAppLocked.value = false
        }
    }

    fun toggleAppLock(enabled: Boolean) {
        viewModelScope.launch {
            val sec = prefsStore.securityPrefsFlow.first()
            val canBioOrCred = DeviceSecurityInspector.canUseDeviceBiometrics(appContext)
            if (enabled && !sec.hasCustomPin && !canBioOrCred) {
                showBanner("Set a 4–8 digit CareDose PIN or enable a device lock screen first.")
                return@launch
            }
            prefsStore.updateSecurityPrefs { it.copy(appLockEnabled = enabled) }
            prefsStore.appendSecurityAudit("APP_LOCK", if (enabled) "App Lock enabled." else "App Lock disabled.")
        }
    }

    fun toggleBiometricUnlock(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(biometricUnlockEnabled = enabled) }
            prefsStore.appendSecurityAudit("APP_LOCK", "Biometric unlock ${if (enabled) "enabled" else "disabled"}.")
        }
    }

    fun setAutoLockTimeout(seconds: Int) {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(autoLockTimeoutSec = seconds) }
            prefsStore.appendSecurityAudit("APP_LOCK", "Auto-lock timeout set to ${seconds}s.")
        }
    }

    fun toggleFlagSecure(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(flagSecureEnabled = enabled) }
            prefsStore.appendSecurityAudit("PRIVACY", "Screen capture privacy (FLAG_SECURE) ${if (enabled) "enabled" else "disabled"}.")
            if (enabled && DeviceSecurityInspector.isEmulatorDevice()) {
                showBanner("Saved for physical devices; skipped in emulator preview so the stream stays visible.")
            }
        }
    }

    fun toggleScreenshotDetection(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(screenshotDetectionEnabled = enabled) }
            prefsStore.appendSecurityAudit("PRIVACY", "Screenshot detection ${if (enabled) "enabled" else "disabled"}.")
        }
    }

    fun toggleStrictLocalNlpOnly(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(strictLocalNlpOnly = enabled) }
            prefsStore.appendSecurityAudit("NLP_PRIVACY", if (enabled) "Strict Local-Only NLP enabled." else "Cloud Gemini NLP enabled (with App Check).")
        }
    }

    fun toggleRedactCloudNlpPii(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(redactCloudNlpPii = enabled) }
            prefsStore.appendSecurityAudit("NLP_PRIVACY", "PII redaction before Cloud NLP ${if (enabled) "enabled" else "disabled"}.")
        }
    }

    fun toggleRequireSignedQr(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.updateSecurityPrefs { it.copy(requireSignedQr = enabled) }
            prefsStore.appendSecurityAudit("QR", "Strict ECDSA signed QR verification ${if (enabled) "enabled" else "disabled"}.")
        }
    }

    fun lockAppNow() {
        val sec = uiState.value.securityPrefs
        val canBioOrCred = DeviceSecurityInspector.canUseDeviceBiometrics(appContext)
        if (!sec.hasCustomPin && !canBioOrCred) {
            showBanner("Set a PIN or enable a device lock screen before locking.")
            return
        }
        viewModelScope.launch {
            if (!sec.appLockEnabled) {
                prefsStore.updateSecurityPrefs { it.copy(appLockEnabled = true) }
            }
            _unlockError.value = null
            _isAppLocked.value = true
            prefsStore.appendSecurityAudit("APP_LOCK", "Manually locked CareDose.")
        }
    }

    fun onAppBackgrounded() {
        backgroundedAtMs = System.currentTimeMillis()
        val sec = uiState.value.securityPrefs
        if (sec.appLockEnabled && sec.autoLockTimeoutSec == 0) {
            _isAppLocked.value = true
        }
    }

    fun onAppForegrounded() {
        val sec = uiState.value.securityPrefs
        if (!sec.appLockEnabled) {
            _isAppLocked.value = false
            return
        }
        if (backgroundedAtMs > 0L) {
            val elapsed = System.currentTimeMillis() - backgroundedAtMs
            val thresholdMs = sec.autoLockTimeoutSec.coerceAtLeast(0) * 1000L
            if (elapsed >= thresholdMs) {
                _isAppLocked.value = true
                updateLockoutCountdown(sec.lockoutUntilMs)
            }
        }
    }

    fun recordScreenshotDetected() {
        val sec = uiState.value.securityPrefs
        if (!sec.screenshotDetectionEnabled) return
        viewModelScope.launch {
            prefsStore.appendSecurityAudit("PRIVACY", "OS reported screen capture attempt.", "WARN")
        }
        showBanner("Screen capture detected. Recorded in Security Audit Log.")
    }

    fun clearSecurityAuditLog() {
        viewModelScope.launch {
            prefsStore.clearSecurityAudit()
            showBanner("Security audit log cleared.")
        }
    }

    fun runPanicWipe(credentialManager: CredentialManager) {
        viewModelScope.launch {
            stopAllRelayListeners()
            soundEngine.stopSpeech()
            voiceManager.stopListening()
            voiceNoteRecorder.stopAll()
            if (uiState.value.firebaseUserUid != null) {
                GoogleAuthHelper.signOut(
                    credentialManager = credentialManager,
                    scope = viewModelScope,
                    onBeforeAuthSignOut = { stopAllRelayListeners() },
                    onSignOutComplete = {}
                )
            }
            withContext(Dispatchers.IO) {
                repository.eraseAllData()
                prefsStore.clearAllRoleAndOnboarding()
                prefsStore.clearSecuritySecretsOnWipe()
                LocalSecureVault.destroyMasterKey()
                listOf("voice_notes", "med_photos").forEach { dirName ->
                    val dir = File(appContext.filesDir, dirName)
                    if (dir.exists()) {
                        dir.deleteRecursively()
                    }
                }
            }
            initCryptoKeys()
            _isAppLocked.value = false
            _unlockError.value = null
            _lockoutRemainingSec.value = 0
            _selectedPatientId.value = null
            _dueDosePrompt.value = null
            _dueTimedReminderPrompt.value = null
            _nlpInsightSummary.value = null
            _nlpInsightTips.value = emptyList()
            _appMode.value = AppMode.PATIENT
            _activeTab.value = UiTab.SCHEDULE
            _wizardCanCancel.value = false
            _wizardStartAsGuardian.value = false
            _showFirstRunWizard.value = true
            showBanner("Panic Wipe complete: database, Keystore keys, PIN, and recordings erased.")
        }
    }

    fun refreshScheduleNlpInsight() {
        if (_isLoadingNlpInsight.value) return
        viewModelScope.launch {
            _isLoadingNlpInsight.value = true
            _nlpInsightError.value = null
            val state = uiState.value
            val result = CareDoseNlpService.generateScheduleInsight(
                medicines = state.medicines,
                language = state.settings.language,
                strictLocalOnly = state.securityPrefs.strictLocalNlpOnly
            )
            result.onSuccess { (summary, tips) ->
                _nlpInsightSummary.value = summary
                _nlpInsightTips.value = tips
            }.onFailure { err ->
                _nlpInsightError.value = err.localizedMessage ?: "Could not generate NLP routine summary."
            }
            _isLoadingNlpInsight.value = false
        }
    }

    fun runSelfTest() {
        if (_isRunningSelfTest.value) return
        viewModelScope.launch {
            _isRunningSelfTest.value = true
            try {
                val report = SelfTestRunner.runAllChecks(appContext)
                _selfTestReport.value = report
                showBanner(
                    "Self-test: ${report.passedCount}/${report.totalCount} PASS " +
                        "(${report.dbNameUsed} deleted: ${report.dbDeletedAfterRun})"
                )
            } finally {
                _isRunningSelfTest.value = false
            }
        }
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        lockoutTimerJob?.cancel()
        stopAllRelayListeners()
        soundEngine.shutdown()
        voiceManager.stopListening()
        voiceNoteRecorder.stopAll()
    }
}
