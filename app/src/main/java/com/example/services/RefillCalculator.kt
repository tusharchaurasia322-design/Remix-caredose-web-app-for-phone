package com.example.services

import com.example.data.model.AdherenceDayMetric
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.Medicine
import com.example.data.model.RefillEstimate
import java.util.Calendar
import java.util.Locale

object RefillCalculator {
    fun estimateRefill(med: Medicine, nowMillis: Long = System.currentTimeMillis()): RefillEstimate {
        val stock = med.totalStock.coerceAtLeast(0)
        val isLowStock = stock <= med.lowStockThreshold.coerceAtLeast(1)
        val dailyDoses = if (med.scheduledTimes.isNotEmpty()) med.scheduledTimes.size else 1
        val daysRemaining = if (dailyDoses > 0) stock / dailyDoses else 0

        val cal = IndiaTime.calendar(nowMillis).apply {
            add(Calendar.DAY_OF_YEAR, daysRemaining)
        }
        val formattedDueDate = IndiaTime.format("MMM d, yyyy", cal.timeInMillis, Locale.US)
        val isUrgentRefill = stock == 0 || daysRemaining <= 3

        return RefillEstimate(
            stock = stock,
            isLowStock = isLowStock,
            dailyDoses = dailyDoses,
            daysRemaining = daysRemaining,
            formattedDueDate = formattedDueDate,
            isUrgentRefill = isUrgentRefill
        )
    }

    fun computeLast7DaysAdherence(
        doseEvents: List<DoseEvent>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AdherenceDayMetric> {
        val result = mutableListOf<AdherenceDayMetric>()

        for (i in 6 downTo 0) {
            val cal = IndiaTime.calendar(nowMillis).apply {
                add(Calendar.DAY_OF_YEAR, -i)
            }
            val dateKey = IndiaTime.dateKey(cal.timeInMillis)
            val dayLabel = if (i == 0) "Today" else IndiaTime.format("EEE M/d", cal.timeInMillis, Locale.US)

            val dayEvents = doseEvents.filter { IndiaTime.dateKey(it.scheduledTime) == dateKey }
            val confirmed = dayEvents.count { it.status == DoseStatus.CONFIRMED_YES }
            val missed = dayEvents.count {
                it.status == DoseStatus.MISSED || it.status == DoseStatus.CONFIRMED_NO
            }
            val total = confirmed + missed
            val rate = if (total > 0) Math.round((confirmed.toFloat() / total) * 100f) else 0

            result.add(
                AdherenceDayMetric(
                    dateKey = dateKey,
                    dayLabel = dayLabel,
                    confirmed = confirmed,
                    missed = missed,
                    total = total,
                    adherenceRate = rate
                )
            )
        }
        return result
    }
}
