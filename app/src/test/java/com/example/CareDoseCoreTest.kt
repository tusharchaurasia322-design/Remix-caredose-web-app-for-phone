package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CareDoseDatabase
import com.example.data.local.CareDoseRepository
import com.example.data.model.AlertDeliveryStatus
import com.example.data.model.AlertLogItem
import com.example.data.model.AlertType
import com.example.data.model.Medicine
import com.example.data.model.PatientProfile
import com.example.data.model.SupportedLanguage
import com.example.data.model.TimedReminder
import com.example.data.model.TimedReminderStatus
import com.example.services.AlertLifecycle
import com.example.services.CryptoEngine
import com.example.services.EscalationWatchdog
import com.example.services.I18nService
import com.example.services.PermissionHealthHelper
import com.example.services.RefillCalculator
import com.example.services.TKey
import com.example.services.VoiceCommandManager
import com.example.services.VoiceNoteRecorderPlayer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CareDoseCoreTest {
    private lateinit var db: CareDoseDatabase
    private lateinit var repo: CareDoseRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, CareDoseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = CareDoseRepository(db.careDoseDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun voiceConfirmationPhraseMatchingWorks() {
        assertTrue(VoiceCommandManager.matchConfirmationPhrase("CareDose, I took my medicine").matched)
        assertTrue(VoiceCommandManager.matchConfirmationPhrase("केयरडोज़ मैंने दवाई ले ली").matched)
        assertFalse(VoiceCommandManager.matchConfirmationPhrase("Hello world").matched)
    }

    @Test
    fun ecdhAesGcmRoundtripAndSasCode() {
        val selfTest = CryptoEngine.runSelfTest("CareDose:TEST_ALERT")
        assertTrue(selfTest.passed)
        assertEquals("CareDose:TEST_ALERT", selfTest.decryptedText)
        assertEquals(6, selfTest.sasCode.length)
        assertTrue(selfTest.sasCode.all { it.isDigit() })
    }

    @Test
    fun alertLifecycleFiltersArchivedAndOrphanAlerts() {
        val now = 1_700_000_000_000L
        val livePatient = PatientProfile(
            id = "p1",
            name = "Maria Silva",
            lastQualifyingCheckIn = now,
            createdAt = now
        )
        val alerts = listOf(
            AlertLogItem(id = "a1", patientId = "p1", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.QUEUED, details = "Live"),
            AlertLogItem(id = "a2", patientId = "p1", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.ACKNOWLEDGED, details = "Ack"),
            AlertLogItem(id = "a3", patientId = "p1", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.QUEUED, details = "Archived", archivedAt = now),
            AlertLogItem(id = "a4", patientId = "deleted_p", type = AlertType.MISSED_DOSE, timestamp = now, status = AlertDeliveryStatus.DELIVERED, details = "Orphan")
        )
        val active = AlertLifecycle.getActiveAlerts(alerts, listOf(livePatient))
        assertEquals(1, active.size)
        assertEquals("a1", active.first().id)
    }

    @Test
    fun refillCalculatorForecastsUrgentAndSupplyDays() {
        val med = Medicine(
            id = "m1",
            patientId = "p1",
            name = "Lisinopril",
            dosage = "10mg",
            scheduledTimes = listOf("08:00", "20:00"),
            totalStock = 5,
            lowStockThreshold = 5
        )
        val estimate = RefillCalculator.estimateRefill(med)
        assertEquals(2, estimate.dailyDoses)
        assertEquals(2, estimate.daysRemaining)
        assertTrue(estimate.isLowStock)
        assertTrue(estimate.isUrgentRefill)
    }

    @Test
    fun i18nFallsBackSafelyForPartialLanguages() {
        val text = I18nService.t(TKey.CONFIRM_TAKEN_YES, SupportedLanguage.GU)
        assertTrue(text.isNotBlank())
        assertEquals("YES", I18nService.t(TKey.CONFIRM_TAKEN_YES, SupportedLanguage.EN))
        assertEquals("हाँ", I18nService.t(TKey.CONFIRM_TAKEN_YES, SupportedLanguage.HI))
    }

    @Test
    fun silenceWatchdogTriggersOnlyAt48Hours() {
        val now = 2_000_000_000_000L
        val safeEval = EscalationWatchdog.evaluateSilence(now - 10L * 3600_000L, now)
        assertFalse(safeEval.isViolated)

        val violatedEval = EscalationWatchdog.evaluateSilence(now - 49L * 3600_000L, now)
        assertTrue(violatedEval.isViolated)
    }

    @Test
    fun deletingPatientArchivesAlertsAndCascadesRoomRecords() = runBlocking {
        val now = System.currentTimeMillis()
        val patient = PatientProfile(
            id = "p_del",
            name = "Test Patient",
            lastQualifyingCheckIn = now,
            createdAt = now
        )
        repo.upsertPatient(patient)
        repo.upsertMedicine(Medicine(id = "m_del", patientId = "p_del", name = "Med", dosage = "1 tab"))
        repo.upsertAlert(
            AlertLogItem(
                id = "al_del",
                patientId = "p_del",
                type = AlertType.MISSED_DOSE,
                timestamp = now,
                status = AlertDeliveryStatus.QUEUED,
                details = "Test"
            )
        )

        val archivedCount = AlertLifecycle.archiveAlertsForPatient(repo, "p_del")
        repo.deletePatientCascade("p_del")

        assertEquals(1, archivedCount)
        assertTrue(repo.getAllPatients().isEmpty())
        assertTrue(repo.getAllMedicines().isEmpty())
        assertTrue(AlertLifecycle.getActiveAlerts(repo.getAllAlerts(), repo.getAllPatients()).isEmpty())
    }

    @Test
    fun timedReminderPersistsOfflineWithoutAlteringDailySchedule() = runBlocking {
        val now = 1_700_000_000_000L
        val med = Medicine(
            id = "m_daily_keep",
            patientId = "p1",
            name = "Metformin",
            dosage = "500mg",
            scheduledTimes = listOf("08:00"),
            reminderMinutesBefore = 30
        )
        repo.upsertMedicine(med)

        val reminder = TimedReminder(
            id = "timed_test_1",
            patientId = "p1",
            medicineId = med.id,
            medicineName = "Metformin",
            dosage = "500mg",
            triggerAtMs = now + 5L * 60_000L,
            status = TimedReminderStatus.PENDING,
            createdAt = now
        )
        repo.upsertTimedReminder(reminder)

        val loaded = repo.getTimedReminder("timed_test_1")
        assertEquals(TimedReminderStatus.PENDING, loaded?.status)
        assertEquals("Metformin", loaded?.medicineName)

        // Confirming timed reminder never changes Medicine.scheduledTimes or reminderMinutesBefore
        repo.upsertTimedReminder(reminder.copy(status = TimedReminderStatus.TAKEN))
        val updatedMed = repo.getMedicine(med.id)
        assertEquals(listOf("08:00"), updatedMed?.scheduledTimes)
        assertEquals(30, updatedMed?.reminderMinutesBefore)
    }

    @Test
    fun voiceNoteRecorderPlayerFallsBackToTtsWhenMissingFile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val player = VoiceNoteRecorderPlayer(context)
        var fallbackReason = ""
        val played = player.playFile(
            path = "/nonexistent/path/missing_note.m4a",
            onFallbackNeeded = { reason -> fallbackReason = reason }
        )
        assertFalse(played)
        assertTrue(fallbackReason.isNotBlank())
        assertFalse(VoiceNoteRecorderPlayer.isVoiceNoteAvailable("/nonexistent/path/missing_note.m4a"))
    }

    @Test
    fun roomMigration4To5PreservesV4RowsAndAddsVoiceNoteAndTimedReminders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_4_5_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS medicines (
                            id TEXT NOT NULL PRIMARY KEY,
                            patientId TEXT NOT NULL,
                            name TEXT NOT NULL,
                            dosage TEXT NOT NULL,
                            instructions TEXT NOT NULL,
                            scheduledTimes TEXT NOT NULL,
                            startDate TEXT NOT NULL,
                            photoPath TEXT,
                            pillColor TEXT NOT NULL,
                            isActive INTEGER NOT NULL,
                            remind30MinBefore INTEGER NOT NULL,
                            remind5MinBefore INTEGER NOT NULL,
                            reminderMinutesBefore INTEGER NOT NULL,
                            alertAfter5MinMissed INTEGER NOT NULL,
                            totalStock INTEGER NOT NULL,
                            unitType TEXT NOT NULL,
                            lowStockThreshold INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO medicines VALUES ('med_v4','p1','Aspirin','75mg','After food','[\"08:00\"]','2026-01-01',NULL,'White',1,1,1,30,1,20,'tablets',5)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = factory.create(config)
        val sqliteDb = helper.writableDatabase
        CareDoseDatabase.MIGRATION_4_5.migrate(sqliteDb)

        sqliteDb.query("SELECT id, name, voiceNotePath FROM medicines WHERE id = 'med_v4'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Aspirin", c.getString(1))
            assertTrue(c.isNull(2))
        }
        sqliteDb.execSQL(
            "INSERT INTO timed_reminders VALUES ('tr1','p1','med_v4','Aspirin','75mg',1700000300000,'remind me',NULL,'PENDING',1700000000000)"
        )
        sqliteDb.query("SELECT id, medicineName FROM timed_reminders WHERE id = 'tr1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Aspirin", c.getString(1))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun permissionHealthHelperReturnsValidChecklistInRobolectric() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val health = PermissionHealthHelper.checkHealth(context)
        assertTrue(health.grantedCount in 0..6)
    }
}
