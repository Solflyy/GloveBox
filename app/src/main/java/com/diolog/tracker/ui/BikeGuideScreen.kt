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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diolog.tracker.R
import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.CareTaskSpec
import com.diolog.tracker.domain.ReminderUrgency
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

private val careDateFmt: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())

private fun fmtCareDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(careDateFmt)

@Composable
fun GuideAndProfileHubScreen(
    uiState: MainUiState,
    initialSegment: Int,
    onBackHome: () -> Unit = {},
    onLogCareTask: (spec: CareTaskSpec, odometerKm: Double, timestampMillis: Long, notes: String) -> Unit
) {
    var segment by remember(initialSegment) { mutableIntStateOf(initialSegment.coerceIn(0, 1)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        AtmosphericHeroBackdrop(
            imageRes = R.drawable.guide_forest_road,
            height = 230.dp
        )
        Column(modifier = Modifier.fillMaxSize()) {
            GbScreenTopBar(
                title = "Guide & Care",
                onBack = onBackHome
            )

            ChampagneSegmentedToggle(
                leftLabel = "Bike Guide",
                leftIconRes = R.drawable.gb_ic_book,
                rightLabel = "Care Tips",
                rightIconRes = R.drawable.gb_ic_wrench,
                selectedIndex = segment,
                onSelect = { segment = it },
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(Modifier.height(10.dp))

            if (segment == 0) {
                BikeGuideOverviewSection(
                    uiState = uiState,
                    onLogCareTask = onLogCareTask
                )
            } else {
                BikeCareChecklistSection(
                    uiState = uiState,
                    onLogCareTask = onLogCareTask
                )
            }
        }
    }
}

private data class GuideTopicItem(
    val title: String,
    val subtitle: String,
    val iconRes: Int,
    val detail: String,
    val careKey: String? = null
)

@Composable
private fun BikeGuideOverviewSection(
    uiState: MainUiState,
    onLogCareTask: (spec: CareTaskSpec, odometerKm: Double, timestampMillis: Long, notes: String) -> Unit
) {
    val sections = BikeBrainEngine.guideSections(uiState.settings)
    var handbookExpanded by remember { mutableStateOf(false) }
    var selectedTopic by remember { mutableStateOf<GuideTopicItem?>(null) }
    var pendingCareSpec by remember { mutableStateOf<CareTaskSpec?>(null) }
    val currentOdo = uiState.summary.latestOdometerKm

    val topics = remember(uiState.settings.engineCc) {
        val isScooter = uiState.settings.engineCc <= 150
        listOf(
            GuideTopicItem(
                title = "Engine Oil",
                subtitle = "Type, capacity and change interval",
                iconRes = R.drawable.gb_ic_oil,
                detail = if (isScooter) {
                    "Use 10W-30 JASO MB scooter engine oil (~0.7–0.8 L drain refill). Change every ${uiState.settings.serviceIntervalKm} km or 120 days."
                } else {
                    "Use manufacturer-recommended 10W-30 / 10W-40 JASO MA2 motorcycle oil. Inspect level via sight glass weekly."
                },
                careKey = "ENGINE_OIL"
            ),
            GuideTopicItem(
                title = "Tyre & Air Pressure",
                subtitle = if (isScooter) "Recommended PSI (22 / 29–36)" else "Check cold PSI every 14 days",
                iconRes = R.drawable.gb_ic_air,
                detail = if (isScooter) {
                    "Front: 22 PSI • Rear: 29 PSI (solo) / 36 PSI (pillion). Low rear tire pressure drops mileage by up to 15%."
                } else {
                    "Keep tires inflated to OEM cold PSI spec (check every 14 days) for sharp handling and peak fuel economy."
                },
                careKey = "TIRES"
            ),
            GuideTopicItem(
                title = "Brake System",
                subtitle = "Pad check and replacement",
                iconRes = R.drawable.gb_ic_shield,
                detail = "Spin both wheels on the center stand to ensure zero rubbing or dragging brakes. Inspect pads/shoes every 4,000 km.",
                careKey = "BRAKES"
            ),
            GuideTopicItem(
                title = "Battery Care",
                subtitle = "Maintenance and long life tips",
                iconRes = R.drawable.gb_ic_wrench,
                detail = "12V MF VRLA battery stays healthy around 12.6V+ for ~2 years / 18,000 km. Keep terminals clean and start weekly if parked.",
                careKey = "BATTERY"
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Brushed Warm Ivory Pocket Handbook Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFF3E4CE), Color(0xFFCBB18B)),
                            start = Offset(0f, 0f),
                            end = Offset(900f, 300f)
                        )
                    )
                    .clickable { handbookExpanded = !handbookExpanded }
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(GbOnPrimary.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(R.drawable.gb_ic_book),
                                contentDescription = null,
                                tint = GbOnPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${uiState.settings.bikeName}\nPocket Handbook",
                                style = MaterialTheme.typography.titleMedium,
                                color = GbOnPrimary
                            )
                            Text(
                                text = if (handbookExpanded) "Tap to collapse handbook" else "Specs, maintenance, troubleshooting & care guide.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF3E3830)
                            )
                        }
                    }

                    Icon(
                        painterResource(R.drawable.gb_ic_chevron_right),
                        contentDescription = null,
                        tint = GbOnPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (handbookExpanded) {
            items(sections) { section ->
                GloveBoxCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(section.title, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                        Text(
                            section.subtitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = GbPrimary
                        )
                        section.bullets.forEach { bullet ->
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GbTextPrimary.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }

        // 4 Clean Topic Rows matching Screen 8
        items(topics) { topic ->
            GloveBoxCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedTopic = topic }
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
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(GbSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(topic.iconRes),
                                contentDescription = null,
                                tint = GbPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(topic.title, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                            Text(topic.subtitle, style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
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
    }

    selectedTopic?.let { topic ->
        val matchingSpec = topic.careKey?.let { key ->
            BikeBrainEngine.careTaskSpecs.firstOrNull { it.key == key }
        }
        AlertDialog(
            onDismissRequest = { selectedTopic = null },
            containerColor = GbSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(topic.title, color = GbTextPrimary) },
            text = {
                Text(topic.detail, style = MaterialTheme.typography.bodyMedium, color = GbTextPrimary)
            },
            confirmButton = {
                if (matchingSpec != null) {
                    Button(
                        onClick = {
                            selectedTopic = null
                            pendingCareSpec = matchingSpec
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary)
                    ) {
                        Text("Log Check Done")
                    }
                } else {
                    TextButton(onClick = { selectedTopic = null }) { Text("Close") }
                }
            },
            dismissButton = {
                if (matchingSpec != null) {
                    TextButton(onClick = { selectedTopic = null }) { Text("Close") }
                }
            }
        )
    }

    pendingCareSpec?.let { spec ->
        ConfirmCareTaskDialog(
            spec = spec,
            defaultOdoKm = currentOdo,
            onDismiss = { pendingCareSpec = null },
            onConfirm = { odoKm, tsMillis, notes ->
                onLogCareTask(spec, odoKm, tsMillis, notes)
                pendingCareSpec = null
            }
        )
    }
}

@Composable
private fun BikeCareChecklistSection(
    uiState: MainUiState,
    onLogCareTask: (spec: CareTaskSpec, odometerKm: Double, timestampMillis: Long, notes: String) -> Unit
) {
    val latestCare = BikeBrainEngine.latestCareByKey(uiState.careTasks)
    val currentOdo = uiState.summary.latestOdometerKm
    var pendingCareSpec by remember { mutableStateOf<CareTaskSpec?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Maintenance & Care",
                        style = MaterialTheme.typography.titleLarge,
                        color = GbTextPrimary
                    )
                    Text(
                        text = "Due on whichever limit (KM or days) arrives first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary
                    )
                }
                Image(
                    painterResource(R.drawable.gb_ill_maintenance),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp)
                )
            }
        }

        items(uiState.brain.wearParts.ifEmpty {
            BikeBrainEngine.effectiveCareSpecs(uiState.settings).map { spec ->
                com.diolog.tracker.domain.WearPartHealth(
                    key = spec.key,
                    title = spec.title,
                    shortLabel = spec.title,
                    healthPercent = 100,
                    kmUsed = null,
                    kmInterval = spec.intervalKm,
                    kmRemaining = null,
                    daysRemaining = null,
                    predictedDaysLeft = null,
                    estimatedDueDateMillis = null,
                    lastDoneOdoKm = null,
                    lastDoneTimestampMillis = null,
                    urgency = ReminderUrgency.UNSET,
                    hasBaseline = false,
                    spec = spec
                )
            }
        }, key = { it.key }) { part ->
            val spec = part.spec
            val isDue = part.urgency == ReminderUrgency.OVERDUE || part.urgency == ReminderUrgency.DUE_SOON
            val intervalText = buildString {
                spec.intervalKm?.let { append("Every $it km") }
                if (spec.intervalKm != null && spec.intervalDays != null) append(" or ")
                spec.intervalDays?.let { append("Every $it days") }
            }

            val statusLine = if (!part.hasBaseline) {
                "Not logged yet • $intervalText"
            } else {
                buildString {
                    if (part.urgency == ReminderUrgency.OVERDUE) append("DUE NOW • ")
                    append("${part.healthPercent}% left")
                    part.kmRemaining?.let { km ->
                        append(if (km >= 0) " • $km km" else " • ${kotlin.math.abs(km)} km over")
                    }
                    part.predictedDaysLeft?.let { d ->
                        append(if (d >= 0) " (~${d}d)" else " (${kotlin.math.abs(d)}d over)")
                    }
                }
            }

            val iconRes = when (spec.key) {
                "ENGINE_OIL", "GEAR_OIL" -> R.drawable.gb_ic_oil
                "TIRES" -> R.drawable.gb_ic_air
                "BRAKES" -> R.drawable.gb_ic_shield
                else -> R.drawable.gb_ic_wrench
            }
            val barColor = when {
                !part.hasBaseline -> GbSurfaceElevated
                part.urgency == ReminderUrgency.OVERDUE -> GbError
                part.urgency == ReminderUrgency.DUE_SOON -> GbWarning
                else -> GbSuccess
            }

            GloveBoxCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(if (isDue) DioColors.WarningBg else GbSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painterResource(iconRes),
                                    contentDescription = null,
                                    tint = if (isDue) GbAccentOrange else GbPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = spec.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GbTextPrimary
                                )
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        part.urgency == ReminderUrgency.OVERDUE -> GbError
                                        part.urgency == ReminderUrgency.DUE_SOON -> GbAccentOrange
                                        part.hasBaseline -> GbPrimary
                                        else -> GbTextSecondary
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Button(
                            onClick = { pendingCareSpec = spec },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDue) GbAccentOrange else GbPrimary,
                                contentColor = GbOnPrimary
                            ),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Mark Done", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (part.hasBaseline) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(GbSurfaceElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((part.healthPercent / 100f).coerceIn(0.03f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }

    pendingCareSpec?.let { spec ->
        ConfirmCareTaskDialog(
            spec = spec,
            defaultOdoKm = currentOdo,
            onDismiss = { pendingCareSpec = null },
            onConfirm = { odoKm, tsMillis, notes ->
                onLogCareTask(spec, odoKm, tsMillis, notes)
                pendingCareSpec = null
            }
        )
    }
}

