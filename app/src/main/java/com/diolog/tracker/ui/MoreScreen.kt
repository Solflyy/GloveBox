package com.diolog.tracker.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.diolog.tracker.BuildConfig
import com.diolog.tracker.R

@Composable
fun MoreScreen(
    uiState: MainUiState,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onOpenVehicleProfile: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onOpenWidgetsGallery: () -> Unit,
    onSendTestNotification: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit
) {
    var showNotifDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        AtmosphericHeroBackdrop(
            imageRes = R.drawable.home_coastal_sunset,
            height = 230.dp
        )

        Column(modifier = Modifier.fillMaxSize()) {
            GbScreenTopBar(
                title = "Profile & Settings",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Circular Avatar Hero Card matching Screen 10 showcase
                item {
                    GloveBoxCard(
                        modifier = Modifier.clickable(onClick = onOpenVehicleProfile)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1A1916))
                                    .border(1.5.dp, GbPrimary.copy(alpha = 0.45f), CircleShape)
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                VehicleHeroImage(
                                    imagePath = uiState.settings.vehicleImagePath,
                                    bikeName = uiState.settings.bikeName,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = uiState.settings.bikeName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = GbTextPrimary
                                )
                                val sub = buildString {
                                    if (uiState.summary.latestOdometerKm > 0) {
                                        append("${formatCleanNumber(uiState.summary.latestOdometerKm)} km")
                                    } else {
                                        append("${uiState.settings.engineCc}cc")
                                    }
                                    if (uiState.settings.regNumber.isNotBlank()) {
                                        append(" • ${uiState.settings.regNumber}")
                                    }
                                }
                                Text(sub, style = NumericMonoSmall, color = GbTextSecondary)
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

                item {
                    MoreMenuRow(
                        iconRes = R.drawable.gb_ic_bike,
                        title = "Vehicle Profile",
                        subtitle = "Model, year, photo & ownership",
                        onClick = onOpenVehicleProfile
                    )
                }
                item {
                    MoreMenuRow(
                        iconRes = R.drawable.gb_ic_calendar,
                        title = "Service & Reminder Defaults",
                        subtitle = "Intervals, alerts",
                        onClick = onOpenSettingsTab
                    )
                }
                item {
                    MoreMenuRow(
                        iconRes = R.drawable.gb_ic_bell,
                        title = "Notifications",
                        subtitle = if (uiState.settings.notificationsEnabled && hasNotificationPermission) "Service, fuel, expiry (Active)" else "Service, fuel, expiry",
                        onClick = { showNotifDialog = true }
                    )
                }
                item {
                    MoreMenuRow(
                        iconRes = R.drawable.gb_ic_settings,
                        title = "Units & Preferences",
                        subtitle = if (uiState.settings.geminiApiKey.isNotBlank()) "km/L, km, ₹ • Smart AI Scan" else "km/L, km, ₹",
                        onClick = onOpenSettingsTab
                    )
                }
                item {
                    MoreMenuRow(
                        iconRes = R.drawable.gb_ic_folder,
                        title = "Data Backup & Restore",
                        subtitle = "CSV export & JSON backup",
                        onClick = { showBackupDialog = true }
                    )
                }
                item {
                    MoreMenuRow(
                        iconRes = R.drawable.gb_ic_chart,
                        title = "Home Screen Widgets",
                        subtitle = "Add Fuel, Service, Dickey & Quick Scan widgets",
                        onClick = onOpenWidgetsGallery
                    )
                }
                item {
                    MoreMenuRow(
                        iconRes = R.drawable.gb_ic_shield,
                        title = "About GloveBox",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        onClick = { showAboutDialog = true }
                    )
                }
            }
        }
    }

    if (showNotifDialog) {
        AlertDialog(
            onDismissRequest = { showNotifDialog = false },
            containerColor = GbSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Notifications", color = GbTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Daily Service & PUC Checks", style = MaterialTheme.typography.bodyLarge, color = GbTextPrimary)
                        Switch(
                            checked = uiState.settings.notificationsEnabled,
                            onCheckedChange = onToggleNotifications
                        )
                    }
                    if (!hasNotificationPermission) {
                        GbPrimaryButton(
                            text = "Allow Notifications",
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GbSecondaryButton(
                        text = "Send Test Notification",
                        onClick = onSendTestNotification,
                        enabled = hasNotificationPermission,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifDialog = false }) { Text("Done") }
            }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = GbSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Data Backup & Export", color = GbTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GbPrimaryButton(
                        text = "Export Fuel Log (CSV)",
                        onClick = { showBackupDialog = false; onExportCsv() },
                        iconRes = R.drawable.gb_ic_document,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GbSecondaryButton(
                        text = "Save Full Backup (JSON)",
                        onClick = { showBackupDialog = false; onBackupJson() },
                        iconRes = R.drawable.gb_ic_folder,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GbSecondaryButton(
                        text = "Restore from Backup (JSON)",
                        onClick = { showBackupDialog = false; onRestoreJson() },
                        iconRes = R.drawable.gb_ic_clock,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = GbSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("About GloveBox", color = GbTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "GloveBox v${BuildConfig.VERSION_NAME} • Honda Dio 110 Edition",
                        style = MaterialTheme.typography.titleMedium,
                        color = GbPrimary
                    )
                    HorizontalDivider(color = GbOutline.copy(alpha = 0.5f))
                    Text(
                        text = "Privacy: All fuel entries, service records, photos, and Dickey documents stay locally on your phone. No background internet, ads, or analytics. Internet is used only if you explicitly tap Smart AI Scan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GbTextSecondary
                    )
                    Text(
                        text = "Disclaimer: Always verify service intervals, tire pressures, and legal PUC/insurance dates against your vehicle's owner manual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun MoreMenuRow(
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
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = GbTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                painterResource(R.drawable.gb_ic_chevron_right),
                contentDescription = null,
                tint = GbTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
