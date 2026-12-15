package com.diolog.tracker.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import com.diolog.tracker.MainActivity
import com.diolog.tracker.R
import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.data.BikeDocument
import com.diolog.tracker.data.DioDatabase
import com.diolog.tracker.data.SettingsRepository
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.DashboardSummary
import com.diolog.tracker.domain.MileageCalculator
import com.diolog.tracker.domain.ReminderUrgency
import com.diolog.tracker.domain.SmartBrainSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object WidgetRoutes {
    const val EXTRA_ROUTE = "glovebox_widget_route"
    const val ROUTE_HOME = "home"
    const val ROUTE_ADD_FUEL = "add_fuel"
    const val ROUTE_SERVICE = "service"
    const val ROUTE_DICKEY = "dickey"
}

enum class WidgetCategory(val label: String) {
    ALL("All"),
    FUEL("Fuel & Mileage"),
    SERVICE("Service & Reminders"),
    DICKEY("Dickey & Docs"),
    QUICK("Quick Brain")
}

data class WidgetCatalogItem(
    val id: String,
    val title: String,
    val category: WidgetCategory,
    val sizeLabel: String,
    val description: String,
    val providerClass: Class<out AppWidgetProvider>
)

object GloveBoxWidgetCatalog {
    val items = listOf(
        WidgetCatalogItem(
            id = "fuel",
            title = "Fuel & Mileage Tracker",
            category = WidgetCategory.FUEL,
            sizeLabel = "4×2",
            description = "Android 15 adaptive widget with brand badge, km/L mileage, tank gauge, odometer, and 1-tap + Log Fuel.",
            providerClass = GloveBoxMileageWidgetProvider::class.java
        ),
        WidgetCatalogItem(
            id = "service",
            title = "Service & PUC Countdown",
            category = WidgetCategory.SERVICE,
            sizeLabel = "4×2",
            description = "Live service interval track, KM traveled, next due distance/days, and PUC countdown.",
            providerClass = GloveBoxServiceWidgetProvider::class.java
        ),
        WidgetCatalogItem(
            id = "dickey",
            title = "Dickey Vault Readiness",
            category = WidgetCategory.DICKEY,
            sizeLabel = "4×2",
            description = "Shows RC, Insurance, PUC & Licence status badges with text labels for instant traffic-check access.",
            providerClass = GloveBoxDickeyWidgetProvider::class.java
        ),
        WidgetCatalogItem(
            id = "compact",
            title = "Smart Brain & Quick Scan",
            category = WidgetCategory.QUICK,
            sizeLabel = "2×2",
            description = "Compact tile with your top priority bike alert and instant Scan Meter / UPI shortcut.",
            providerClass = GloveBoxCompactWidgetProvider::class.java
        )
    )

    fun requestPin(context: Context, providerClass: Class<out AppWidgetProvider>): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, providerClass)
        return manager.requestPinAppWidget(provider, null, null)
    }
}

