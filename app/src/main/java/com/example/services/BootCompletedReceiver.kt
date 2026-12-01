package com.example.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.CareDoseDatabase
import com.example.data.local.CareDoseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action.orEmpty()
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val repo = CareDoseRepository(CareDoseDatabase.getInstance(appContext).careDoseDao())
                val now = System.currentTimeMillis()
                ReminderAlarmScheduler.scheduleAllUpcomingAlarms(
                    context = appContext,
                    medicines = repo.getAllMedicines(),
                    doses = repo.getAllDoses(),
                    nowMs = now
                )
                ReminderAlarmScheduler.scheduleAllTimedReminders(
                    context = appContext,
                    reminders = repo.getAllTimedReminders(),
                    nowMs = now
                )
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