/**
 * Per SCREEN_SPEC.md: "Confirmation dialog captures completion date and odometer. Do not silently reset a task."
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmCareTaskDialog(
    spec: CareTaskSpec,
    defaultOdoKm: Double,
    onDismiss: () -> Unit,
    onConfirm: (odometerKm: Double, timestampMillis: Long, notes: String) -> Unit
) {
    var odoText by remember { mutableStateOf(if (defaultOdoKm > 0) formatCleanNumber(defaultOdoKm) else "") }
    var notesText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var odoError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GbSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Confirm ${spec.title}", color = GbTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Confirm completion date and current odometer reading before updating this schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GbTextSecondary
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(painterResource(R.drawable.gb_ic_calendar), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Completed: ${fmtCareDate(dateMillis)}")
                }
                OutlinedTextField(
                    value = odoText,
                    onValueChange = { odoText = it; odoError = null },
                    label = { Text("Odometer Reading (KM)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = odoError != null,
                    modifier = Modifier.fillMaxWidth()
                )
                odoError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = GbError)
                }
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val odo = odoText.toDoubleOrNull()
                    if (odo == null || odo < 0.0) {
                        odoError = "Enter a valid odometer KM reading"
                        return@Button
                    }
                    onConfirm(odo, dateMillis, notesText)
                },
                colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary)
            ) {
                Text("Confirm Done")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = state) }
    }
}