object GloveBoxWidgetUpdater {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAllWidgetsAsync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            updateAllWidgetsSuspend(appContext)
        }
    }

    suspend fun updateAllWidgetsSuspend(context: Context) {
        val db = DioDatabase.getInstance(context)
        val settings = SettingsRepository(context).getCurrent()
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

        val manager = AppWidgetManager.getInstance(context)

        updateFuelWidgets(context, manager, settings, summary, brain)
        updateServiceWidgets(context, manager, settings, summary)
        updateDickeyWidgets(context, manager, settings, brain)
        updateCompactWidgets(context, manager, settings, summary, brain)
    }

    private fun launchIntent(context: Context, route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(WidgetRoutes.EXTRA_ROUTE, route)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pushAndroid15Preview(
        context: Context,
        manager: AppWidgetManager,
        providerClass: Class<out AppWidgetProvider>,
        views: RemoteViews
    ) {
        if (Build.VERSION.SDK_INT >= 35) {
            runCatching {
                manager.setWidgetPreview(
                    ComponentName(context, providerClass),
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                    views
                )
            }
        }
    }

    private fun buildFuelViews(
        context: Context,
        settings: AppSettings,
        summary: DashboardSummary,
        brain: SmartBrainSummary
    ): RemoteViews {
        val avgStr = summary.averageMileageKmPerL?.let { String.format(Locale.US, "%.1f km/L", it) }
            ?: summary.lastMileageKmPerL?.let { String.format(Locale.US, "%.1f km/L", it) }
            ?: "-- km/L"
        val rangeStr = if (summary.totalFills > 0) "~${brain.estimatedFullTankRangeKm.roundToInt()} km" else "Add fuel"
        val odoStr = if (summary.latestOdometerKm > 0) "${summary.latestOdometerKm.roundToInt()} km" else "--"
        val monthStr = "₹${summary.thisMonthSpendInr.roundToInt()}"

        val tankProgress = if (summary.totalFills > 0 && brain.nextSafeRefuelOdoKm != null && brain.estimatedFullTankRangeKm > 0.0) {
            val remaining = (brain.nextSafeRefuelOdoKm - summary.latestOdometerKm).coerceIn(0.0, brain.estimatedFullTankRangeKm)
            ((remaining / brain.estimatedFullTankRangeKm) * 100.0).roundToInt().coerceIn(8, 100)
        } else 0

        return RemoteViews(context.packageName, R.layout.widget_fuel_mileage).apply {
            setTextViewText(R.id.widget_fuel_bike, settings.bikeName)
            setTextViewText(R.id.widget_fuel_avg, avgStr)
            setTextViewText(R.id.widget_fuel_range, rangeStr)
            setProgressBar(R.id.widget_fuel_progress, 100, tankProgress, false)
            setTextViewText(R.id.widget_fuel_footer, "Odo: $odoStr • Month: $monthStr")
            setOnClickPendingIntent(R.id.widget_root_fuel, launchIntent(context, WidgetRoutes.ROUTE_HOME, 201))
            setOnClickPendingIntent(R.id.widget_fuel_action, launchIntent(context, WidgetRoutes.ROUTE_ADD_FUEL, 202))
        }
    }

    private fun updateFuelWidgets(
        context: Context,
        manager: AppWidgetManager,
        settings: AppSettings,
        summary: DashboardSummary,
        brain: SmartBrainSummary
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, GloveBoxMileageWidgetProvider::class.java))
        val views = buildFuelViews(context, settings, summary, brain)
        pushAndroid15Preview(context, manager, GloveBoxMileageWidgetProvider::class.java, views)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun buildServiceViews(
        context: Context,
        settings: AppSettings,
        summary: DashboardSummary
    ): RemoteViews {
        val svc = summary.serviceStatus
        val puc = summary.pucStatus
        val progress = if (svc.hasBaseline && settings.serviceIntervalKm > 0) {
            ((svc.traveledSinceServiceKm / settings.serviceIntervalKm.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0

        val badgeText = when (svc.urgency) {
            ReminderUrgency.UNSET -> "Set Service"
            ReminderUrgency.OK -> "On Track"
            ReminderUrgency.DUE_SOON -> "Due Soon"
            ReminderUrgency.OVERDUE -> "Overdue!"
        }
        val badgeColor = when (svc.urgency) {
            ReminderUrgency.OK -> Color.parseColor("#22C55E")
            ReminderUrgency.DUE_SOON -> Color.parseColor("#F5B942")
            ReminderUrgency.OVERDUE -> Color.parseColor("#F47732")
            ReminderUrgency.UNSET -> Color.parseColor("#EBD2AA")
        }

        val traveledStr = if (svc.hasBaseline) "${svc.traveledSinceServiceKm.roundToInt()} km" else "-- km"
        val svcLeftStr = if (!svc.hasBaseline) {
            "${settings.serviceIntervalKm} km"
        } else {
            val km = svc.kmLeftForNextService.roundToInt()
            val d = svc.daysLeftForNextService ?: 0L
            if (km <= 0 || d <= 0L) "Overdue" else "$km km / ${d}d"
        }
        val pucStr = when {
            !puc.hasBaseline -> "Not set"
            (puc.daysLeftForNextPuc ?: 0L) < 0L -> "Expired"
            else -> "${puc.daysLeftForNextPuc}d"
        }
        val pucColor = when (puc.urgency) {
            ReminderUrgency.OK -> Color.parseColor("#22C55E")
            ReminderUrgency.DUE_SOON -> Color.parseColor("#F5B942")
            ReminderUrgency.OVERDUE -> Color.parseColor("#EF4444")
            ReminderUrgency.UNSET -> Color.parseColor("#A8A19A")
        }

        return RemoteViews(context.packageName, R.layout.widget_service_reminders).apply {
            setTextViewText(R.id.widget_svc_title, "${settings.bikeName} • Service")
            setTextViewText(R.id.widget_svc_badge, badgeText)
            setTextColor(R.id.widget_svc_badge, badgeColor)
            setProgressBar(R.id.widget_svc_progress, 100, progress, false)
            setTextViewText(R.id.widget_svc_traveled, traveledStr)
            setTextViewText(R.id.widget_svc_left, svcLeftStr)
            setTextViewText(R.id.widget_svc_puc, pucStr)
            setTextColor(R.id.widget_svc_puc, pucColor)
            setOnClickPendingIntent(R.id.widget_root_service, launchIntent(context, WidgetRoutes.ROUTE_SERVICE, 203))
        }
    }

    private fun updateServiceWidgets(
        context: Context,
        manager: AppWidgetManager,
        settings: AppSettings,
        summary: DashboardSummary
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, GloveBoxServiceWidgetProvider::class.java))
        val views = buildServiceViews(context, settings, summary)
        pushAndroid15Preview(context, manager, GloveBoxServiceWidgetProvider::class.java, views)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun buildDickeyViews(
        context: Context,
        settings: AppSettings,
        brain: SmartBrainSummary
    ): RemoteViews {
        val vault = brain.dickeyVault
        val byType = vault.statuses.associateBy { it.docType }

        fun colorFor(type: String): Int {
            return when (byType[type]?.urgency) {
                ReminderUrgency.OK -> Color.parseColor("#22C55E")
                ReminderUrgency.DUE_SOON -> Color.parseColor("#F5B942")
                ReminderUrgency.OVERDUE -> Color.parseColor("#EF4444")
                else -> Color.parseColor("#A8A19A")
            }
        }

        fun statusFor(type: String): String {
            val st = byType[type] ?: return "Add"
            val d = st.daysLeft
            return when (st.urgency) {
                ReminderUrgency.UNSET -> "Add"
                ReminderUrgency.OK -> if (d != null) "${d}d" else "Ready"
                ReminderUrgency.DUE_SOON -> if (d != null) "${d}d" else "Soon"
                ReminderUrgency.OVERDUE -> if (d != null) "${abs(d)}d!" else "Expired"
            }
        }

        val regLine = buildString {
            append(settings.bikeName)
            if (settings.regNumber.isNotBlank()) append(" • ${settings.regNumber}")
        }

        return RemoteViews(context.packageName, R.layout.widget_dickey_vault).apply {
            setTextViewText(R.id.widget_dickey_count, "${vault.essentialReadyCount}/${vault.totalEssentialCount} Ready")
            setTextViewText(R.id.widget_dickey_reg, regLine)
            setTextColor(R.id.widget_dickey_rc, colorFor(BikeDocument.TYPE_RC))
            setTextViewText(R.id.widget_dickey_rc_status, statusFor(BikeDocument.TYPE_RC))
            setTextColor(R.id.widget_dickey_ins, colorFor(BikeDocument.TYPE_INSURANCE))
            setTextViewText(R.id.widget_dickey_ins_status, statusFor(BikeDocument.TYPE_INSURANCE))
            setTextColor(R.id.widget_dickey_puc, colorFor(BikeDocument.TYPE_PUC))
            setTextViewText(R.id.widget_dickey_puc_status, statusFor(BikeDocument.TYPE_PUC))
            setTextColor(R.id.widget_dickey_dl, colorFor(BikeDocument.TYPE_LICENCE))
            setTextViewText(R.id.widget_dickey_dl_status, statusFor(BikeDocument.TYPE_LICENCE))
            setOnClickPendingIntent(R.id.widget_root_dickey, launchIntent(context, WidgetRoutes.ROUTE_DICKEY, 204))
        }
    }

    private fun updateDickeyWidgets(
        context: Context,
        manager: AppWidgetManager,
        settings: AppSettings,
        brain: SmartBrainSummary
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, GloveBoxDickeyWidgetProvider::class.java))
        val views = buildDickeyViews(context, settings, brain)
        pushAndroid15Preview(context, manager, GloveBoxDickeyWidgetProvider::class.java, views)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun buildCompactViews(
        context: Context,
        settings: AppSettings,
        summary: DashboardSummary,
        brain: SmartBrainSummary
    ): RemoteViews {
        val mileageStr = summary.averageMileageKmPerL?.let { String.format(Locale.US, "%.1f km/L", it) }
            ?: if (summary.latestOdometerKm > 0) "${summary.latestOdometerKm.roundToInt()} km" else "Tap Scan"

        return RemoteViews(context.packageName, R.layout.widget_compact_brain).apply {
            setTextViewText(R.id.widget_compact_bike, settings.bikeName)
            setTextViewText(R.id.widget_compact_headline, brain.headline)
            setTextViewText(R.id.widget_compact_sub, "$mileageStr • ${brain.dickeyVault.essentialReadyCount}/4 Docs")
            setOnClickPendingIntent(R.id.widget_root_compact, launchIntent(context, WidgetRoutes.ROUTE_HOME, 205))
            setOnClickPendingIntent(R.id.widget_compact_scan, launchIntent(context, WidgetRoutes.ROUTE_ADD_FUEL, 206))
        }
    }

    private fun updateCompactWidgets(
        context: Context,
        manager: AppWidgetManager,
        settings: AppSettings,
        summary: DashboardSummary,
        brain: SmartBrainSummary
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, GloveBoxCompactWidgetProvider::class.java))
        val views = buildCompactViews(context, settings, summary, brain)
        pushAndroid15Preview(context, manager, GloveBoxCompactWidgetProvider::class.java, views)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }
}

abstract class BaseGloveBoxWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAsync(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        refreshAsync(context)
    }

    private fun refreshAsync(context: Context) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                GloveBoxWidgetUpdater.updateAllWidgetsSuspend(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class GloveBoxMileageWidgetProvider : BaseGloveBoxWidgetProvider()
class GloveBoxServiceWidgetProvider : BaseGloveBoxWidgetProvider()
class GloveBoxDickeyWidgetProvider : BaseGloveBoxWidgetProvider()
class GloveBoxCompactWidgetProvider : BaseGloveBoxWidgetProvider()
