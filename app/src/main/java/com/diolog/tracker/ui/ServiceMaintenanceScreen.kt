package com.diolog.tracker.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diolog.tracker.R
import com.diolog.tracker.data.PucRecord
import com.diolog.tracker.data.ServiceRecord
import com.diolog.tracker.domain.CareTaskSpec
import com.diolog.tracker.domain.ReminderUrgency
import com.diolog.tracker.domain.WearPartHealth
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val svcDateFmt: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())

private fun fmtSvcDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(svcDateFmt)

/**
 * Screen 6: Service & Maintenance hub matching the exact Next Service Hero + 4 action rows.
 */
@Composable
fun ServiceMaintenanceScreen(
    uiState: MainUiState,
    onBackHome: () -> Unit,
    onAddService: () -> Unit,
    onDeleteService: (ServiceRecord) -> Unit,
    onAddPuc: () -> Unit,
    onDeletePuc: (PucRecord) -> Unit,
    onOpenVehicleProfile: () -> Unit,
    onOpenCareTab: () -> Unit,
    onLogCareTask: (spec: CareTaskSpec, odometerKm: Double, timestampMillis: Long, notes: String) -> Unit = { _, _, _, _ -> }
) {
    val svc = uiState.summary.serviceStatus
    val puc = uiState.summary.pucStatus
    val settings = uiState.settings
    val wearParts = uiState.brain.wearParts

    var showHistorySection by remember { mutableStateOf(false) }
    var showCostDialog by remember { mutableStateOf(false) }
    var showAllWearParts by remember { mutableStateOf(false) }
    var pendingCareSpec by remember { mutableStateOf<CareTaskSpec?>(null) }

    val totalServiceCost = uiState.serviceRecords.sumOf { it.costInr }
    val totalPucCost = uiState.pucRecords.sumOf { it.costInr }
    val totalMaintCost = totalServiceCost + totalPucCost

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        AtmosphericHeroBackdrop(
            imageRes = R.drawable.card_leather_texture,
            height = 240.dp
        )

        Column(modifier = Modifier.fillMaxSize()) {
            GbScreenTopBar(
                title = "Service & Maintenance",
                onBack = onBackHome
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Next Service Due Hero Banner (matching Screen 6 top card)
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.dp, GbOutline.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                            .clickable(onClick = onAddService)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.card_leather_texture),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color(0xFF141416).copy(alpha = 0.88f),
                                        0.55f to Color(0xFF1A1816).copy(alpha = 0.78f),
                                        1.0f to Color(0xFF151517).copy(alpha = 0.94f)
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, GbPrimary.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painterResource(R.drawable.gb_ic_wrench),
                                    contentDescription = null,
                                    tint = GbPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Spacer(Modifier.width(14.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Next Service Due",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GbTextSecondary
                                )
                                Text(
                                    text = svc.nextServiceDateMillis?.let { fmtSvcDate(it) } ?: "Tap to log",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (svc.urgency == ReminderUrgency.OVERDUE) GbAccentOrange else GbTextPrimary
                                )
                                val sub = when {
                                    !svc.hasBaseline -> "Set last service to activate alerts"
                                    (svc.daysLeftForNextService ?: 0L) < 0 -> "(overdue by ${abs(svc.daysLeftForNextService ?: 0L)} days)"
                                    else -> "(in ${svc.daysLeftForNextService ?: 0L} days • ${svc.kmLeftForNextService.roundToInt()} km left)"
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (svc.urgency == ReminderUrgency.OK) GbTextSecondary else GbPrimary
                                )
                            }

                            Icon(
                                painterResource(R.drawable.gb_ic_chevron_right),
                                contentDescription = null,
                                tint = GbTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Smart Wear-Part Health & Predictive Service Bars
                if (wearParts.isNotEmpty()) {
                    item {
                        WearPartHealthOverviewCard(
                            wearParts = wearParts,
                            avgDailyKm = uiState.brain.averageDailyKm,
                            showAll = showAllWearParts,
                            onToggleShowAll = { showAllWearParts = !showAllWearParts },
                            onSelectPart = { part -> pendingCareSpec = part.spec }
                        )
                    }
                }

                // Row 1: Service History
                item {
                    ServiceMenuRowCard(
                        iconRes = R.drawable.gb_ic_clock,
                        title = "Service History",
                        subtitle = "${uiState.serviceRecords.size} service • ${uiState.pucRecords.size} PUC records",
                        onClick = { showHistorySection = !showHistorySection }
                    )
                }

                if (showHistorySection) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GbPrimaryButton(
                                text = "+ Service",
                                onClick = onAddService,
                                modifier = Modifier.weight(1f)
                            )
                            GbSecondaryButton(
                                text = "+ PUC",
                                onClick = onAddPuc,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (uiState.serviceRecords.isEmpty() && uiState.pucRecords.isEmpty()) {
                        item {
                            GloveBoxCard {
                                Text(
                                    text = "No service or PUC records yet. Tap '+ Service' to log your latest service odometer.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GbTextSecondary
                                )
                            }
                        }
                    } else {
                        items(uiState.serviceRecords, key = { "s_${it.id}" }) { record ->
                            GloveBoxCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(record.serviceType, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                                        Text(
                                            "${fmtSvcDate(record.timestampMillis)} • ${formatCleanNumber(record.odometerKm)} km • ₹${formatCleanNumber(record.costInr)}",
                                            style = NumericMonoSmall,
                                            color = GbTextSecondary
                                        )
                                        if (record.notes.isNotBlank()) {
                                            Text(record.notes, style = MaterialTheme.typography.bodySmall, color = GbPrimary)
                                        }
                                    }
                                    IconButton(onClick = { onDeleteService(record) }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = GbTextSecondary)
                                    }
                                }
                            }
                        }

                        items(uiState.pucRecords, key = { "p_${it.id}" }) { record ->
                            GloveBoxCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("PUC Certificate", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                                        Text(
                                            "Tested: ${fmtSvcDate(record.timestampMillis)} • Expires ${fmtSvcDate(record.expiryMillis)} • ₹${formatCleanNumber(record.costInr)}",
                                            style = NumericMonoSmall,
                                            color = GbTextSecondary
                                        )
                                    }
                                    IconButton(onClick = { onDeletePuc(record) }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = GbTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Row 2: Service Cycle
                item {
                    ServiceMenuRowCard(
                        iconRes = R.drawable.gb_ic_wrench,
                        title = "Service Cycle",
                        subtitle = "Every ${formatNumberComma(settings.serviceIntervalKm)} km or ${settings.serviceIntervalDays} days",
                        onClick = onOpenVehicleProfile
                    )
                }

                // Row 3: Reminders
                item {
                    val pucLabel = when {
                        !puc.hasBaseline -> "PUC unset"
                        (puc.daysLeftForNextPuc ?: 0L) >= 0 -> "PUC: ${puc.daysLeftForNextPuc}d left"
                        else -> "PUC expired"
                    }
                    ServiceMenuRowCard(
                        iconRes = R.drawable.gb_ic_bell,
                        title = "Reminders",
                        subtitle = "Service, oil, filter, tyre • $pucLabel",
                        onClick = onOpenCareTab
                    )
                }

                // Row 4: Maintenance Cost
                item {
                    ServiceMenuRowCard(
                        iconRes = R.drawable.gb_ic_chart,
                        title = "Maintenance Cost",
                        subtitle = "Total: ₹${formatNumberComma(totalMaintCost.roundToInt())}",
                        onClick = { showCostDialog = true }
                    )
                }
            }
        }
    }

    if (showCostDialog) {
        AlertDialog(
            onDismissRequest = { showCostDialog = false },
            containerColor = GbSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Maintenance Cost Summary") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Service History (${uiState.serviceRecords.size}): ₹${formatCleanNumber(totalServiceCost)}",
                        style = NumericMonoMedium,
                        color = GbTextPrimary
                    )
                    Text(
                        "PUC Tests (${uiState.pucRecords.size}): ₹${formatCleanNumber(totalPucCost)}",
                        style = NumericMonoMedium,
                        color = GbTextPrimary
                    )
                    Text(
                        "Total Recorded: ₹${formatCleanNumber(totalMaintCost)}",
                        style = NumericMonoLarge,
                        color = GbPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showCostDialog = false }) { Text("Close") }
            }
        )
    }

    pendingCareSpec?.let { spec ->
        ConfirmCareTaskDialog(
            spec = spec,
            defaultOdoKm = uiState.summary.latestOdometerKm,
            onDismiss = { pendingCareSpec = null },
            onConfirm = { odoKm, tsMillis, notes ->
                onLogCareTask(spec, odoKm, tsMillis, notes)
                pendingCareSpec = null
            }
        )
    }
}

