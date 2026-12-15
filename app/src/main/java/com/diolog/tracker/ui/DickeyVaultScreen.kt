package com.diolog.tracker.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import com.diolog.tracker.R
import com.diolog.tracker.data.BikeDocument
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.DocumentStatusSummary
import com.diolog.tracker.domain.ReminderUrgency
import com.diolog.tracker.scan.DocumentDetailKeys
import com.diolog.tracker.scan.DocumentOcrParser
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val docDateFmt: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())

private fun fmtDocDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(docDateFmt)

private fun docNumberLabel(docType: String): String = when (docType) {
    BikeDocument.TYPE_RC -> "Registration Number"
    BikeDocument.TYPE_INSURANCE -> "Policy Number"
    BikeDocument.TYPE_PUC -> "PUC Certificate No."
    BikeDocument.TYPE_LICENCE -> "Driving Licence No."
    else -> "Bill / Invoice No."
}

private fun supportsFrontBackSides(docType: String): Boolean =
    docType == BikeDocument.TYPE_RC || docType == BikeDocument.TYPE_LICENCE || docType == BikeDocument.TYPE_BILL

@Composable
fun DickeyVaultScreen(
    uiState: MainUiState,
    isSmartScanning: Boolean = false,
    onBackHome: () -> Unit = {},
    onSmartScanDoc: (docType: String?, defaultTitle: String, existing: BikeDocument?) -> Unit,
    onAddOrEditDoc: (docType: String, defaultTitle: String, existing: BikeDocument?) -> Unit,
    onDeleteDoc: (BikeDocument) -> Unit,
    onShareDocImage: (String) -> Unit,
    onOpenDocPdf: (String) -> Unit = {}
) {
    val vault = uiState.brain.dickeyVault
    val extraDocs = uiState.documents.filter { doc ->
        BikeBrainEngine.essentialDocOrder.none { it.first == doc.docType }
    }
    var viewingDoc by remember { mutableStateOf<BikeDocument?>(null) }
    val rcDoc = vault.statuses.firstOrNull { it.docType == BikeDocument.TYPE_RC }?.document
    val rcFields = remember(rcDoc?.extractedDetailsJson) {
        rcDoc?.extractedDetailsJson?.takeIf { it.isNotBlank() }
            ?.let { DocumentOcrParser.decodeFieldsJson(it) }
            ?: emptyMap()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GbBackground)
    ) {
        AtmosphericHeroBackdrop(
            imageRes = R.drawable.card_leather_texture,
            height = 280.dp
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    GbScreenTopBar(
                        title = "Dickey Vault",
                        onBack = onBackHome,
                        trailing = {
                            IconButton(onClick = { onAddOrEditDoc(BikeDocument.TYPE_BILL, "Service Bill", null) }) {
                                Icon(
                                    painterResource(R.drawable.gb_ic_plus),
                                    contentDescription = "Add Bill",
                                    tint = GbTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    )
                    Text(
                        text = "Your vehicle brain & smart document vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GbTextSecondary,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }

            // Stacked Metallic RC Card Deck
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(x = 64.dp, y = 4.dp)
                                .width(235.dp)
                                .height(145.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF27272C), Color(0xFF141417))))
                                .border(1.dp, Color(0xFF33333A), RoundedCornerShape(18.dp))
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = 34.dp, y = 2.dp)
                                .width(245.dp)
                                .height(152.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF38383F), Color(0xFF1D1D22))))
                                .border(1.dp, Color(0xFF45454E), RoundedCornerShape(18.dp))
                        )

                        Box(
                            modifier = Modifier
                                .width(256.dp)
                                .height(162.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFFF3E4CE), Color(0xFFCBB18B)),
                                        start = Offset(0f, 0f),
                                        end = Offset(600f, 400f)
                                    )
                                )
                                .clickable {
                                    if (rcDoc != null) {
                                        viewingDoc = rcDoc
                                    } else {
                                        onAddOrEditDoc(BikeDocument.TYPE_RC, "RC Book", null)
                                    }
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                for (i in 0..4) {
                                    val yOff = size.height * (0.55f + i * 0.08f)
                                    val p = Path().apply {
                                        moveTo(0f, yOff)
                                        cubicTo(
                                            size.width * 0.35f, yOff - 28f,
                                            size.width * 0.65f, yOff + 28f,
                                            size.width, yOff - 10f
                                        )
                                    }
                                    drawPath(
                                        path = p,
                                        color = Color(0xFF8A7250).copy(alpha = 0.22f),
                                        style = Stroke(width = 2f)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Text(
                                            text = "RC",
                                            fontSize = 30.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF161513)
                                        )
                                        Text(
                                            text = "Registration Certificate",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF3E3830)
                                        )
                                    }
                                    Icon(
                                        painterResource(R.drawable.gb_ic_shield),
                                        contentDescription = null,
                                        tint = Color(0xFF5A4C3A),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = rcDoc?.docNumber?.takeIf { it.isNotBlank() }
                                            ?: uiState.settings.regNumber.takeIf { it.isNotBlank() }
                                            ?: uiState.settings.bikeName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFF1E1B16)
                                    )
                                    val subRc = rcFields[DocumentDetailKeys.OWNER_NAME]
                                        ?: uiState.settings.ownerName.takeIf { it.isNotBlank() }
                                        ?: rcFields[DocumentDetailKeys.MAKER_MODEL]
                                    if (!subRc.isNullOrBlank()) {
                                        Text(
                                            text = subRc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF473E32),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (vault.essentialReadyCount == 0) {
                            Image(
                                painterResource(R.drawable.gb_ill_empty_documents),
                                contentDescription = null,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(76.dp)
                            )
                        } else if (vault.essentialReadyCount == vault.totalEssentialCount) {
                            Image(
                                painterResource(R.drawable.gb_ill_all_set),
                                contentDescription = null,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .size(72.dp)
                            )
                        }
                    }

                    Text(
                        text = "${vault.essentialReadyCount} of ${vault.totalEssentialCount} Documents",
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        vault.statuses.forEach { st ->
                            val active = st.urgency != ReminderUrgency.UNSET
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (active) GbPrimary else Color(0xFF2B2B31))
                            )
                        }
                    }
                }
            }

            // One-tap Smart Document Scanner (supports Front + Back 2-page scan & auto-extract)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GbPrimaryButton(
                        text = "Smart Scan (Front & Back Auto-Crop)",
                        iconRes = R.drawable.gb_ic_camera,
                        enabled = !isSmartScanning,
                        onClick = { onSmartScanDoc(null, "", null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isSmartScanning) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // 4 Essential Road Document Slots
            items(vault.statuses, key = { it.docType }) { status ->
                CompactDocRowCard(
                    status = status,
                    onClickRow = {
                        val doc = status.document
                        if (doc != null) {
                            viewingDoc = doc
                        } else {
                            onAddOrEditDoc(status.docType, status.label, null)
                        }
                    },
                    onEditClick = { onAddOrEditDoc(status.docType, status.label, status.document) }
                )
            }

            // Service Bills & Warranties
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Service Bills & Warranties",
                        style = MaterialTheme.typography.titleMedium,
                        color = GbTextPrimary
                    )
                    Button(
                        onClick = { onAddOrEditDoc(BikeDocument.TYPE_BILL, "Service Bill", null) },
                        colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(painterResource(R.drawable.gb_ic_plus), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Bill")
                    }
                }
            }

            if (extraDocs.isEmpty()) {
                item {
                    Text(
                        text = "Tap 'Add Bill' to save spare parts invoices, PDF bills, or warranty cards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary
                    )
                }
            } else {
                items(extraDocs, key = { it.id }) { doc ->
                    ExtraDocCard(
                        doc = doc,
                        onEdit = { onAddOrEditDoc(doc.docType, doc.title, doc) },
                        onDelete = { onDeleteDoc(doc) },
                        onViewDoc = { viewingDoc = doc }
                    )
                }
            }
        }
    }

    viewingDoc?.let { doc ->
        DocumentDetailsViewerDialog(
            doc = doc,
            onDismiss = { viewingDoc = null },
            onShareImage = onShareDocImage,
            onOpenPdf = onOpenDocPdf,
            onEdit = {
                viewingDoc = null
                onAddOrEditDoc(doc.docType, doc.title, doc)
            }
        )
    }
}

