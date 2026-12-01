package com.example.services

import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.Medicine
import java.util.Calendar

enum class DoseReminderType {
    EARLY,
    ONE_MIN,
    DUE
}

object EarlyReminderScheduler {

    const val CATCH_UP_WINDOW_MS = 30L * 60_000L
    const val ONE_MIN_BEFORE_MS = 60_000L
    const val MISSED_GRACE_MS = 30L * 60_000L

    fun buildReminderKey(
        medicineId: String,
        scheduledTimeMs: Long,
        type: DoseReminderType
    ): String {
        val dateStr = IndiaTime.dateKey(scheduledTimeMs)
        val slotStr = IndiaTime.formatHHmm(scheduledTimeMs)
        return "${medicineId}_${dateStr}_${slotStr}_${type.name}"
    }

    /**
     * Parses canonical "HH:mm" in India Standard Time (Asia/Kolkata).
     * If [scheduleNextIfPastToday] is true and today's occurrence is already strictly in the past
     * ([nowMs] > today's slot), advances to tomorrow so newly saved medicines never fire immediate MISSED alerts.
     */
    fun computeScheduledTimeMs(
        hhmm: String,
        nowMs: Long,
        scheduleNextIfPastToday: Boolean = false
    ): Long {
        val parts = hhmm.trim().split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val cal = IndiaTime.calendar(nowMs).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (scheduleNextIfPastToday && cal.timeInMillis < nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun isTimePastToday(
        hhmm: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = computeScheduledTimeMs(hhmm, nowMs, scheduleNextIfPastToday = false) < nowMs

    /**
     * Evaluates EARLY (scheduled - earlyMinutes), ONE_MIN (scheduled - 1 min), and DUE (scheduled)
     * using real epoch Date/Calendar comparisons in local time and a 30-minute catch-up window.
     * Tracks daily idempotency via `${medicineId}_${date}_${type}` in [firedKeys].
     */
    fun evaluateDueReminders(
        dose: DoseEvent,
        med: Medicine,
        nowMs: Long,
        firedKeys: MutableSet<String>
    ): List<DoseReminderType> {
        if (!med.isActive || dose.status != DoseStatus.PENDING) return emptyList()
        val triggered = mutableListOf<DoseReminderType>()

        val earlyMin = (med.reminderMinutesBefore ?: 0).coerceAtLeast(0)
        if (earlyMin > 0) {
            val earlyTriggerAt = dose.scheduledTime - earlyMin.toLong() * 60_000L
            val earlyDelta = nowMs - earlyTriggerAt
            val earlyKey = buildReminderKey(med.id, dose.scheduledTime, DoseReminderType.EARLY)
            if (earlyDelta in 0L until CATCH_UP_WINDOW_MS && earlyKey !in firedKeys) {
                firedKeys.add(earlyKey)
                triggered.add(DoseReminderType.EARLY)
            }
        }

        // 1-minute-before reminder
        val oneMinTriggerAt = dose.scheduledTime - ONE_MIN_BEFORE_MS
        val oneMinDelta = nowMs - oneMinTriggerAt
        val oneMinKey = buildReminderKey(med.id, dose.scheduledTime, DoseReminderType.ONE_MIN)
        if (oneMinDelta in 0L until CATCH_UP_WINDOW_MS && oneMinKey !in firedKeys) {
            firedKeys.add(oneMinKey)
            triggered.add(DoseReminderType.ONE_MIN)
        }

        // DUE reminder (including 30-minute catch-up grace window when app opens late)
        val dueDelta = nowMs - dose.scheduledTime
        val dueKey = buildReminderKey(med.id, dose.scheduledTime, DoseReminderType.DUE)
        if (dueDelta in 0L until CATCH_UP_WINDOW_MS && dueKey !in firedKeys) {
            firedKeys.add(dueKey)
            triggered.add(DoseReminderType.DUE)
        }

        return triggered
    }

    /**
     * Returns true ONLY after the 30-minute grace period has passed since [dose.scheduledTime].
     */
    fun shouldMarkMissedAfterGrace(
        dose: DoseEvent,
        med: Medicine,
        nowMs: Long
    ): Boolean {
        if (!med.isActive || !med.alertAfter5MinMissed) return false
        if (dose.status != DoseStatus.PENDING) return false
        return (nowMs - dose.scheduledTime) >= MISSED_GRACE_MS
    }

    /**
     * Backwards-compatible single-check helper used by unit tests and SelfTestRunner Check 10.
     */
    fun shouldFireEarlyReminder(
        dose: DoseEvent,
        med: Medicine,
        nowMs: Long,
        firedEarlyIds: MutableSet<String>
    ): Boolean {
        if (!med.isActive || dose.status != DoseStatus.PENDING) return false
        if (dose.id in firedEarlyIds) return false
        val leadMinutes = (med.reminderMinutesBefore ?: 0).coerceAtLeast(0)
        if (leadMinutes <= 0) return false

        val leadMs = leadMinutes.toLong() * 60_000L
        val triggerAtMs = dose.scheduledTime - leadMs
        val delta = nowMs - triggerAtMs
        if (delta in 0L until CATCH_UP_WINDOW_MS && nowMs < dose.scheduledTime) {
            firedEarlyIds.add(dose.id)
            return true
        }
        return false
    }
}
