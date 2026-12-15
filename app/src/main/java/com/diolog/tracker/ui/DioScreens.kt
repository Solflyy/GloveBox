package com.diolog.tracker.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.diolog.tracker.R
import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.data.FuelEntry
import com.diolog.tracker.data.PucRecord
import com.diolog.tracker.data.ServiceRecord
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.MileageFormula
import com.diolog.tracker.domain.MileageHealthStatus
import com.diolog.tracker.domain.MonthlyMileageBar
import com.diolog.tracker.domain.ReminderUrgency
import com.diolog.tracker.domain.RidingCondition
import com.diolog.tracker.domain.VehicleProfileAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val dateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.getDefault())
private val dateOnlyFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())
private val shortDayMonthFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault())

private fun formatDateTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime().format(dateTimeFormatter)

private fun formatDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(dateOnlyFormatter)

private fun formatShortDayMonth(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(shortDayMonthFormatter)

private fun formatHeroBikeName(raw: String): String {
    val clean = raw.trim().ifBlank { "Honda Dio 110" }
    val parts = clean.split(Regex("\\s+"))
    return if (parts.size >= 2 && clean.length > 9) {
        "${parts.first()}\n${parts.drop(1).joinToString(" ")}"
    } else {
        clean
    }
}

/**
 * Displays the active vehicle's fetched or built-in studio hero photo with soft radial/edge masking
 * so it blends into the obsidian and sunset backdrop without rectangular edges.
 */
@Composable
fun VehicleHeroImage(
    imagePath: String,
    bikeName: String,
    modifier: Modifier = Modifier
) {
    val decodedBitmap by produceState<Bitmap?>(initialValue = null, imagePath) {
        value = withContext(Dispatchers.IO) {
            if (imagePath.isNotBlank()) {
                val f = File(imagePath)
                if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
            } else {
                null
            }
        }
    }

    val blendEdgeMask = Modifier
        .fillMaxSize()
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.12f to Color.Black,
                    0.82f to Color.Black,
                    1.0f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.14f to Color.Black,
                    0.88f to Color.Black,
                    1.0f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
            )
        }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GbPrimary.copy(alpha = 0.22f),
                        GbAccentOrange.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.52f, size.height * 0.52f),
                    radius = maxOf(size.width, size.height) * 0.56f
                )
            )
        }

        val bmp = decodedBitmap
        when {
            bmp != null -> {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = bikeName,
                    contentScale = if (bmp.hasAlpha()) ContentScale.Fit else ContentScale.Crop,
                    modifier = if (bmp.hasAlpha()) Modifier.fillMaxSize() else blendEdgeMask
                )
            }
            bikeName.contains("dio", ignoreCase = true) -> {
                Image(
                    painter = painterResource(R.drawable.vehicle_dio_default),
                    contentDescription = bikeName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                ScooterHeroGraphic(modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
fun HomeDashboardScreen(
    uiState: MainUiState,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onClickPhotoScan: () -> Unit,
    onPickPhotoScan: () -> Unit,
    onManualFuelEntry: () -> Unit,
    onOpenVehicleProfile: () -> Unit,
    onOpenServiceDialog: () -> Unit,
    onOpenPucDialog: () -> Unit,
    onOpenFuelTab: () -> Unit,
    onOpenServiceTab: () -> Unit = onOpenServiceDialog,
    onOpenDickeyTab: () -> Unit,
    onOpenMenu: () -> Unit = onOpenVehicleProfile,
    onSendTestNotification: () -> Unit
) {
    val summary = uiState.summary
    val brain = uiState.brain
    val settings = uiState.settings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        AtmosphericHeroBackdrop(
            imageRes = R.drawable.home_coastal_sunset,
            height = 310.dp
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Top Bar: Hamburger Menu + GloveBox Title + Notification Bell (matching Screen 3)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenMenu),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Menu",
                                tint = GbTextPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = "GloveBox",
                            style = MaterialTheme.typography.titleLarge,
                            color = GbTextPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (!hasNotificationPermission) onRequestNotificationPermission() else onSendTestNotification()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(R.drawable.gb_ic_bell),
                            contentDescription = "Notifications",
                            tint = if (hasNotificationPermission) GbTextPrimary else GbAccentOrange,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

        // Vehicle hero row matching Screen 3: top gap, Welcome back [+ owner name], big bold multi-line bike name, bottom gap, Dio PNG
        item {
            val formattedBikeName = remember(settings.bikeName) { formatHeroBikeName(settings.bikeName) }
            val heroTitleSize = if (settings.bikeName.length > 18) 29.sp else 35.sp
            val heroLineHeight = if (settings.bikeName.length > 18) 33.sp else 39.sp

            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenVehicleProfile),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (settings.ownerName.isNotBlank()) "Welcome back,\n${settings.ownerName}" else "Welcome back,",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD6CEC4)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.ExtraBold,
                                        color = GbTextPrimary
                                    )
                                ) {
                                    append(formattedBikeName)
                                }
                                withStyle(
                                    SpanStyle(
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = GbTextSecondary
                                    )
                                ) {
                                    append(" ⌄")
                                }
                            },
                            fontSize = heroTitleSize,
                            lineHeight = heroLineHeight,
                            letterSpacing = (-1.1).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    VehicleHeroImage(
                        imagePath = settings.vehicleImagePath,
                        bikeName = settings.bikeName,
                        modifier = Modifier
                            .width(178.dp)
                            .height(156.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        }

        // 2. Tank range card (per SCREEN_SPEC: label estimate; show "Add fuel entries" if no fuel data)
        item {
            val hasFuelData = summary.totalFills > 0
            val fuelFillFraction = remember(summary, settings, brain) {
                val odo = summary.latestOdometerKm
                val nextRefuel = brain.nextSafeRefuelOdoKm
                val range = brain.estimatedFullTankRangeKm
                if (nextRefuel != null && range > 0.0) {
                    val remaining = (nextRefuel - odo).coerceIn(0.0, range)
                    (remaining / range).toFloat().coerceIn(0.15f, 1f)
                } else 0f
            }
            val filledSegments = if (hasFuelData) (fuelFillFraction * 10f).roundToInt().coerceIn(1, 10) else 0

            GloveBoxCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasFuelData) "TANK RANGE (ESTIMATE)" else "TANK RANGE",
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 1.sp,
                            color = GbTextSecondary
                        )
                        if (hasFuelData && brain.nextSafeRefuelOdoKm != null) {
                            Text(
                                text = "Refuel ~${brain.nextSafeRefuelOdoKm.roundToInt()} km",
                                style = NumericMonoSmall,
                                color = GbPrimary
                            )
                        }
                    }

                    if (!hasFuelData) {
                        Text(
                            text = "Add fuel entries",
                            style = MaterialTheme.typography.headlineMedium,
                            color = GbTextPrimary,
                            modifier = Modifier.clickable(onClick = onManualFuelEntry)
                        )
                        Text(
                            text = "Log your first fill to estimate range & full-tank mileage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GbTextSecondary
                        )
                    } else {
                        Text(
                            text = "~ ${brain.estimatedFullTankRangeKm.roundToInt()} km (Est.)",
                            style = NumericMonoLarge.copy(fontSize = 28.sp),
                            color = GbTextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (i in 1..10) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (i <= filledSegments) GbPrimary else GbSurfaceElevated)
                                )
                            }
                        }
                        Icon(
                            painterResource(R.drawable.gb_ic_fuel),
                            contentDescription = null,
                            tint = GbTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 3. Three compact metric cards matching Screen 3: Avg Mileage | Odometer | Next Service
        item {
            val svc = summary.serviceStatus
            val odoDisplay = if (summary.latestOdometerKm > 0.0) {
                "${formatNumberComma(summary.latestOdometerKm.roundToInt())} km"
            } else {
                "--"
            }
            val nextSvcDisplay = when {
                svc.nextServiceDateMillis != null -> formatShortDayMonth(svc.nextServiceDateMillis)
                svc.hasBaseline -> {
                    val left = svc.kmLeftForNextService.roundToInt()
                    if (left >= 0) "$left km" else "${abs(left)} km!"
                }
                else -> "${formatNumberComma(settings.serviceIntervalKm)} km"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactMetricCard(
                    iconRes = R.drawable.gb_ic_fuel,
                    bigValue = summary.averageMileageKmPerL?.let { BikeBrainEngine.fmt1(it) } ?: "--",
                    label = "km/L\nAverage",
                    onClick = onOpenFuelTab,
                    modifier = Modifier.weight(1f)
                )
                CompactMetricCard(
                    iconRes = R.drawable.gb_ic_speedometer,
                    bigValue = odoDisplay,
                    label = "Odometer",
                    onClick = onManualFuelEntry,
                    modifier = Modifier.weight(1f)
                )
                CompactMetricCard(
                    iconRes = R.drawable.gb_ic_wrench,
                    bigValue = nextSvcDisplay,
                    label = if (svc.hasBaseline && svc.kmLeftForNextService < 0) "Overdue\nService" else "Next\nService",
                    onClick = onOpenServiceTab,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Service cycle progress with last-service and next-due odometer
        item {
            val svc = summary.serviceStatus
            val lastOdo = svc.lastServiceOdometerKm ?: summary.latestOdometerKm
            val targetOdo = lastOdo + settings.serviceIntervalKm
            val progress = if (svc.hasBaseline && settings.serviceIntervalKm > 0) {
                (svc.traveledSinceServiceKm / settings.serviceIntervalKm.toDouble()).toFloat().coerceIn(0f, 1f)
            } else 0f
            val pct = (progress * 100f).roundToInt()

            GloveBoxCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Service Cycle", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(GbSurfaceElevated)
                                .border(1.dp, GbOutline, RoundedCornerShape(50))
                                .clickable(onClick = onOpenServiceDialog)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${formatNumberComma(settings.serviceIntervalKm)} km ($pct%)",
                                style = NumericMonoSmall,
                                color = GbPrimary
                            )
                        }
                    }

                    ServiceLinearTrackCanvas(
                        progress = progress,
                        isUrgent = svc.urgency == ReminderUrgency.OVERDUE || svc.urgency == ReminderUrgency.DUE_SOON,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Last Service", style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                            Text(
                                text = if (svc.hasBaseline) "${formatNumberComma(lastOdo.roundToInt())} km" else "Tap to set",
                                style = NumericMonoMedium,
                                color = GbTextPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Next Due", style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                            Text(
                                text = if (svc.hasBaseline) "${formatNumberComma(targetOdo.roundToInt())} km" else "${formatNumberComma(settings.serviceIntervalKm)} km",
                                style = NumericMonoMedium,
                                color = GbTextPrimary
                            )
                        }
                    }

                    if (svc.hasBaseline) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val dLeft = svc.daysLeftForNextService ?: 0L
                            Text(
                                text = "${svc.traveledSinceServiceKm.roundToInt()} km traveled • " +
                                    if (dLeft >= 0) "$dLeft days left" else "${abs(dLeft)} days overdue",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (svc.urgency == ReminderUrgency.OK) GbTextSecondary else GbAccentOrange
                            )
                            Text(
                                text = "Mark Done",
                                style = MaterialTheme.typography.labelLarge,
                                color = GbPrimary,
                                modifier = Modifier.clickable(onClick = onOpenServiceDialog)
                            )
                        }
                    }
                }
            }
        }

        val trackedWear = brain.wearParts
            .filter { it.hasBaseline }
            .sortedBy { it.healthPercent }
            .take(3)
        if (trackedWear.isNotEmpty()) {
            item {
                GloveBoxCard(modifier = Modifier.clickable(onClick = onOpenServiceTab)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Wear-Part Health", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                            Text(
                                text = "Details ->",
                                style = MaterialTheme.typography.labelMedium,
                                color = GbPrimary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            trackedWear.forEach { part ->
                                val barColor = when (part.urgency) {
                                    ReminderUrgency.OVERDUE -> GbError
                                    ReminderUrgency.DUE_SOON -> GbWarning
                                    else -> GbSuccess
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GbSurfaceElevated)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = part.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GbTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${part.healthPercent}%",
                                        style = NumericMonoMedium,
                                        color = barColor
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0xFF141417))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((part.healthPercent / 100f).coerceIn(0.05f, 1f))
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(barColor)
                                        )
                                    }
                                    val hint = when {
                                        part.urgency == ReminderUrgency.OVERDUE -> "Due now"
                                        part.kmRemaining != null -> "${part.kmRemaining} km"
                                        part.predictedDaysLeft != null -> "~${part.predictedDaysLeft}d"
                                        else -> "OK"
                                    }
                                    Text(
                                        text = hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GbTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (brain.overallUrgency != ReminderUrgency.OK) {
            item {
                GloveBoxCard(
                    modifier = Modifier.clickable(onClick = onOpenDickeyTab)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.gb_ic_alert),
                            contentDescription = null,
                            tint = GbAccentOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = brain.nextAction,
                            style = MaterialTheme.typography.bodySmall,
                            color = GbAccentOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Scan action bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(GbSurface)
                    .border(1.dp, GbOutline.copy(alpha = 0.55f), RoundedCornerShape(30.dp))
                    .clickable(onClick = onPickPhotoScan)
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(R.drawable.gb_ic_document),
                    contentDescription = "Upload screenshot",
                    tint = GbTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Scan meter or UPI receipt...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GbTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onManualFuelEntry),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Manual Entry",
                        tint = GbTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Button(
                    onClick = onClickPhotoScan,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(painterResource(R.drawable.gb_ic_camera), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 5. Mileage health summary & expiring document alerts
        item {
            val health = summary.mileageHealth
            val (badgeFg, badgeBg, badgeIcon) = mileageHealthBadge(health.status)
            GloveBoxCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mileage Health", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                        GbStatusChip(
                            text = mileageHealthLabel(health.status),
                            fgColor = badgeFg,
                            bgColor = badgeBg,
                            iconRes = badgeIcon
                        )
                    }
                    Text(
                        text = health.headline,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (health.status == MileageHealthStatus.DROPPING_ALERT) GbAccentOrange else GbPrimary
                    )
                    Text(
                        text = health.advice,
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary
                    )
                    HorizontalDivider(color = GbOutline.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Cost/km: ${summary.costPerKmInr?.let { String.format(Locale.US, "₹%.2f", it) } ?: "--"}",
                            style = NumericMonoSmall,
                            color = GbTextSecondary
                        )
                        Text(
                            text = "Month: ₹${formatCleanNumber(summary.thisMonthSpendInr)}",
                            style = NumericMonoSmall,
                            color = GbTextPrimary
                        )
                    }
                }
            }
        }

        // PUC & Insurance Expiring Alerts strip
        item {
            val puc = summary.pucStatus
            val vault = brain.dickeyVault
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GloveBoxCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenPucDialog)
                ) {
                    val (fg, bg, iconRes) = urgencyBadge(puc.urgency)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PUC", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                        GbStatusChip(text = urgencyLabel(puc.urgency), fgColor = fg, bgColor = bg, iconRes = iconRes)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            !puc.hasBaseline -> "Tap to set"
                            (puc.daysLeftForNextPuc ?: 0L) >= 0 -> "${puc.daysLeftForNextPuc} days left"
                            else -> "Expired ${abs(puc.daysLeftForNextPuc ?: 0L)}d"
                        },
                        style = NumericMonoMedium,
                        color = GbTextPrimary
                    )
                }

                GloveBoxCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenDickeyTab)
                ) {
                    val (fg, bg, iconRes) = urgencyBadge(vault.insuranceUrgency)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Insurance", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                        GbStatusChip(text = urgencyLabel(vault.insuranceUrgency), fgColor = fg, bgColor = bg, iconRes = iconRes)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            vault.insuranceDaysLeft == null -> "Tap to add"
                            vault.insuranceDaysLeft >= 0 -> "${vault.insuranceDaysLeft} days left"
                            else -> "Expired ${abs(vault.insuranceDaysLeft)}d"
                        },
                        style = NumericMonoMedium,
                        color = GbTextPrimary
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun CompactMetricCard(
    iconRes: Int,
    bigValue: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(GbSurface)
            .border(1.dp, GbOutline.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = GbTextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = bigValue,
                style = NumericMonoLarge.copy(fontSize = 20.sp),
                color = GbTextPrimary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = GbTextSecondary,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun ServiceLinearTrackCanvas(
    progress: Float,
    isUrgent: Boolean,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val trackColor = if (isUrgent) GbAccentOrange else GbPrimary
    Canvas(modifier = modifier) {
        val leftX = 14f
        val rightX = size.width - 14f
        val cy = size.height * 0.5f
        val activeX = leftX + (rightX - leftX) * clamped

        drawLine(
            color = GbSurfaceElevated,
            start = Offset(leftX, cy),
            end = Offset(rightX, cy),
            strokeWidth = 14f,
            cap = StrokeCap.Round
        )

        listOf(0.33f, 0.66f, 1.0f).forEach { frac ->
            val tx = leftX + (rightX - leftX) * frac
            drawCircle(color = GbOutline, radius = 4f, center = Offset(tx, cy))
        }

        if (clamped > 0.01f) {
            drawLine(
                color = trackColor,
                start = Offset(leftX, cy),
                end = Offset(activeX, cy),
                strokeWidth = 14f,
                cap = StrokeCap.Round
            )
        }

        drawCircle(
            color = trackColor.copy(alpha = 0.28f),
            radius = 18f,
            center = Offset(activeX, cy)
        )
        drawCircle(
            color = trackColor,
            radius = 9f,
            center = Offset(activeX, cy)
        )
        drawCircle(
            color = GbTextPrimary,
            radius = 3.5f,
            center = Offset(activeX, cy)
        )
    }
}

@Composable
fun ChampagneSegmentedToggle(
    leftLabel: String,
    leftIconRes: Int,
    rightLabel: String,
    rightIconRes: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(GbSurface)
            .border(1.dp, GbOutline.copy(alpha = 0.55f), RoundedCornerShape(30.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(leftLabel to leftIconRes, rightLabel to rightIconRes).forEachIndexed { idx, (label, iconRes) ->
            val active = selectedIndex == idx
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (active) GbPrimary else Color.Transparent)
                    .clickable { onSelect(idx) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = if (active) GbOnPrimary else GbTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) GbOnPrimary else GbTextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun LogsHubScreen(
    uiState: MainUiState,
    onBackHome: () -> Unit = {},
    onOpenReports: () -> Unit = {},
    onAddFuelManual: () -> Unit,
    onScanFuelPhoto: () -> Unit,
    onEditEntry: (FuelEntry) -> Unit,
    onDeleteEntry: (FuelEntry) -> Unit,
    onExportCsv: () -> Unit,
    onAddService: () -> Unit,
    onDeleteService: (ServiceRecord) -> Unit,
    onAddPuc: () -> Unit,
    onDeletePuc: (PucRecord) -> Unit
) {
    var segment by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        AtmosphericHeroBackdrop(
            imageRes = R.drawable.fuel_rain_amber_bokeh,
            height = 230.dp
        )
        Column(modifier = Modifier.fillMaxSize()) {
            GbScreenTopBar(
                title = "Fuel & Service Log",
                onBack = onBackHome
            )

            ChampagneSegmentedToggle(
                leftLabel = "Fuel Log",
                leftIconRes = R.drawable.gb_ic_fuel,
                rightLabel = "Service Log",
                rightIconRes = R.drawable.gb_ic_wrench,
                selectedIndex = segment,
                onSelect = { segment = it },
                modifier = Modifier.padding(horizontal = 20.dp)
            )

            Spacer(Modifier.height(10.dp))

            if (segment == 0) {
                FuelLogScreen(
                    uiState = uiState,
                    onOpenReports = onOpenReports,
                    onAddFuelManual = onAddFuelManual,
                    onScanFuelPhoto = onScanFuelPhoto,
                    onEditEntry = onEditEntry,
                    onDeleteEntry = onDeleteEntry,
                    onExportCsv = onExportCsv
                )
            } else {
                ServiceAndPucScreen(
                    uiState = uiState,
                    onAddService = onAddService,
                    onDeleteService = onDeleteService,
                    onAddPuc = onAddPuc,
                    onDeletePuc = onDeletePuc
                )
            }
        }
    }
}

@Composable
fun FuelLogScreen(
    uiState: MainUiState,
    onOpenReports: () -> Unit = {},
    onAddFuelManual: () -> Unit,
    onScanFuelPhoto: () -> Unit,
    onEditEntry: (FuelEntry) -> Unit,
    onDeleteEntry: (FuelEntry) -> Unit,
    onExportCsv: () -> Unit
) {
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.fuelEntries.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painterResource(R.drawable.gb_ill_empty_fuel),
                    contentDescription = null,
                    modifier = Modifier.size(160.dp)
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "No fuel entries yet",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GbTextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Log a full-tank refill or scan a UPI / pump receipt to calculate mileage and track fuel spend.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GbTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                GbPrimaryButton(
                    text = "Add Fuel Entry",
                    onClick = onAddFuelManual,
                    iconRes = R.drawable.gb_ic_plus,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                GbSecondaryButton(
                    text = "Scan UPI / receipt",
                    onClick = onScanFuelPhoto,
                    iconRes = R.drawable.gb_ic_camera,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            val summary = uiState.summary
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mileage (km/L) Monthly Bar Chart Card (matching Screen 2 showcase!)
                item {
                    MonthlyMileageChartCard(bars = summary.monthlyMileageBars)
                }

                // 2-column compact cards: This Month | Avg Mileage
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GloveBoxCard(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(GbSurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(R.drawable.gb_ic_fuel), contentDescription = null, tint = GbPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text("This Month", style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                                    Text(
                                        text = if (summary.thisMonthDistanceKm > 0) "${summary.thisMonthDistanceKm.roundToInt()} km" else "₹${formatCleanNumber(summary.thisMonthSpendInr)}",
                                        style = NumericMonoMedium,
                                        color = GbTextPrimary
                                    )
                                }
                            }
                        }
                        GloveBoxCard(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(GbSurfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(R.drawable.gb_ic_chart), contentDescription = null, tint = GbPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text("Avg. Mileage", style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                                    Text(
                                        text = summary.averageMileageKmPerL?.let { "${BikeBrainEngine.fmt1(it)} km/L" } ?: "--",
                                        style = NumericMonoMedium,
                                        color = GbTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Refills",
                            style = MaterialTheme.typography.titleMedium,
                            color = GbTextPrimary
                        )
                        Text(
                            text = "View all",
                            style = MaterialTheme.typography.labelLarge,
                            color = GbPrimary,
                            modifier = Modifier.clickable(onClick = onOpenReports)
                        )
                    }
                }

                items(uiState.fuelEntries, key = { it.id }) { entry ->
                    val entryMileage = summary.mileageByEntryId[entry.id]
                    FuelEntryCard(
                        entry = entry,
                        mileageKmPerL = entryMileage,
                        isPendingUnused = entry.id == summary.lastFillPendingId && entryMileage == null,
                        onPhotoClick = { entry.photoPath?.let { previewPhotoPath = it } },
                        onEdit = { onEditEntry(entry) },
                        onDelete = { onDeleteEntry(entry) }
                    )
                }
            }
        }
    }

    previewPhotoPath?.let { path ->
        val bmp = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
        if (bmp != null) {
            Dialog(onDismissRequest = { previewPhotoPath = null }) {
                GloveBoxCard {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Fuel receipt or odometer photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                        )
                        GbPrimaryButton(text = "Close", onClick = { previewPhotoPath = null })
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyMileageChartCard(bars: List<MonthlyMileageBar>) {
    val maxData = bars.mapNotNull { it.avgKmPerL }.maxOrNull() ?: 45.0
    val topAxis = (((maxData / 10.0).toInt() + 1) * 10).coerceIn(40, 80)
    val minAxis = 10
    val axisTicks = listOf(topAxis, topAxis - 10, topAxis - 20, topAxis - 30)

    GloveBoxCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Mileage Trend (km/L)", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)

            if (bars.all { it.avgKmPerL == null }) {
                Text(
                    text = "Add 2 full-tank refills to see monthly mileage bars.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GbTextSecondary
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Left Y-axis ticks matching Screen 4
                    Column(
                        modifier = Modifier
                            .width(30.dp)
                            .height(114.dp)
                            .padding(bottom = 22.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        axisTicks.forEach { tick ->
                            Text(
                                text = tick.toString(),
                                style = NumericMonoSmall.copy(fontSize = 11.sp),
                                color = GbTextSecondary
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).height(148.dp)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(114.dp)
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 22.dp)
                        ) {
                            for (i in 0..3) {
                                val y = size.height * i / 3f
                                drawLine(
                                    color = Color.White.copy(alpha = 0.08f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.5f
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            bars.forEach { bar ->
                                val v = bar.avgKmPerL
                                val frac = if (v != null) {
                                    ((v - minAxis) / (topAxis - minAxis).toDouble()).toFloat().coerceIn(0.08f, 1f)
                                } else 0f

                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    if (bar.isLatest && v != null) {
                                        Box(
                                            modifier = Modifier
                                                .background(GbPrimary, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = BikeBrainEngine.fmt1(v),
                                                style = NumericMonoSmall.copy(fontSize = 11.sp),
                                                fontWeight = FontWeight.Bold,
                                                color = GbOnPrimary
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(26.dp)
                                            .height((88f * frac).dp.coerceAtLeast(if (v != null) 12.dp else 4.dp))
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                            .then(
                                                if (bar.isLatest && v != null) {
                                                    Modifier.border(
                                                        1.dp,
                                                        GbPrimary,
                                                        RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp)
                                                    )
                                                } else Modifier
                                            )
                                            .background(
                                                when {
                                                    v == null -> Brush.verticalGradient(listOf(GbSurfaceElevated, GbSurfaceElevated))
                                                    bar.isLatest -> Brush.verticalGradient(listOf(GbPrimary, Color(0xFF9C7948)))
                                                    else -> Brush.verticalGradient(listOf(Color(0xFFC59B63), Color(0xFF4A3822)))
                                                }
                                            )
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = bar.monthLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (bar.isLatest) GbTextPrimary else GbTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelEntryCard(
    entry: FuelEntry,
    mileageKmPerL: Double?,
    isPendingUnused: Boolean = false,
    onPhotoClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val thumb = remember(entry.photoPath) {
        entry.photoPath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            }.getOrNull()
        }
    }

    GloveBoxCard(
        modifier = Modifier.clickable(onClick = onEdit)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = "Saved scan",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onPhotoClick)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GbSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(if (entry.isFullTank) R.drawable.gb_ic_fuel else R.drawable.gb_ic_wrench),
                        contentDescription = null,
                        tint = GbPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatDate(entry.timestampMillis),
                        style = MaterialTheme.typography.titleMedium,
                        color = GbTextPrimary
                    )
                    if (mileageKmPerL != null) {
                        Text(
                            text = String.format(Locale.US, "%.1f km/L", mileageKmPerL),
                            style = NumericMonoSmall.copy(fontSize = 11.5.sp),
                            color = GbSuccess
                        )
                    } else if (isPendingUnused) {
                        Text(
                            text = "In tank • unused",
                            style = MaterialTheme.typography.labelSmall,
                            color = GbPrimary.copy(alpha = 0.85f)
                        )
                    }
                }
                Text(
                    text = "${formatCleanNumber(entry.liters)} L • ₹${formatCleanNumber(entry.priceInr)} • ${formatCleanNumber(entry.odometerKm)} km",
                    style = NumericMonoSmall,
                    color = GbTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = GbPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = GbTextSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    painterResource(R.drawable.gb_ic_chevron_right),
                    contentDescription = "Edit",
                    tint = GbTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ServiceAndPucScreen(
    uiState: MainUiState,
    onAddService: () -> Unit,
    onDeleteService: (ServiceRecord) -> Unit,
    onAddPuc: () -> Unit,
    onDeletePuc: (PucRecord) -> Unit
) {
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
                Text("Service History", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                Button(
                    onClick = onAddService,
                    colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(painterResource(R.drawable.gb_ic_plus), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Service")
                }
            }
        }

        if (uiState.serviceRecords.isEmpty()) {
            item {
                Text(
                    "No services recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GbTextSecondary
                )
            }
        } else {
            items(uiState.serviceRecords, key = { "svc_${it.id}" }) { record ->
                GloveBoxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(GbSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(R.drawable.gb_ic_wrench), contentDescription = null, tint = GbPrimary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${record.serviceType} • ${formatCleanNumber(record.odometerKm)} km",
                                style = MaterialTheme.typography.titleMedium,
                                color = GbTextPrimary
                            )
                            Text(
                                "${formatDate(record.timestampMillis)} • ₹${formatCleanNumber(record.costInr)}",
                                style = NumericMonoSmall,
                                color = GbTextSecondary
                            )
                            if (record.notes.isNotBlank()) {
                                Text(record.notes, style = MaterialTheme.typography.bodySmall, color = GbPrimary)
                            }
                        }
                        IconButton(onClick = { onDeleteService(record) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Service", tint = GbTextSecondary)
                        }
                    }
                }
            }
        }

        item { HorizontalDivider(color = GbOutline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 6.dp)) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pollution Test (PUC)", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                Button(
                    onClick = onAddPuc,
                    colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(painterResource(R.drawable.gb_ic_plus), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Renew PUC")
                }
            }
        }

        if (uiState.pucRecords.isEmpty()) {
            item {
                Text(
                    "No PUC certificates recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GbTextSecondary
                )
            }
        } else {
            items(uiState.pucRecords, key = { "puc_${it.id}" }) { record ->
                GloveBoxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(DioColors.SuccessBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(R.drawable.gb_ic_shield), contentDescription = null, tint = GbSuccess, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Valid until ${formatDate(record.expiryMillis)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GbTextPrimary
                            )
                            Text(
                                "Tested: ${formatDate(record.timestampMillis)} (${record.validityDays}d) • ₹${formatCleanNumber(record.costInr)}",
                                style = NumericMonoSmall,
                                color = GbTextSecondary
                            )
                            if (record.notes.isNotBlank()) {
                                Text(record.notes, style = MaterialTheme.typography.bodySmall, color = GbPrimary)
                            }
                        }
                        IconButton(onClick = { onDeletePuc(record) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete PUC", tint = GbTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehicleProfileDialog(
    settings: AppSettings,
    onPickVehiclePhoto: () -> Unit = {},
    onClearVehiclePhoto: () -> Unit = {},
    onDismiss: () -> Unit,
    onApplyProfile: (
        bikeName: String,
        regNumber: String,
        ownerName: String,
        year: Int,
        cc: Int,
        tankL: Double,
        condition: RidingCondition,
        serviceKm: Int,
        serviceDays: Int,
        pucDays: Int,
        expectedMileage: Double
    ) -> Unit
) {
    var modelName by remember { mutableStateOf(settings.bikeName) }
    var regNumber by remember { mutableStateOf(settings.regNumber) }
    var ownerName by remember { mutableStateOf(settings.ownerName) }
    var yearText by remember { mutableStateOf(settings.vehicleYear.toString()) }
    var ccText by remember { mutableStateOf(settings.engineCc.toString()) }
    var tankText by remember { mutableStateOf(formatCleanNumber(settings.tankCapacityL)) }
    var condition by remember { mutableStateOf(settings.ridingCondition) }

    val parsedYear = yearText.toIntOrNull() ?: settings.vehicleYear
    val parsedCc = ccText.toIntOrNull() ?: settings.engineCc
    val recommendation = remember(modelName, parsedYear, parsedCc, condition) {
        VehicleProfileAnalyzer.analyze(
            modelName = modelName,
            modelYear = parsedYear,
            engineCc = parsedCc,
            condition = condition
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GbSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Vehicle Profile & Brain") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GloveBoxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VehicleHeroImage(
                            imagePath = settings.vehicleImagePath,
                            bikeName = modelName,
                            modifier = Modifier
                                .width(108.dp)
                                .height(86.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (settings.vehicleImagePath.isNotBlank()) "Custom Vehicle Photo" else "Vehicle Hero Visual",
                                style = MaterialTheme.typography.labelMedium,
                                color = GbPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onPickVehiclePhoto,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 34.dp)
                                ) {
                                    Text("Upload PNG/Photo", fontSize = 12.sp)
                                }
                                if (settings.vehicleImagePath.isNotBlank()) {
                                    TextButton(
                                        onClick = onClearVehiclePhoto,
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 34.dp)
                                    ) {
                                        Text("Reset", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Text("Quick Presets", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VehicleProfileAnalyzer.presets.forEach { preset ->
                        FilterChip(
                            selected = modelName.equals(preset.name, ignoreCase = true),
                            onClick = {
                                modelName = preset.name
                                ccText = preset.engineCc.toString()
                                tankText = formatCleanNumber(preset.tankCapacityL)
                            },
                            label = { Text(preset.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Vehicle Name / Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = regNumber,
                    onValueChange = { regNumber = it.uppercase() },
                    label = { Text("Number Plate (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Rider Name (Optional greeting)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it },
                        label = { Text("Year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ccText,
                        onValueChange = { ccText = it },
                        label = { Text("CC") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tankText,
                        onValueChange = { tankText = it },
                        label = { Text("Tank (L)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Primary Riding Style", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RidingCondition.entries.forEach { rc ->
                        FilterChip(
                            selected = condition == rc,
                            onClick = { condition = rc },
                            label = { Text(rc.label) }
                        )
                    }
                }

                Card(
                    modifier = Modifier.border(1.dp, GbOutline, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = GbSurfaceElevated),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Smart Brain Recommendation",
                            style = MaterialTheme.typography.labelLarge,
                            color = GbPrimary
                        )
                        Text(
                            "• Service Interval: ${recommendation.serviceIntervalKm} km or ${recommendation.serviceIntervalDays} days",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GbTextPrimary
                        )
                        Text(
                            "• PUC Validity: ${recommendation.pucValidityDays} days",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GbTextPrimary
                        )
                        Text(
                            "• Healthy Mileage Target: ~${formatCleanNumber(recommendation.expectedMileageKmPerL)} km/L",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GbTextPrimary
                        )
                        Text(
                            recommendation.summaryReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = GbTextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApplyProfile(
                        modelName.ifBlank { "Honda Dio 110" },
                        regNumber.trim().uppercase(),
                        ownerName.trim(),
                        parsedYear,
                        parsedCc,
                        tankText.toDoubleOrNull() ?: 5.3,
                        condition,
                        recommendation.serviceIntervalKm,
                        recommendation.serviceIntervalDays,
                        recommendation.pucValidityDays,
                        recommendation.expectedMileageKmPerL
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary)
            ) {
                Text("Apply & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    hasNotificationPermission: Boolean,
    onBack: (() -> Unit)? = null,
    onRequestNotificationPermission: () -> Unit,
    onOpenVehicleProfile: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSendTestNotification: () -> Unit,
    onExportCsv: () -> Unit
) {
    var bikeName by remember(settings.bikeName) { mutableStateOf(settings.bikeName) }
    var regNumber by remember(settings.regNumber) { mutableStateOf(settings.regNumber) }
    var svcKm by remember(settings.serviceIntervalKm) { mutableStateOf(settings.serviceIntervalKm.toString()) }
    var svcDays by remember(settings.serviceIntervalDays) { mutableStateOf(settings.serviceIntervalDays.toString()) }
    var pucDays by remember(settings.pucValidityDays) { mutableStateOf(settings.pucValidityDays.toString()) }
    var expectedMileage by remember(settings.expectedMileageKmPerL) { mutableStateOf(formatCleanNumber(settings.expectedMileageKmPerL)) }
    var alertKm by remember(settings.serviceAlertBeforeKm) { mutableStateOf(settings.serviceAlertBeforeKm.toString()) }
    var alertSvcDays by remember(settings.serviceAlertBeforeDays) { mutableStateOf(settings.serviceAlertBeforeDays.toString()) }
    var alertPucDays by remember(settings.pucAlertBeforeDays) { mutableStateOf(settings.pucAlertBeforeDays.toString()) }
    var alertInsDays by remember(settings.insuranceAlertBeforeDays) { mutableStateOf(settings.insuranceAlertBeforeDays.toString()) }
    var fuelInactiveDays by remember(settings.fuelInactivityReminderDays) { mutableStateOf(settings.fuelInactivityReminderDays.toString()) }
    var selectedFormula by remember(settings.mileageFormula) { mutableStateOf(settings.mileageFormula) }
    var apiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var geminiModel by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var showKey by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        if (onBack != null) {
            GbScreenTopBar(title = "Defaults & Preferences", onBack = onBack)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        GloveBoxCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenVehicleProfile)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(GbSurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(R.drawable.gb_ic_bike), contentDescription = null, tint = GbPrimary, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text("Vehicle Profile & Brain Analyzer", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                        Text(
                            "${settings.bikeName} • ${settings.engineCc}cc • ${settings.ridingCondition.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = GbTextSecondary
                        )
                    }
                }
                Icon(painterResource(R.drawable.gb_ic_chevron_right), contentDescription = null, tint = GbTextSecondary)
            }
        }

        Text("Intervals & Alert Thresholds", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
        Text(
            "Controls when Service, PUC, Insurance & Mileage Health alerts notify you.",
            style = MaterialTheme.typography.bodySmall,
            color = GbTextSecondary
        )

        OutlinedTextField(
            value = bikeName,
            onValueChange = { bikeName = it; savedBanner = false },
            label = { Text("Vehicle Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = regNumber,
            onValueChange = { regNumber = it.uppercase(); savedBanner = false },
            label = { Text("Registration / Number Plate") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = svcKm,
                onValueChange = { svcKm = it; savedBanner = false },
                label = { Text("Service KM") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = svcDays,
                onValueChange = { svcDays = it; savedBanner = false },
                label = { Text("Service Days") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = pucDays,
                onValueChange = { pucDays = it; savedBanner = false },
                label = { Text("PUC Days") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = expectedMileage,
                onValueChange = { expectedMileage = it; savedBanner = false },
                label = { Text("Target km/L") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = alertKm,
                onValueChange = { alertKm = it; savedBanner = false },
                label = { Text("Svc Alert KM") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = alertSvcDays,
                onValueChange = { alertSvcDays = it; savedBanner = false },
                label = { Text("Svc Days") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = alertPucDays,
                onValueChange = { alertPucDays = it; savedBanner = false },
                label = { Text("PUC Days") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = alertInsDays,
                onValueChange = { alertInsDays = it; savedBanner = false },
                label = { Text("Insurance Alert (Days)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fuelInactiveDays,
                onValueChange = { fuelInactiveDays = it; savedBanner = false },
                label = { Text("Fuel Check-in (Days)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        GloveBoxCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mileage Calculation Formula", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                Text(
                    selectedFormula.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = GbTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MileageFormula.entries.forEach { formula ->
                        val active = formula == selectedFormula
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) GbPrimary else GbSurfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (active) GbPrimary else GbOutline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    selectedFormula = formula
                                    onUpdateSettings { it.copy(mileageFormula = formula) }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formula.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) GbOnPrimary else GbTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        GloveBoxCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(painterResource(R.drawable.gb_ic_bell), contentDescription = null, tint = GbPrimary, modifier = Modifier.size(20.dp))
                        Text("Notifications", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                    }
                    Switch(
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(notificationsEnabled = enabled) }
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!hasNotificationPermission) {
                        GbPrimaryButton(
                            text = "Grant Permission",
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    GbSecondaryButton(
                        text = "Test Notification",
                        onClick = onSendTestNotification,
                        enabled = hasNotificationPermission,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        GloveBoxCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Optional Smart AI Scan", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                Text(
                    "Offline ML Kit OCR runs first with zero internet. Add a Gemini API key only if you want Smart AI Scan when online.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GbTextSecondary
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it; savedBanner = false },
                    label = { Text("Gemini API Key (Optional)") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) {
                            Text(if (showKey) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = geminiModel,
                    onValueChange = { geminiModel = it; savedBanner = false },
                    label = { Text("Gemini Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GbSecondaryButton(
                text = "Export CSV",
                onClick = onExportCsv,
                modifier = Modifier.weight(1f)
            )
            GbPrimaryButton(
                text = "Save Settings",
                onClick = {
                    val cleanName = bikeName.trim().ifBlank { "Honda Dio 110" }
                    onUpdateSettings {
                        it.copy(
                            bikeName = cleanName,
                            regNumber = regNumber.trim().uppercase(),
                            serviceIntervalKm = (svcKm.toIntOrNull() ?: it.serviceIntervalKm).coerceIn(500, 50000),
                            serviceIntervalDays = (svcDays.toIntOrNull() ?: it.serviceIntervalDays).coerceIn(15, 730),
                            pucValidityDays = (pucDays.toIntOrNull() ?: it.pucValidityDays).coerceIn(30, 730),
                            expectedMileageKmPerL = (expectedMileage.toDoubleOrNull() ?: it.expectedMileageKmPerL).coerceIn(10.0, 100.0),
                            serviceAlertBeforeKm = (alertKm.toIntOrNull() ?: it.serviceAlertBeforeKm).coerceIn(50, 5000),
                            serviceAlertBeforeDays = (alertSvcDays.toIntOrNull() ?: it.serviceAlertBeforeDays).coerceIn(1, 90),
                            pucAlertBeforeDays = (alertPucDays.toIntOrNull() ?: it.pucAlertBeforeDays).coerceIn(1, 90),
                            insuranceAlertBeforeDays = (alertInsDays.toIntOrNull() ?: it.insuranceAlertBeforeDays).coerceIn(1, 90),
                            fuelInactivityReminderDays = (fuelInactiveDays.toIntOrNull() ?: it.fuelInactivityReminderDays).coerceIn(0, 90),
                            mileageFormula = selectedFormula,
                            geminiApiKey = apiKey.trim(),
                            geminiModel = geminiModel.ifBlank { "gemini-3.8-flash" }
                        )
                    }
                    savedBanner = true
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (savedBanner) {
            Text(
                "Settings saved locally.",
                style = MaterialTheme.typography.bodyMedium,
                color = GbSuccess
            )
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddServiceDialog(
    defaultOdoKm: Double,
    onDismiss: () -> Unit,
    onConfirm: (timestampMillis: Long, odometerKm: Double, costInr: Double, serviceType: String, notes: String) -> Unit
) {
    var odoText by remember { mutableStateOf(if (defaultOdoKm > 0) formatCleanNumber(defaultOdoKm) else "") }
    var costText by remember { mutableStateOf("") }
    var typeText by remember { mutableStateOf("Periodic Service") }
    var notesText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GbSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Record Service") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Date: ${formatDate(dateMillis)}")
                }
                OutlinedTextField(
                    value = odoText,
                    onValueChange = { odoText = it },
                    label = { Text("Odometer at Service (KM)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = typeText,
                    onValueChange = { typeText = it },
                    label = { Text("Service Type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Cost (₹, Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes (Oil, Air Filter, Brakes...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val odo = odoText.toDoubleOrNull() ?: return@Button
                    onConfirm(dateMillis, odo, costText.toDoubleOrNull() ?: 0.0, typeText, notesText)
                },
                colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary)
            ) { Text("Save") }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPucDialog(
    defaultValidityDays: Int,
    onDismiss: () -> Unit,
    onConfirm: (timestampMillis: Long, validityDays: Int, costInr: Double, notes: String) -> Unit
) {
    var validityText by remember { mutableStateOf(defaultValidityDays.toString()) }
    var costText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GbSurface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Record Pollution (PUC) Test") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Test Date: ${formatDate(dateMillis)}")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { validityText = "180" }, label = { Text("6 Months (180d)") })
                    AssistChip(onClick = { validityText = "365" }, label = { Text("1 Year (365d)") })
                }
                OutlinedTextField(
                    value = validityText,
                    onValueChange = { validityText = it },
                    label = { Text("Validity (Days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Cost (₹, Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Certificate No. / Center (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = (validityText.toIntOrNull() ?: defaultValidityDays).coerceIn(30, 1095)
                    onConfirm(dateMillis, days, costText.toDoubleOrNull() ?: 0.0, notesText)
                },
                colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary)
            ) { Text("Save") }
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

private fun urgencyBadge(urgency: ReminderUrgency): Triple<Color, Color, Int?> = when (urgency) {
    ReminderUrgency.UNSET -> Triple(GbTextSecondary, GbSurfaceElevated, null)
    ReminderUrgency.OK -> Triple(GbSuccess, DioColors.SuccessBg, R.drawable.gb_ic_check)
    ReminderUrgency.DUE_SOON -> Triple(GbWarning, DioColors.WarningBg, R.drawable.gb_ic_alert)
    ReminderUrgency.OVERDUE -> Triple(GbError, DioColors.DangerBg, R.drawable.gb_ic_alert)
}

private fun urgencyLabel(urgency: ReminderUrgency): String = when (urgency) {
    ReminderUrgency.UNSET -> "Not Set"
    ReminderUrgency.OK -> "Good"
    ReminderUrgency.DUE_SOON -> "Soon"
    ReminderUrgency.OVERDUE -> "Overdue"
}

private fun mileageHealthBadge(status: MileageHealthStatus): Triple<Color, Color, Int?> = when (status) {
    MileageHealthStatus.NEED_MORE_DATA -> Triple(GbTextSecondary, GbSurfaceElevated, null)
    MileageHealthStatus.EXCELLENT -> Triple(GbSuccess, DioColors.SuccessBg, R.drawable.gb_ic_check)
    MileageHealthStatus.GOOD -> Triple(GbPrimary, GbSurfaceElevated, R.drawable.gb_ic_chart)
    MileageHealthStatus.WATCH -> Triple(GbWarning, DioColors.WarningBg, R.drawable.gb_ic_alert)
    MileageHealthStatus.DROPPING_ALERT -> Triple(GbAccentOrange, DioColors.DangerBg, R.drawable.gb_ic_alert)
}

private fun mileageHealthLabel(status: MileageHealthStatus): String = when (status) {
    MileageHealthStatus.NEED_MORE_DATA -> "Need 2 Fills"
    MileageHealthStatus.EXCELLENT -> "Healthy"
    MileageHealthStatus.GOOD -> "Steady"
    MileageHealthStatus.WATCH -> "Slight Drop"
    MileageHealthStatus.DROPPING_ALERT -> "Dropping!"
}

fun formatNumberComma(value: Int): String =
    String.format(Locale.US, "%,d", value)