@Composable
private fun DocumentDetailsViewerDialog(
    doc: BikeDocument,
    onDismiss: () -> Unit,
    onShareImage: (String) -> Unit,
    onOpenPdf: (String) -> Unit,
    onEdit: () -> Unit
) {
    val hasFront = !doc.photoPath.isNullOrBlank() && File(doc.photoPath).exists()
    val hasBack = !doc.backPhotoPath.isNullOrBlank() && File(doc.backPhotoPath).exists()
    val hasPdf = !doc.pdfPath.isNullOrBlank() && File(doc.pdfPath).exists()
    var activePage by remember(doc.id) { mutableIntStateOf(if (hasFront) 0 else if (hasBack) 1 else 0) }
    var showZoomViewer by remember(doc.id) { mutableStateOf(false) }
    val shownPath = if (activePage == 1 && hasBack) doc.backPhotoPath else doc.photoPath
    val bmp = remember(shownPath) {
        shownPath?.let { p -> runCatching { BitmapFactory.decodeFile(p) }.getOrNull() }
    }
    val detailsMap = remember(doc.extractedDetailsJson) {
        DocumentOcrParser.decodeFieldsJson(doc.extractedDetailsJson)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GloveBoxCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .systemBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(doc.title, style = MaterialTheme.typography.titleLarge, color = GbTextPrimary)
                        if (doc.docNumber.isNotBlank()) {
                            Text(
                                text = doc.docNumber,
                                style = MaterialTheme.typography.bodyMedium,
                                color = GbPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    doc.expiryDateMillis?.let { exp ->
                        GbStatusChip(
                            text = "Exp ${fmtDocDate(exp)}",
                            fgColor = GbPrimary,
                            bgColor = GbSurfaceElevated,
                            iconRes = null
                        )
                    }
                }

                if (hasFront && hasBack) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SideSwitchPill(
                            label = "Front Side",
                            selected = activePage == 0,
                            modifier = Modifier.weight(1f),
                            onClick = { activePage = 0 }
                        )
                        SideSwitchPill(
                            label = "Back Side",
                            selected = activePage == 1,
                            modifier = Modifier.weight(1f),
                            onClick = { activePage = 1 }
                        )
                    }
                }

                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF101013))
                            .clickable { showZoomViewer = true }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = doc.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(1.dp, GbPrimary.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .clickable { showZoomViewer = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Tap to Zoom",
                                style = MaterialTheme.typography.labelMedium,
                                color = GbPrimary
                            )
                        }
                    }
                }

                if (hasPdf) {
                    FilledTonalButton(
                        onClick = { doc.pdfPath?.let(onOpenPdf) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(painterResource(R.drawable.gb_ic_document), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Full PDF Document", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (detailsMap.isNotEmpty() || doc.notes.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GbSurfaceElevated)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Smart Brain Extracted Details",
                            style = MaterialTheme.typography.labelLarge,
                            color = GbPrimary
                        )
                        HorizontalDivider(color = GbOutline.copy(alpha = 0.5f))
                        detailsMap.forEach { (key, value) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GbTextSecondary,
                                    modifier = Modifier.weight(0.42f)
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GbTextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(0.58f)
                                )
                            }
                        }
                        if (doc.notes.isNotBlank()) {
                            HorizontalDivider(color = GbOutline.copy(alpha = 0.35f))
                            Text(
                                text = "Notes: ${doc.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = GbTextSecondary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (shownPath != null) {
                        OutlinedButton(
                            onClick = { showZoomViewer = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Zoom", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onShareImage(shownPath) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Share", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Edit", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    GbPrimaryButton(
                        text = "Close",
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showZoomViewer && shownPath != null) {
        FullScreenDocumentZoomDialog(
            title = doc.title,
            frontPath = doc.photoPath.takeIf { hasFront },
            backPath = doc.backPhotoPath.takeIf { hasBack },
            initialSide = activePage,
            onShare = onShareImage,
            onDismiss = { showZoomViewer = false }
        )
    }
}

@Composable
private fun FullScreenDocumentZoomDialog(
    title: String,
    frontPath: String?,
    backPath: String?,
    initialSide: Int = 0,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeSide by remember(frontPath, backPath) {
        mutableIntStateOf(if (initialSide == 1 && backPath != null) 1 else if (frontPath != null) 0 else 1)
    }
    val currentPath = if (activeSide == 1 && backPath != null) backPath else frontPath ?: backPath
    val bmp = remember(currentPath) {
        currentPath?.let { p -> runCatching { BitmapFactory.decodeFile(p) }.getOrNull() }
    }
    var scale by remember(currentPath) { mutableFloatStateOf(1f) }
    var offset by remember(currentPath) { mutableStateOf(Offset.Zero) }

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
            // Top bar with Back / Title / Side Toggle / Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = GbTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (frontPath != null && backPath != null) {
                            if (activeSide == 1) "Back Side • Pinch or double-tap to zoom" else "Front Side • Pinch or double-tap to zoom"
                        } else {
                            "Pinch or double-tap to zoom"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (frontPath != null && backPath != null) {
                    OutlinedButton(
                        onClick = {
                            activeSide = if (activeSide == 0) 1 else 0
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (activeSide == 0) "Show Back" else "Show Front", maxLines = 1, softWrap = false)
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GbSurfaceElevated)
                ) {
                    Icon(
                        painterResource(R.drawable.gb_ic_close),
                        contentDescription = "Close Zoom",
                        tint = GbTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Zoomable Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .background(Color(0xFF050607))
                    .pointerInput(currentPath) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            val newOffset = if (newScale > 1f) {
                                val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                                val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                                Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                    y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                )
                            } else {
                                Offset.Zero
                            }
                            scale = newScale
                            offset = newOffset
                        }
                    }
                    .pointerInput(currentPath) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                } else {
                    Text("Image unavailable", color = GbTextSecondary)
                }
            }

            // Bottom zoom controls bar cleanly padded above navigation bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GbSurface)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val next = (scale - 0.5f).coerceIn(1f, 5f)
                        scale = next
                        if (next <= 1f) offset = Offset.Zero
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("- Out", maxLines = 1, softWrap = false)
                }

                Box(
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(GbSurfaceElevated)
                        .clickable {
                            scale = 1f
                            offset = Offset.Zero
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (scale <= 1.01f) "Fit" else "${(scale * 100).roundToInt()}%",
                        style = NumericMonoSmall,
                        color = GbPrimary,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = {
                        scale = (scale + 0.5f).coerceIn(1f, 5f)
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("+ In", maxLines = 1, softWrap = false)
                }

                if (currentPath != null) {
                    GbPrimaryButton(
                        text = "Share",
                        onClick = { onShare(currentPath) },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SideSwitchPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) GbPrimary.copy(alpha = 0.18f) else GbSurfaceElevated)
            .border(
                width = 1.dp,
                color = if (selected) GbPrimary else GbOutline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) GbPrimary else GbTextSecondary,
                maxLines = 1
            )
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = GbSuccess
                )
            }
        }
    }
}

