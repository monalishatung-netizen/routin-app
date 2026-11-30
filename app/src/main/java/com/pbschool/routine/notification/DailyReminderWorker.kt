package com.pbschool.routine.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.pbschool.routine.database.AppDatabase
import com.pbschool.routine.utils.TimeUtils
import java.util.concurrent.TimeUnit

/**
 * WorkManager background worker that posts an offline local reminder for the School Admin (HT/TIC)
 * to check teacher attendance and finalize substitutes for the current school day.
 */
class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val profile = db.schoolProfileDao().getProfile() ?: return Result.success()
        if (!profile.isSetupComplete) return Result.success()

        val todayName = TimeUtils.currentDayFullName()
        val isWorkingDay = db.schoolProfileDao().getWorkingDays()
            .any { it.dayName.equals(todayName, ignoreCase = true) && it.isWorkingDay }

        if (!isWorkingDay) return Result.success()

        val channelId = "pb_school_daily_reminders"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Daily School Routine Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle("${profile.schoolName} — Daily Routine Check")
            .setContentText("Hello ${profile.headName} (${profile.headDesignation.label}), review teacher attendance and substitutes for $todayName.")
            .setAutoCancel(true)
            .build()

        runCatching {
            manager.notify(1001, notification)
        }

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "pb_school_daily_reminder"

        fun scheduleDailyReminder(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