@Composable
private fun WearPartHealthOverviewCard(
    wearParts: List<WearPartHealth>,
    avgDailyKm: Double?,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    onSelectPart: (WearPartHealth) -> Unit
) {
    val dueCount = wearParts.count {
        it.urgency == ReminderUrgency.OVERDUE || it.urgency == ReminderUrgency.DUE_SOON
    }
    val prioritized = remember(wearParts, showAll) {
        if (showAll) {
            wearParts
        } else {
            val ranked = wearParts.sortedWith(
                compareBy<WearPartHealth>(
                    {
                        when (it.urgency) {
                            ReminderUrgency.OVERDUE -> 0
                            ReminderUrgency.DUE_SOON -> 1
                            ReminderUrgency.OK -> 2
                            ReminderUrgency.UNSET -> 3
                        }
                    },
                    { it.healthPercent }
                )
            )
            ranked.take(4)
        }
    }

    GloveBoxCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Wear-Part Health & ETA",
                        style = MaterialTheme.typography.titleMedium,
                        color = GbTextPrimary
                    )
                    Text(
                        text = if (avgDailyKm != null) {
                            "Pace ~${avgDailyKm.roundToInt()} km/day • Tap any part to log"
                        } else {
                            "Auto-tracked from Service & Odometer • Tap to log"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary
                    )
                }
                GbStatusChip(
                    text = if (dueCount > 0) "$dueCount due" else "Healthy",
                    fgColor = if (dueCount > 0) GbWarning else GbSuccess,
                    bgColor = if (dueCount > 0) DioColors.WarningBg else DioColors.SuccessBg,
                    iconRes = null
                )
            }

            prioritized.forEach { part ->
                val barColor = when {
                    !part.hasBaseline -> Color(0xFF3E3E46)
                    part.urgency == ReminderUrgency.OVERDUE -> GbError
                    part.urgency == ReminderUrgency.DUE_SOON -> GbWarning
                    else -> GbSuccess
                }
                val rightLabel = when {
                    !part.hasBaseline -> part.spec.intervalKm?.let { "Every ${formatNumberComma(it)} km • Set" } ?: "Tap to set"
                    part.urgency == ReminderUrgency.OVERDUE -> {
                        val overKm = part.kmRemaining?.let { if (it <= 0) "${abs(it)} km over" else "$it km left" }
                        overKm ?: "Due now"
                    }
                    else -> buildString {
                        append("${part.healthPercent}%")
                        part.kmRemaining?.let { append(" • ${formatNumberComma(it)} km") }
                        part.predictedDaysLeft?.let { d -> append(" • ~${d}d") }
                    }
                }
                val fillFraction = if (part.hasBaseline) (part.healthPercent / 100f).coerceIn(0.04f, 1f) else 0f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GbSurfaceElevated.copy(alpha = 0.65f))
                        .clickable { onSelectPart(part) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = part.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = GbTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.42f)
                        )
                        Text(
                            text = rightLabel,
                            style = NumericMonoSmall,
                            color = when {
                                !part.hasBaseline -> GbTextSecondary
                                part.urgency == ReminderUrgency.OVERDUE -> GbError
                                part.urgency == ReminderUrgency.DUE_SOON -> GbWarning
                                else -> GbPrimary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF1A1A1E))
                    ) {
                        if (fillFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFraction)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }

            if (wearParts.size > 4) {
                Text(
                    text = if (showAll) "Show Top 4 Parts" else "Show All ${wearParts.size} Parts (Oil, Belt, Plug, Battery…)",
                    style = MaterialTheme.typography.labelLarge,
                    color = GbPrimary,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clickable(onClick = onToggleShowAll)
                        .padding(vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ServiceMenuRowCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GloveBoxCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = GbPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                }
            }
            Icon(
                painterResource(R.drawable.gb_ic_chevron_right),
                contentDescription = null,
                tint = GbTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
