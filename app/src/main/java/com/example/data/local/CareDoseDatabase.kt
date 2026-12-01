package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PatientEntity::class,
        MyProfileEntity::class,
        GuardianEntity::class,
        MedicineEntity::class,
        DoseEventEntity::class,
        AlertLogEntity::class,
        PairingEntity::class,
        VoiceActionEntity::class,
        TimedReminderEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(CareDoseConverters::class)
abstract class CareDoseDatabase : RoomDatabase() {
    abstract fun careDoseDao(): CareDoseDao

    companion object {
        @Volatile
        private var INSTANCE: CareDoseDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE patients ADD COLUMN condition TEXT")
                db.execSQL("ALTER TABLE patients ADD COLUMN disabilities TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE patients ADD COLUMN disabilityOther TEXT")
                db.execSQL("ALTER TABLE patients ADD COLUMN age INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `my_profile` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `profileId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `age` INTEGER,
                        `dob` TEXT,
                        `phone` TEXT,
                        `relationship` TEXT,
                        `condition` TEXT,
                        `disabilities` TEXT NOT NULL,
                        `disabilityOther` TEXT,
                        `preferredLanguage` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pairings` (
                        `pairingId` TEXT NOT NULL PRIMARY KEY,
                        `peerRole` TEXT NOT NULL,
                        `peerName` TEXT NOT NULL,
                        `peerPhone` TEXT,
                        `peerRelationship` TEXT,
                        `peerProfileId` TEXT NOT NULL,
                        `peerUid` TEXT NOT NULL,
                        `peerPublicKey` TEXT NOT NULL,
                        `sharedSecretBase64` TEXT,
                        `status` TEXT NOT NULL,
                        `linkedPatientId` TEXT,
                        `sasCode` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `voice_actions` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `patientId` TEXT NOT NULL,
                        `assistantName` TEXT NOT NULL,
                        `heardText` TEXT NOT NULL,
                        `intent` TEXT NOT NULL,
                        `replyText` TEXT NOT NULL,
                        `outcomeSummary` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN voiceNotePath TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `timed_reminders` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `patientId` TEXT NOT NULL,
                        `medicineId` TEXT,
                        `medicineName` TEXT NOT NULL,
                        `dosage` TEXT NOT NULL,
                        `triggerAtMs` INTEGER NOT NULL,
                        `originalPhrase` TEXT NOT NULL,
                        `voiceNotePath` TEXT,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): CareDoseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CareDoseDatabase::class.java,
                    "caredose_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
