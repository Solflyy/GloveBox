package com.diolog.tracker.ui

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diolog.tracker.R
import com.diolog.tracker.data.FuelEntry
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.round

/**
 * Screen 5: Full-screen Add Fuel Entry matching the clean card-row layout and Full/Partial pills.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddFuelSheet(
    editingEntry: FuelEntry?,
    scanState: ScanSessionState,
    lastKnownOdoKm: Double,
    lastFuelPricePerLiter: Double?,
    hasGeminiKey: Boolean,
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    onRetryAiScan: () -> Unit,
    onSave: (
        editingId: Long,
        timestampMillis: Long,
        odometerKm: Double,
        liters: Double,
        priceInr: Double,
        isFullTank: Boolean,
        notes: String,
        photoPath: String?,
        source: String
    ) -> Unit
) {
    val zone = ZoneId.systemDefault()

    var odoText by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.odometerKm?.let { formatCleanNumber(it) } ?: "")
    }
    var litersText by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.liters?.let { formatCleanNumber(it) } ?: "")
    }
    var priceText by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.priceInr?.let { formatCleanNumber(it) } ?: "")
    }
    var rateText by remember(editingEntry?.id) {
        mutableStateOf(
            editingEntry?.pricePerLiter?.takeIf { it > 0 }?.let { formatCleanNumber(it) }
                ?: lastFuelPricePerLiter?.takeIf { it > 0 }?.let { formatCleanNumber(it) }
                ?: ""
        )
    }
    var notesText by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.notes ?: "")
    }
    var isFullTank by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.isFullTank ?: true)
    }
    var timestampMillis by remember(editingEntry?.id) {
        mutableLongStateOf(editingEntry?.timestampMillis ?: System.currentTimeMillis())
    }
    var lastAutoNotes by remember(editingEntry?.id) { mutableStateOf("") }
    var showRawText by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scanState.extracted) {
        val ext = scanState.extracted
        ext.odometerKm?.let { odoText = formatCleanNumber(it) }
        ext.liters?.let { litersText = formatCleanNumber(it) }
        ext.priceInr?.let { priceText = formatCleanNumber(it) }
        ext.pricePerLiter?.let { rateText = formatCleanNumber(it) }
        ext.timestampMillis?.let { timestampMillis = it }
        if (!ext.notes.isNullOrBlank() && (notesText.isBlank() || notesText == lastAutoNotes)) {
            notesText = ext.notes
            lastAutoNotes = ext.notes
        }
    }

    val previewBitmaps = remember(scanState.savedPhotoPaths, scanState.savedPhotoPath) {
        val paths = scanState.savedPhotoPaths.ifEmpty { listOfNotNull(scanState.savedPhotoPath) }
        paths.mapNotNull { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            }.getOrNull()
        }
    }

    val dateTime = Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalDateTime()
    val dateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())
    val timeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(GbBackground)
                .systemBarsPadding()
        ) {
            GbScreenTopBar(
                title = if (editingEntry != null) "Edit Fuel Entry" else "Add Fuel Entry",
                onBack = onDismiss,
                trailing = {
                    Icon(
                        painterResource(R.drawable.gb_ic_camera),
                        contentDescription = "Scan",
                        tint = GbPrimary,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(onClick = onTakePhoto)
                    )
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick OCR / Multi-Photo (Bill + Odometer + UPI Receipt) scan pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onTakePhoto,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(painterResource(R.drawable.gb_ic_camera), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Click Photo", fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onPickPhoto,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(painterResource(R.drawable.gb_ic_folder), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bill / Odo / UPI", fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(
                    text = "Tip: Select up to 4 photos together (Bill + Meter + UPI) to auto-fill everything.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GbTextSecondary
                )

                if (scanState.isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                scanState.statusMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = GbPrimary)
                }
                scanState.errorMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = GbError)
                }

                if (previewBitmaps.isNotEmpty()) {
                    GloveBoxCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                previewBitmaps.take(3).forEach { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Scanned photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${previewBitmaps.size} photo(s) • ${scanState.extracted.source}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GbTextPrimary
                                )
                                if (scanState.lastImageUris.isNotEmpty() || scanState.lastImageUri != null) {
                                    Text(
                                        text = if (hasGeminiKey) "Retry all with Gemini AI ->" else "Configure Gemini AI in Profile",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GbPrimary,
                                        modifier = Modifier.clickable { onRetryAiScan() }
                                    )
                                }
                                if (scanState.extracted.rawText.isNotBlank()) {
                                    Text(
                                        text = if (showRawText) "Hide detected text" else "View detected text",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GbTextSecondary,
                                        modifier = Modifier.clickable { showRawText = !showRawText }
                                    )
                                }
                            }
                        }
                    }
                }

                if (showRawText && scanState.extracted.rawText.isNotBlank()) {
                    GloveBoxCard {
                        Text(scanState.extracted.rawText, style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
                    }
                }

                // Exact 5 dark form rows matching Screen 5 showcase
                FuelFormRowCard(
                    iconRes = R.drawable.gb_ic_calendar,
                    label = "Date",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GbSurfaceElevated)
                                    .border(1.dp, GbOutline, RoundedCornerShape(10.dp))
                                    .clickable { showDatePicker = true }
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(dateTime.format(dateFmt), style = NumericMonoSmall, color = GbTextPrimary)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GbSurfaceElevated)
                                    .clickable { showTimePicker = true }
                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                            ) {
                                Text(dateTime.format(timeFmt), style = MaterialTheme.typography.labelSmall, color = GbTextSecondary)
                            }
                        }
                    }
                )

                FuelFormInputRowCard(
                    iconRes = R.drawable.gb_ic_speedometer,
                    label = "Odometer (km)",
                    value = odoText,
                    placeholder = if (lastKnownOdoKm > 0) formatCleanNumber(lastKnownOdoKm) else "41,302.6",
                    onValueChange = { odoText = it; validationError = null }
                )

                FuelFormInputRowCard(
                    iconRes = R.drawable.gb_ic_fuel,
                    label = "Fuel Quantity (L)",
                    value = litersText,
                    placeholder = "4.33",
                    onValueChange = { newVal ->
                        litersText = newVal
                        validationError = null
                        val l = newVal.toDoubleOrNull()
                        val r = rateText.toDoubleOrNull()
                        val p = priceText.toDoubleOrNull()
                        if (l != null && l > 0) {
                            if (p != null && p > 0) {
                                rateText = String.format(Locale.US, "%.2f", p / l)
                            } else if (r != null && r > 0) {
                                priceText = formatCleanNumber(round(l * r * 100.0) / 100.0)
                            }
                        }
                    }
                )

                FuelFormInputRowCard(
                    iconRes = R.drawable.gb_ic_wrench,
                    label = "Total Cost (₹)",
                    value = priceText,
                    placeholder = "500.76",
                    onValueChange = { newVal ->
                        priceText = newVal
                        validationError = null
                        val p = newVal.toDoubleOrNull()
                        val l = litersText.toDoubleOrNull()
                        if (p != null && p > 0 && l != null && l > 0) {
                            rateText = String.format(Locale.US, "%.2f", p / l)
                        }
                    }
                )

                FuelFormInputRowCard(
                    iconRes = R.drawable.gb_ic_wrench,
                    label = "Price per Litre (₹)",
                    value = rateText,
                    placeholder = "102.50",
                    onValueChange = { newVal ->
                        rateText = newVal
                        validationError = null
                        val r = newVal.toDoubleOrNull()
                        val p = priceText.toDoubleOrNull()
                        val l = litersText.toDoubleOrNull()
                        if (r != null && r > 0) {
                            if (p != null && p > 0 && (l == null || l <= 0)) {
                                litersText = formatCleanNumber(round((p / r) * 100.0) / 100.0)
                            } else if (l != null && l > 0 && (p == null || p <= 0)) {
                                priceText = formatCleanNumber(round((l * r) * 100.0) / 100.0)
                            }
                        }
                    }
                )

                val parsedPrice = priceText.toDoubleOrNull()
                val parsedLiters = litersText.toDoubleOrNull()
                val hintRate = rateText.toDoubleOrNull() ?: lastFuelPricePerLiter ?: 102.0
                if (parsedPrice != null && parsedPrice > 0 && (parsedLiters == null || parsedLiters <= 0)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = {
                                val est = round((parsedPrice / hintRate) * 100.0) / 100.0
                                litersText = formatCleanNumber(est)
                                rateText = formatCleanNumber(hintRate)
                            },
                            label = { Text("Estimate L @ ₹${formatCleanNumber(hintRate)}/L") }
                        )
                    }
                }

                // Fill Type pill selector matching Screen 5
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Fill Type",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GbTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FillTypePillButton(
                            label = "Full Tank (FT)",
                            selected = isFullTank,
                            onClick = { isFullTank = true },
                            modifier = Modifier.weight(1f)
                        )
                        FillTypePillButton(
                            label = "Partial (PT)",
                            selected = !isFullTank,
                            onClick = { isFullTank = false },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Station / Notes (Optional)") },
                    placeholder = { Text("e.g. IndianOil, Shell, Highway") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                validationError?.let {
                    Text(text = it, color = GbError, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(6.dp))

                Button(
                    onClick = {
                        val odo = odoText.toDoubleOrNull()
                        val liters = litersText.toDoubleOrNull() ?: 0.0
                        val price = priceText.toDoubleOrNull() ?: 0.0
                        when {
                            odo == null || odo <= 0.0 -> validationError = "Enter a valid odometer KM reading."
                            liters <= 0.0 && price <= 0.0 -> validationError = "Enter at least Total Cost (₹) or Fuel Quantity."
                            else -> {
                                onSave(
                                    editingEntry?.id ?: 0L,
                                    timestampMillis,
                                    odo,
                                    liters,
                                    price,
                                    isFullTank,
                                    notesText,
                                    scanState.savedPhotoPath,
                                    scanState.extracted.source
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                ) {
                    Text(
                        text = if (editingEntry != null) "Update Entry" else "Save Entry",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestampMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { selectedUtcMillis ->
                        val pickedDate = Instant.ofEpochMilli(selectedUtcMillis)
                            .atZone(ZoneId.of("UTC"))
                            .toLocalDate()
                        val existingTime = dateTime.toLocalTime()
                        timestampMillis = LocalDateTime.of(pickedDate, existingTime)
                            .atZone(zone)
                            .toInstant()
                            .toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = dateTime.hour,
            initialMinute = dateTime.minute
        )
        Dialog(onDismissRequest = { showTimePicker = false }) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Select Time", style = MaterialTheme.typography.titleMedium)
                    TimePicker(state = timePickerState)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
                        TextButton(onClick = {
                            val pickedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                            timestampMillis = LocalDateTime.of(dateTime.toLocalDate(), pickedTime)
                                .atZone(zone)
                                .toInstant()
                                .toEpochMilli()
                            showTimePicker = false
                        }) { Text("OK") }
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelFormRowCard(
    iconRes: Int,
    label: String,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GbSurface)
            .border(1.dp, GbOutline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = GbTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = GbTextSecondary)
        }
        trailing()
    }
}

@Composable
private fun FuelFormInputRowCard(
    iconRes: Int,
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    FuelFormRowCard(
        iconRes = iconRes,
        label = label,
        trailing = {
            Box(
                modifier = Modifier
                    .width(140.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GbSurfaceElevated)
                    .border(1.dp, GbOutline.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = NumericMonoSmall,
                        color = GbTextSecondary.copy(alpha = 0.45f),
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = NumericMonoSmall.copy(
                        color = GbTextPrimary,
                        textAlign = TextAlign.End
                    ),
                    cursorBrush = SolidColor(GbPrimary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}

@Composable
private fun FillTypePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) GbPrimary else GbSurface)
            .border(
                width = 1.dp,
                color = if (selected) GbPrimary else GbOutline,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) GbOnPrimary else GbTextPrimary
        )
    }
}

fun formatCleanNumber(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}