@Composable
private fun CompactDocRowCard(
    status: DocumentStatusSummary,
    onClickRow: () -> Unit,
    onEditClick: () -> Unit
) {
    val iconRes = when (status.docType) {
        BikeDocument.TYPE_INSURANCE -> R.drawable.gb_ic_insurance
        BikeDocument.TYPE_PUC -> R.drawable.gb_ic_shield
        BikeDocument.TYPE_LICENCE -> R.drawable.gb_ic_license
        else -> R.drawable.gb_ic_document
    }
    val doc = status.document
    val summarySnippet = remember(doc?.extractedDetailsJson) {
        doc?.let { DocumentOcrParser.buildSummaryLine(it) }.orEmpty()
    }
    val hasFront = !doc?.photoPath.isNullOrBlank() && File(doc!!.photoPath!!).exists()
    val hasBack = !doc?.backPhotoPath.isNullOrBlank() && File(doc!!.backPhotoPath!!).exists()
    val hasPdf = !doc?.pdfPath.isNullOrBlank() && File(doc!!.pdfPath!!).exists()
    val attachmentBadges = buildList {
        if (hasFront && hasBack) add("Front+Back")
        else if (hasFront) add("Front")
        else if (hasBack) add("Back")
        if (hasPdf) add("PDF")
    }

    GloveBoxCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClickRow)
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = GbPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = GbTextPrimary
                    )
                    if (doc != null && (doc.docNumber.isNotBlank() || summarySnippet.isNotBlank() || attachmentBadges.isNotEmpty())) {
                        val line1 = buildString {
                            if (doc.docNumber.isNotBlank()) append(doc.docNumber)
                            if (attachmentBadges.isNotEmpty()) {
                                if (isNotEmpty()) append(" • ")
                                append(attachmentBadges.joinToString(" + "))
                            }
                        }
                        if (line1.isNotBlank()) {
                            Text(
                                text = line1,
                                style = MaterialTheme.typography.bodySmall,
                                color = GbTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (summarySnippet.isNotBlank()) {
                            Text(
                                text = summarySnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = GbPrimary.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (status.urgency != ReminderUrgency.UNSET) {
                    val (fg, bg) = when (status.urgency) {
                        ReminderUrgency.OK -> GbSuccess to DioColors.SuccessBg
                        ReminderUrgency.DUE_SOON -> GbWarning to DioColors.WarningBg
                        ReminderUrgency.OVERDUE -> GbError to DioColors.DangerBg
                        ReminderUrgency.UNSET -> GbTextSecondary to GbSurfaceElevated
                    }
                    val badgeText = when {
                        status.urgency == ReminderUrgency.OK && status.daysLeft != null -> "Valid ${status.daysLeft}d"
                        else -> BikeBrainEngine.formatDaysBadge(status.daysLeft)
                    }
                    GbStatusChip(
                        text = badgeText,
                        fgColor = fg,
                        bgColor = bg,
                        iconRes = null
                    )
                } else {
                    Text(
                        text = "Scan / PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = GbTextSecondary,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onEditClick)
                            .padding(horizontal = 4.dp, vertical = 14.dp)
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.gb_ic_chevron_right),
                        contentDescription = "Edit or Scan",
                        tint = GbTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtraDocCard(
    doc: BikeDocument,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewDoc: () -> Unit
) {
    val thumb = remember(doc.photoPath) {
        doc.photoPath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            }.getOrNull()
        }
    }
    val hasPdf = !doc.pdfPath.isNullOrBlank() && File(doc.pdfPath).exists()
    val hasBack = !doc.backPhotoPath.isNullOrBlank() && File(doc.backPhotoPath).exists()
    val summary = remember(doc.extractedDetailsJson) { DocumentOcrParser.buildSummaryLine(doc) }

    GloveBoxCard(modifier = Modifier.clickable(onClick = onViewDoc)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = doc.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(doc.title, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
                val meta = buildString {
                    if (doc.docNumber.isNotBlank()) append("${doc.docNumber} • ")
                    append("Updated ${fmtDocDate(doc.updatedAtMillis)}")
                    if (hasBack) append(" • F+B")
                    if (hasPdf) append(" • PDF")
                }
                Text(meta, style = MaterialTheme.typography.bodySmall, color = GbTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (summary.isNotBlank()) {
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = GbPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.gb_ic_chevron_right), contentDescription = "Edit", tint = GbTextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.gb_ic_close), contentDescription = "Delete", tint = GbError, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDocumentDialog(
    docType: String,
    defaultTitle: String,
    existing: BikeDocument?,
    docScanState: DocScanState,
    onDismiss: () -> Unit,
    onSmartScan: (activeSide: Int) -> Unit,
    onTakePhoto: (activeSide: Int) -> Unit,
    onPickPhoto: (activeSide: Int) -> Unit,
    onPickPdf: () -> Unit,
    onSave: (
        id: Long,
        docType: String,
        title: String,
        docNumber: String,
        expiryMillis: Long?,
        photoPath: String?,
        backPhotoPath: String?,
        pdfPath: String?,
        detailsMap: Map<String, String>,
        notes: String
    ) -> Unit
) {
    var titleText by remember(existing) { mutableStateOf(existing?.title ?: defaultTitle) }
    var numberText by remember(existing) { mutableStateOf(existing?.docNumber ?: "") }
    var notesText by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var expiryMillis by remember(existing) { mutableStateOf(existing?.expiryDateMillis) }
    var showExpiryPicker by remember { mutableStateOf(false) }
    var activeSide by remember(existing) { mutableIntStateOf(0) } // 0 = Front, 1 = Back

    val orderedKeys = remember(docType) { DocumentDetailKeys.orderedKeysForType(docType) }
    val fieldValues = remember(existing) {
        mutableStateMapOf<String, String>().apply {
            existing?.extractedDetailsJson?.takeIf { it.isNotBlank() }?.let { json ->
                putAll(DocumentOcrParser.decodeFieldsJson(json))
            }
        }
    }

    LaunchedEffect(docScanState.extracted) {
        if (docScanState.extracted.docNumber.isNotBlank()) {
            numberText = docScanState.extracted.docNumber
        }
        docScanState.extracted.expiryDateMillis?.let { expiryMillis = it }
        docScanState.extracted.fields.forEach { (k, v) ->
            if (v.isNotBlank()) {
                fieldValues[k] = v
            }
        }
    }

    val frontPhotoPath = docScanState.savedPhotoPath ?: existing?.photoPath
    val backPhotoPath = docScanState.savedBackPhotoPath ?: existing?.backPhotoPath
    val pdfPath = docScanState.savedPdfPath ?: existing?.pdfPath
    val frontThumb = remember(frontPhotoPath) {
        frontPhotoPath?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    }
    val backThumb = remember(backPhotoPath) {
        backPhotoPath?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    }
    val showSides = supportsFrontBackSides(docType)
    val activeSideName = if (activeSide == 1) "Back" else "Front"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Add $defaultTitle" else "Update $defaultTitle",
                color = GbTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showSides) {
                    Text(
                        text = "Capture Both Sides (Front + Back)",
                        style = MaterialTheme.typography.labelMedium,
                        color = GbTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SideSwitchPill(
                            label = "Front Side",
                            selected = activeSide == 0,
                            badge = if (frontPhotoPath != null) "✓" else null,
                            modifier = Modifier.weight(1f),
                            onClick = { activeSide = 0 }
                        )
                        SideSwitchPill(
                            label = "Back Side",
                            selected = activeSide == 1,
                            badge = if (backPhotoPath != null) "✓" else null,
                            modifier = Modifier.weight(1f),
                            onClick = { activeSide = 1 }
                        )
                    }
                }

                // Side thumbnail previews
                val shownThumb = if (activeSide == 1) backThumb else frontThumb
                if (shownThumb != null) {
                    Image(
                        bitmap = shownThumb.asImageBitmap(),
                        contentDescription = "$activeSideName Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(124.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                // PDF attachment pill
                if (!pdfPath.isNullOrBlank() && File(pdfPath).exists()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DioColors.SuccessBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painterResource(R.drawable.gb_ic_document),
                            contentDescription = null,
                            tint = GbSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "PDF Attached: ${File(pdfPath).name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = GbSuccess,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Capture actions: Smart Scan, Camera, Gallery Photo, Upload PDF
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onSmartScan(activeSide) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(painterResource(R.drawable.gb_ic_camera), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (showSides) "Smart Scan ($activeSideName)" else "Smart Scan",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onPickPdf,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(painterResource(R.drawable.gb_ic_document), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Upload PDF", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onTakePhoto(activeSide) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (showSides) "Camera ($activeSideName)" else "Camera",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { onPickPhoto(activeSide) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (showSides) "Photo ($activeSideName)" else "Photo",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (docScanState.isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                docScanState.statusMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = GbPrimary)
                }

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = numberText,
                    onValueChange = { numberText = it.uppercase() },
                    label = { Text(docNumberLabel(docType)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { showExpiryPicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = expiryMillis?.let { "Valid Upto: ${fmtDocDate(it)}" }
                            ?: if (docType == BikeDocument.TYPE_BILL) "Set Warranty / Expiry (Optional)" else "Set Valid Upto / Expiry Date",
                        maxLines = 1
                    )
                }

                HorizontalDivider(color = GbOutline.copy(alpha = 0.5f))
                Text(
                    text = "Extracted Vehicle & Policy Details",
                    style = MaterialTheme.typography.labelLarge,
                    color = GbPrimary
                )

                // Structured detail fields specific to this document type
                val allKeys = remember(orderedKeys, fieldValues.keys.toList()) {
                    (orderedKeys + fieldValues.keys).distinct()
                }
                allKeys.forEach { fieldKey ->
                    OutlinedTextField(
                        value = fieldValues[fieldKey].orEmpty(),
                        onValueChange = { newVal ->
                            if (newVal.isBlank()) {
                                fieldValues.remove(fieldKey)
                            } else {
                                fieldValues[fieldKey] = newVal
                            }
                        },
                        label = { Text(fieldKey) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Extra Notes / Agent Contact (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanMap = fieldValues.entries
                        .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                        .associate { it.key.trim() to it.value.trim() }
                    onSave(
                        existing?.id ?: 0L,
                        docType,
                        titleText.ifBlank { defaultTitle },
                        numberText.trim(),
                        expiryMillis,
                        frontPhotoPath,
                        backPhotoPath,
                        pdfPath,
                        cleanMap,
                        notesText.trim()
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GbPrimary, contentColor = GbOnPrimary),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save to Vault")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )

    if (showExpiryPicker) {
        val dpState = rememberDatePickerState(
            initialSelectedDateMillis = expiryMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showExpiryPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dpState.selectedDateMillis?.let { expiryMillis = it }
                        showExpiryPicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showExpiryPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dpState)
        }
    }
}
