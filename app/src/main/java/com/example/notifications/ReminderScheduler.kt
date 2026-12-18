package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.model.NotificationPreferences
import java.util.concurrent.TimeUnit

object ReminderChannels {
    const val CHANNEL_NUTRITION = "analyst_food_reminders"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_NUTRITION,
                "Rappels nutritionnels Analyst Food",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Rappels pour vos repas, hydratation, pesée et bilans quotidiens."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }
}

class NutritionReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_REMINDER_KIND) ?: return Result.success()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        ReminderChannels.ensureChannels(applicationContext)

        val (title, body, notifId) = when (kind) {
            KIND_MEAL -> Triple(
                "C'est l'heure de noter votre repas",
                "Prenez une photo rapide avec le Scanner IA pour suivre vos calories estimées.",
                1001
            )
            KIND_WATER -> Triple(
                "Pause hydratation",
                "Pensez à boire un verre d'eau et à l'ajouter sur votre tableau de bord.",
                1002
            )
            KIND_WEIGHT -> Triple(
                "Suivi de votre progression",
                "Enregistrez votre poids du jour pour visualiser votre courbe hebdomadaire.",
                1003
            )
            KIND_SUMMARY -> Triple(
                "Résumé nutritionnel du soir",
                "Consultez votre bilan calorique et vos macronutriments dans Analyst Food.",
                1004
            )
            else -> Triple(
                "Bravo pour votre régularité !",
                "Chaque repas équilibré vous rapproche un peu plus de votre objectif.",
                1005
            )
        }

        val notification = NotificationCompat.Builder(applicationContext, ReminderChannels.CHANNEL_NUTRITION)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(notifId, notification)
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_KIND = "reminder_kind"
        const val KIND_MEAL = "meal"
        const val KIND_WATER = "water"
        const val KIND_WEIGHT = "weight"
        const val KIND_SUMMARY = "summary"
        const val KIND_ENCOURAGEMENT = "encouragement"
    }
}

object ReminderScheduler {
    fun syncReminders(context: Context, prefs: NotificationPreferences) {
        ReminderChannels.ensureChannels(context)
        val wm = WorkManager.getInstance(context.applicationContext)

        scheduleOrCancel(
            wm = wm,
            uniqueName = "af_reminder_meal",
            enabled = prefs.mealRemindersEnabled,
            kind = NutritionReminderWorker.KIND_MEAL,
            intervalHours = 6L,
            initialDelayMinutes = 180L
        )
        scheduleOrCancel(
            wm = wm,
            uniqueName = "af_reminder_water",
            enabled = prefs.waterRemindersEnabled,
            kind = NutritionReminderWorker.KIND_WATER,
            intervalHours = 3L,
            initialDelayMinutes = 90L
        )
        scheduleOrCancel(
            wm = wm,
            uniqueName = "af_reminder_weight",
            enabled = prefs.weightRemindersEnabled,
            kind = NutritionReminderWorker.KIND_WEIGHT,
            intervalHours = 24L,
            initialDelayMinutes = 720L
        )
        scheduleOrCancel(
            wm = wm,
            uniqueName = "af_reminder_summary",
            enabled = prefs.dailySummaryEnabled,
            kind = NutritionReminderWorker.KIND_SUMMARY,
            intervalHours = 24L,
            initialDelayMinutes = 600L
        )
        scheduleOrCancel(
            wm = wm,
            uniqueName = "af_reminder_encouragement",
            enabled = prefs.encouragementEnabled,
            kind = NutritionReminderWorker.KIND_ENCOURAGEMENT,
            intervalHours = 24L,
            initialDelayMinutes = 480L
        )
    }

    private fun scheduleOrCancel(
        wm: WorkManager,
        uniqueName: String,
        enabled: Boolean,
        kind: String,
        intervalHours: Long,
        initialDelayMinutes: Long
    ) {
        if (!enabled) {
            wm.cancelUniqueWork(uniqueName)
            return
        }
        val request = PeriodicWorkRequestBuilder<NutritionReminderWorker>(intervalHours, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setInputData(workDataOf(NutritionReminderWorker.KEY_REMINDER_KIND to kind))
            .build()

        wm.enqueueUniquePeriodicWork(
            uniqueName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
