package com.diolog.tracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diolog.tracker.R
import com.diolog.tracker.data.BikeDocument
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.ReminderUrgency
import com.diolog.tracker.widgets.GloveBoxWidgetCatalog
import com.diolog.tracker.widgets.WidgetCatalogItem
import com.diolog.tracker.widgets.WidgetCategory
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun WidgetsGalleryScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onPinWidget: (WidgetCatalogItem) -> Unit
) {
    var selectedCategory by remember { mutableStateOf(WidgetCategory.ALL) }
    val filtered = remember(selectedCategory) {
        if (selectedCategory == WidgetCategory.ALL) {
            GloveBoxWidgetCatalog.items
        } else {
            GloveBoxWidgetCatalog.items.filter { it.category == selectedCategory }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        AtmosphericHeroBackdrop(
            imageRes = R.drawable.guide_forest_road,
            height = 200.dp
        )

        Column(modifier = Modifier.fillMaxSize()) {
            GbScreenTopBar(
                title = "Home Screen Widgets",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = "Android 15 adaptive rounded cards with live Pixel launcher previews. Pin any category below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary
                    )
                }

                // Category Filter Strip
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }

                items(filtered, key = { it.id }) { item ->
                    GloveBoxCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.category.label, style = MaterialTheme.typography.labelMedium, color = GbPrimary)
                                    Text(item.title, style = MaterialTheme.typography.titleLarge, color = GbTextPrimary)
                                }
                                GbStatusChip(
                                    text = item.sizeLabel,
                                    fgColor = GbTextPrimary,
                                    bgColor = GbSurfaceElevated
                                )
                            }

                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = GbTextSecondary
                            )

                            // Live Widget Preview Box
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(GbBackground)
                                    .border(1.dp, GbOutline, RoundedCornerShape(24.dp))
                                    .padding(14.dp)
                            ) {
                                WidgetLivePreview(item.id, uiState)
                            }

                            GbPrimaryButton(
                                text = "Add to Home Screen",
                                onClick = { onPinWidget(item) },
                                iconRes = R.drawable.gb_ic_plus,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetLivePreview(widgetId: String, uiState: MainUiState) {
    val summary = uiState.summary
    val brain = uiState.brain
    val settings = uiState.settings

    when (widgetId) {
        "fuel" -> {
            val avgStr = summary.averageMileageKmPerL?.let { "${BikeBrainEngine.fmt1(it)} km/L" } ?: "-- km/L"
            val rangeStr = if (summary.totalFills > 0) "~${brain.estimatedFullTankRangeKm.roundToInt()} km" else "Add fuel"
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFFF7E5C2), GbPrimary, Color(0xFFE39B43))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(R.drawable.gb_ic_brand_scooter),
                                contentDescription = null,
                                tint = Color(0xFF141414),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(settings.bikeName, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                    }
                    Box(
                        modifier = Modifier
                            .background(GbPrimary, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("+ Log Fuel", style = MaterialTheme.typography.labelMedium, color = GbOnPrimary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PreviewTile("AVG MILEAGE", avgStr, GbPrimary, Modifier.weight(1f))
                    PreviewTile("TANK RANGE", rangeStr, GbTextPrimary, Modifier.weight(1f))
                }
            }
        }

        "service" -> {
            val svc = summary.serviceStatus
            val puc = summary.pucStatus
            val traveled = if (svc.hasBaseline) "${svc.traveledSinceServiceKm.roundToInt()} km" else "-- km"
            val left = if (svc.hasBaseline) "${svc.kmLeftForNextService.roundToInt()} km" else "${settings.serviceIntervalKm} km"
            val pucStr = if (puc.hasBaseline) "${puc.daysLeftForNextPuc}d" else "Not set"
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${settings.bikeName} • Service", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                    Text(
                        text = if (svc.hasBaseline) "${svc.daysLeftForNextService ?: 0}d left" else "Set Service",
                        style = MaterialTheme.typography.labelMedium,
                        color = GbPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    PreviewTile("TRAVELED", traveled, GbTextPrimary, Modifier.weight(1f))
                    PreviewTile("NEXT SVC", left, GbPrimary, Modifier.weight(1f))
                    PreviewTile("PUC LEFT", pucStr, GbSuccess, Modifier.weight(1f))
                }
            }
        }

        "dickey" -> {
            val vault = brain.dickeyVault
            val byType = vault.statuses.associateBy { it.docType }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dickey Vault", style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                    Box(
                        modifier = Modifier
                            .background(GbPrimary, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("${vault.essentialReadyCount}/${vault.totalEssentialCount} Ready", style = MaterialTheme.typography.labelMedium, color = GbOnPrimary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        BikeDocument.TYPE_RC to "RC",
                        BikeDocument.TYPE_INSURANCE to "INS",
                        BikeDocument.TYPE_PUC to "PUC",
                        BikeDocument.TYPE_LICENCE to "DL"
                    ).forEach { (type, short) ->
                        val st = byType[type]
                        val urg = st?.urgency ?: ReminderUrgency.UNSET
                        val col = when (urg) {
                            ReminderUrgency.OK -> GbSuccess
                            ReminderUrgency.DUE_SOON -> GbWarning
                            ReminderUrgency.OVERDUE -> GbError
                            ReminderUrgency.UNSET -> GbTextSecondary
                        }
                        val sub = when (urg) {
                            ReminderUrgency.UNSET -> "Add"
                            ReminderUrgency.OK -> st?.daysLeft?.let { "${it}d" } ?: "Ready"
                            ReminderUrgency.DUE_SOON -> st?.daysLeft?.let { "${it}d" } ?: "Soon"
                            ReminderUrgency.OVERDUE -> "Expired"
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(GbSurfaceElevated, RoundedCornerShape(12.dp))
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(short, style = MaterialTheme.typography.labelLarge, color = col)
                            Text(sub, fontSize = 10.sp, color = GbTextSecondary)
                        }
                    }
                }
            }
        }

        else -> {
            val mileageStr = summary.averageMileageKmPerL?.let { "${BikeBrainEngine.fmt1(it)} km/L" }
                ?: if (summary.latestOdometerKm > 0) "${summary.latestOdometerKm.roundToInt()} km" else "Tap Scan"
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(GbPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(R.drawable.gb_ic_brand_scooter),
                            contentDescription = null,
                            tint = Color(0xFF141414),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(settings.bikeName, style = MaterialTheme.typography.labelMedium, color = GbPrimary)
                }
                Text(brain.headline, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                Text("$mileageStr • ${brain.dickeyVault.essentialReadyCount}/4 Docs", style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 34.dp)
                        .background(GbPrimary, RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Quick Scan", style = MaterialTheme.typography.labelMedium, color = GbOnPrimary)
                }
            }
        }
    }
}

@Composable
private fun PreviewTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(GbSurfaceElevated, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = GbTextSecondary)
        Text(value, style = NumericMonoSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = valueColor)
    }
}
