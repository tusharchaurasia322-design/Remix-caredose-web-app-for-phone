package com.example.services

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.AlarmManagerCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class PermissionHealthState(
    val microphoneGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val exactAlarmsGranted: Boolean = true,
    val fullScreenIntentGranted: Boolean = true,
    val overlayGranted: Boolean = false,
    val batteryUnrestricted: Boolean = true
) {
    val hasCriticalReminderGap: Boolean
        get() = !notificationsGranted || !exactAlarmsGranted || !fullScreenIntentGranted

    val grantedCount: Int
        get() = listOf(
            microphoneGranted,
            notificationsGranted,
            exactAlarmsGranted,
            fullScreenIntentGranted,
            overlayGranted,
            batteryUnrestricted
        ).count { it }
}

object PermissionHealthHelper {

    fun checkHealth(context: Context): PermissionHealthState {
        val appContext = context.applicationContext
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val runtimeNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val notificationsEnabled = runtimeNotifGranted && NotificationManagerCompat.from(appContext).areNotificationsEnabled()

        val exactAlarms = runCatching {
            val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            if (am == null) false else AlarmManagerCompat.canScheduleExactAlarms(am)
        }.getOrDefault(Build.VERSION.SDK_INT < Build.VERSION_CODES.S)

        val fullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.canUseFullScreenIntent() ?: true
            }.getOrDefault(true)
        } else {
            true
        }

        val overlay = runCatching {
            Settings.canDrawOverlays(appContext)
        }.getOrDefault(false)

        val batteryIgnored = runCatching {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
        }.getOrDefault(false)

        return PermissionHealthState(
            microphoneGranted = micGranted,
            notificationsGranted = notificationsEnabled,
            exactAlarmsGranted = exactAlarms,
            fullScreenIntentGranted = fullScreen,
            overlayGranted = overlay,
            batteryUnrestricted = batteryIgnored
        )
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchWithAppDetailsFallback(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            appDetailsIntent(context)
        }
        launchWithAppDetailsFallback(context, intent)
    }

    fun openFullScreenIntentSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        launchWithAppDetailsFallback(context, intent)
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchWithAppDetailsFallback(context, intent)
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimizationSettings(context: Context) {
        val requestIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(requestIntent); true }.getOrDefault(false)
        if (!launched) {
            val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            launchWithAppDetailsFallback(context, listIntent)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        runCatching { context.startActivity(appDetailsIntent(context)) }
    }

    private fun appDetailsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun launchWithAppDetailsFallback(context: Context, primary: Intent) {
        val ok = runCatching { context.startActivity(primary); true }.getOrDefault(false)
        if (!ok) {
            runCatching { context.startActivity(appDetailsIntent(context)) }
        }
    }
}
