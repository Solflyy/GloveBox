package com.diolog.tracker.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.diolog.tracker.MainActivity
import com.diolog.tracker.data.DioDatabase
import com.diolog.tracker.data.SettingsRepository
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.MileageCalculator
import com.diolog.tracker.domain.MileageHealthStatus
import com.diolog.tracker.domain.ReminderUrgency
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

object NotificationHelper {

    const val CHANNEL_REMINDERS = "diolog_reminders"
    private const val NOTIF_ID_SERVICE = 1001
    private const val NOTIF_ID_PUC = 1002
    private const val NOTIF_ID_FUEL = 1003
    private const val NOTIF_ID_MILEAGE = 1004
    private const val NOTIF_ID_INSURANCE = 1005
    private const val NOTIF_ID_TEST = 1099

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Service, PUC & Fuel Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Periodic alerts for Honda Dio service, pollution test (PUC), and fuel log check-ins"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    suspend fun evaluateAndNotify(context: Context, forceCheck: Boolean = false) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val settingsRepo = SettingsRepository(context)
        val settings = settingsRepo.getCurrent()
        if (!settings.notificationsEnabled) return

        val db = DioDatabase.getInstance(context)
        val fuels = db.fuelDao().getAllAsc()
        val latestService = db.serviceDao().getLatest()
        val latestPuc = db.pucDao().getLatest()
        val documents = db.documentDao().getAll()

        val summary = MileageCalculator.calculateDashboard(
            fuelEntries = fuels,
            serviceRecords = listOfNotNull(latestService),
            pucRecords = listOfNotNull(latestPuc),
            settings = settings
        )
        val brain = BikeBrainEngine.analyzeBrain(
            fuelEntries = fuels,
            documents = documents,
            summary = summary,
            settings = settings
        )

        val todayStr = LocalDate.now().toString()
        val signatureParts = mutableListOf<String>()

        // 1. Service reminder
        val svc = summary.serviceStatus
        if (svc.hasBaseline && svc.urgency != ReminderUrgency.OK) {
            val kmLeft = svc.kmLeftForNextService.roundToInt()
            val daysLeft = svc.daysLeftForNextService ?: 0L
            val title = if (svc.urgency == ReminderUrgency.OVERDUE) {
                "${settings.bikeName} Service Overdue"
            } else {
                "${settings.bikeName} Service Due Soon"
            }
            val body = buildString {
                append("Traveled ${svc.traveledSinceServiceKm.roundToInt()} km since last service. ")
                if (kmLeft <= 0) append("Overdue by ${abs(kmLeft)} km")
                else append("$kmLeft km left")
                append(" • ")
                if (daysLeft <= 0) append("${abs(daysLeft)} days overdue")
                else append("$daysLeft days left")
            }
            val milestoneBucket = if (svc.urgency == ReminderUrgency.OVERDUE) "OVERDUE_$todayStr" else "SOON_${kmLeft / 100}_${daysLeft / 3}"
            val sig = "SVC:$milestoneBucket"
            signatureParts.add(sig)
            if (forceCheck || !settings.lastNotificationSignature.contains(sig)) {
                postNotification(context, NOTIF_ID_SERVICE, title, body)
            }
        }

        // 2. PUC reminder
        val puc = summary.pucStatus
        if (puc.hasBaseline && puc.urgency != ReminderUrgency.OK) {
            val daysLeft = puc.daysLeftForNextPuc ?: 0L
            val title = if (puc.urgency == ReminderUrgency.OVERDUE) {
                "${settings.bikeName} Pollution (PUC) Expired"
            } else {
                "${settings.bikeName} PUC Test Due Soon"
            }
            val body = if (daysLeft <= 0) {
                "Your PUC test expired ${abs(daysLeft)} day(s) ago. Renew soon to avoid fines."
            } else {
                "$daysLeft day(s) left for your next pollution test."
            }
            val sig = "PUC:${if (daysLeft <= 0) "EXP_$todayStr" else "DAYS_$daysLeft"}"
            signatureParts.add(sig)
            if (forceCheck || !settings.lastNotificationSignature.contains(sig)) {
                postNotification(context, NOTIF_ID_PUC, title, body)
            }
        }

        // 3. Insurance expiry reminder (from Dickey Vault)
        val insDays = brain.dickeyVault.insuranceDaysLeft
        if (insDays != null && brain.dickeyVault.insuranceUrgency != ReminderUrgency.OK) {
            val title = if (insDays <= 0) {
                "${settings.bikeName} Insurance Expired!"
            } else {
                "${settings.bikeName} Insurance Expiring Soon"
            }
            val body = if (insDays <= 0) {
                "Your insurance expired ${abs(insDays)} day(s) ago. Renew right away."
            } else {
                "$insDays day(s) left before your motor insurance expires."
            }
            val sig = "INS:${if (insDays <= 0) "EXP_$todayStr" else "DAYS_$insDays"}"
            signatureParts.add(sig)
            if (forceCheck || !settings.lastNotificationSignature.contains(sig)) {
                postNotification(context, NOTIF_ID_INSURANCE, title, body)
            }
        }

        // 4. Mileage drop alert
        val health = summary.mileageHealth
        if (health.status == MileageHealthStatus.DROPPING_ALERT && fuels.isNotEmpty()) {
            val sig = "MIL:${fuels.last().id}"
            signatureParts.add(sig)
            if (forceCheck || !settings.lastNotificationSignature.contains(sig)) {
                postNotification(
                    context,
                    NOTIF_ID_MILEAGE,
                    "${settings.bikeName}: ${health.headline}",
                    health.advice
                )
            }
        }

        // 4. Periodic fuel log check-in (if enabled and no fuel logged for N days)
        if (settings.fuelInactivityReminderDays > 0 && fuels.isNotEmpty()) {
            val lastFuelDate = Instant.ofEpochMilli(fuels.last().timestampMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            val daysSinceLastFuel = ChronoUnit.DAYS.between(lastFuelDate, LocalDate.now())
            if (daysSinceLastFuel >= settings.fuelInactivityReminderDays) {
                val sig = "FUEL:${daysSinceLastFuel / 7}"
                signatureParts.add(sig)
                if (forceCheck || !settings.lastNotificationSignature.contains(sig)) {
                    postNotification(
                        context,
                        NOTIF_ID_FUEL,
                        "Time to log ${settings.bikeName} fuel?",
                        "It's been $daysSinceLastFuel days since your last fuel entry. Snap your odometer or UPI screenshot!"
                    )
                }
            }
        }

        val combinedSig = signatureParts.joinToString("|")
        if (combinedSig.isNotEmpty() && combinedSig != settings.lastNotificationSignature) {
            settingsRepo.updateSettings { it.copy(lastNotificationSignature = combinedSig) }
        }
    }

    fun sendTestNotification(context: Context, bikeName: String) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return
        postNotification(
            context,
            NOTIF_ID_TEST,
            "$bikeName Reminders Active",
            "You'll receive timely alerts for next service KM/days and pollution (PUC) test due dates."
        )
    }

    private fun postNotification(context: Context, id: Int, title: String, body: String) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }
}
