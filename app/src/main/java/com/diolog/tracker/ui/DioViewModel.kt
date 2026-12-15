package com.diolog.tracker.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.diolog.tracker.data.AppSettings
import com.diolog.tracker.data.BikeDocument
import com.diolog.tracker.data.CareTaskRecord
import com.diolog.tracker.data.DioDatabase
import com.diolog.tracker.data.FuelEntry
import com.diolog.tracker.data.PucRecord
import com.diolog.tracker.data.ServiceRecord
import com.diolog.tracker.data.SettingsRepository
import com.diolog.tracker.domain.BikeBrainEngine
import com.diolog.tracker.domain.DashboardSummary
import com.diolog.tracker.domain.MileageCalculator
import com.diolog.tracker.domain.SmartBrainSummary
import com.diolog.tracker.notifications.NotificationHelper
import com.diolog.tracker.notifications.ReminderWorker
import com.diolog.tracker.scan.DocumentDetailKeys
import com.diolog.tracker.scan.DocumentOcrParser
import com.diolog.tracker.scan.ExtractedDocumentData
import com.diolog.tracker.scan.ExtractedFuelData
import com.diolog.tracker.scan.GeminiAiScanner
import com.diolog.tracker.scan.ImageMetadataExtractor
import com.diolog.tracker.scan.OfflineOcrScanner
import com.diolog.tracker.scan.ReceiptAndOdometerParser
import com.diolog.tracker.widgets.GloveBoxWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale

data class MainUiState(
    val fuelEntries: List<FuelEntry> = emptyList(),
    val serviceRecords: List<ServiceRecord> = emptyList(),
    val pucRecords: List<PucRecord> = emptyList(),
    val documents: List<BikeDocument> = emptyList(),
    val careTasks: List<CareTaskRecord> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val summary: DashboardSummary = MileageCalculator.calculateDashboard(
        emptyList(), emptyList(), emptyList(), AppSettings()
    ),
    val brain: SmartBrainSummary = BikeBrainEngine.analyzeBrain(
        emptyList(), emptyList(),
        MileageCalculator.calculateDashboard(emptyList(), emptyList(), emptyList(), AppSettings()),
        AppSettings()
    )
)

data class ScanSessionState(
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastImageUri: Uri? = null,
    val lastImageUris: List<Uri> = emptyList(),
    val savedPhotoPath: String? = null,
    val savedPhotoPaths: List<String> = emptyList(),
    val extracted: ExtractedFuelData = ExtractedFuelData()
)

data class DocScanState(
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val savedPhotoPath: String? = null,
    val savedBackPhotoPath: String? = null,
    val savedPdfPath: String? = null,
    val activeSide: Int = 0, // 0 = Front, 1 = Back
    val extracted: ExtractedDocumentData = ExtractedDocumentData()
)

class DioViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val db = DioDatabase.getInstance(context)
    private val fuelDao = db.fuelDao()
    private val serviceDao = db.serviceDao()
    private val pucDao = db.pucDao()
    private val docDao = db.documentDao()
    private val careTaskDao = db.careTaskDao()
    private val settingsRepo = SettingsRepository(context)

    private val baseFlow = combine(
        fuelDao.observeAllDesc(),
        serviceDao.observeAllDesc(),
        pucDao.observeAllDesc(),
        docDao.observeAll(),
        careTaskDao.observeAllDesc()
    ) { fuels, services, pucs, docs, careTasks ->
        BaseDbSnapshot(fuels, services, pucs, docs, careTasks)
    }

    val uiState: StateFlow<MainUiState> = combine(
        baseFlow,
        settingsRepo.settingsFlow
    ) { snap, settings ->
        val summary = MileageCalculator.calculateDashboard(
            fuelEntries = snap.fuels,
            serviceRecords = snap.services,
            pucRecords = snap.pucs,
            settings = settings
        )
        val brain = BikeBrainEngine.analyzeBrain(
            fuelEntries = snap.fuels,
            documents = snap.docs,
            summary = summary,
            settings = settings,
            serviceRecords = snap.services,
            careTasks = snap.careTasks
        )
        MainUiState(
            fuelEntries = snap.fuels,
            serviceRecords = snap.services,
            pucRecords = snap.pucs,
            documents = snap.docs,
            careTasks = snap.careTasks,
            settings = settings,
            summary = summary,
            brain = brain
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    private data class BaseDbSnapshot(
        val fuels: List<FuelEntry>,
        val services: List<ServiceRecord>,
        val pucs: List<PucRecord>,
        val docs: List<BikeDocument>,
        val careTasks: List<CareTaskRecord>
    )

    private val _scanState = MutableStateFlow(ScanSessionState())
    val scanState: StateFlow<ScanSessionState> = _scanState

    private val _docScanState = MutableStateFlow(DocScanState())
    val docScanState: StateFlow<DocScanState> = _docScanState

    init {
        GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
    }

    fun saveCustomVehiclePhoto(uri: Uri, modelName: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                ImageMetadataExtractor.saveVehiclePhoto(context, uri)
            }
            if (savedPath != null) {
                settingsRepo.updateSettings {
                    it.copy(
                        vehicleImagePath = savedPath,
                        vehicleImageModel = modelName.trim(),
                        useCustomVehicleImage = true
                    )
                }
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun clearCustomVehiclePhoto() {
        viewModelScope.launch {
            val oldPath = uiState.value.settings.vehicleImagePath
            settingsRepo.updateSettings {
                it.copy(
                    vehicleImagePath = "",
                    vehicleImageModel = "",
                    useCustomVehicleImage = false
                )
            }
            if (oldPath.isNotBlank()) {
                withContext(Dispatchers.IO) { runCatching { File(oldPath).delete() } }
            }
        }
    }

    fun resetScanSession(initialEntry: FuelEntry? = null) {
        if (initialEntry == null) {
            _scanState.value = ScanSessionState(
                extracted = ExtractedFuelData(timestampMillis = System.currentTimeMillis())
            )
        } else {
            _scanState.value = ScanSessionState(
                savedPhotoPath = initialEntry.photoPath,
                savedPhotoPaths = listOfNotNull(initialEntry.photoPath),
                extracted = ExtractedFuelData(
                    odometerKm = initialEntry.odometerKm,
                    liters = initialEntry.liters,
                    priceInr = initialEntry.priceInr,
                    pricePerLiter = initialEntry.pricePerLiter,
                    timestampMillis = initialEntry.timestampMillis,
                    notes = initialEntry.notes,
                    source = initialEntry.extractionSource
                )
            )
        }
    }

    fun resetDocScanSession(existing: BikeDocument? = null) {
        val existingFields = existing?.extractedDetailsJson
            ?.takeIf { it.isNotBlank() }
            ?.let { DocumentOcrParser.decodeFieldsJson(it) }
            ?: emptyMap()
        _docScanState.value = DocScanState(
            savedPhotoPath = existing?.photoPath,
            savedBackPhotoPath = existing?.backPhotoPath,
            savedPdfPath = existing?.pdfPath,
            activeSide = 0,
            extracted = ExtractedDocumentData(
                docNumber = existing?.docNumber.orEmpty(),
                expiryDateMillis = existing?.expiryDateMillis,
                detectedDocType = existing?.docType,
                fields = existingFields
            )
        )
    }

    fun setDocActiveSide(side: Int) {
        _docScanState.value = _docScanState.value.copy(activeSide = side.coerceIn(0, 1))
    }

    fun scanDocumentPhoto(uri: Uri) = scanDocumentSidePhoto(uri, isBack = _docScanState.value.activeSide == 1)

    fun scanDocumentSidePhoto(
        uri: Uri,
        isBack: Boolean = false,
        hintedDocType: String? = _docScanState.value.extracted.detectedDocType
    ) {
        viewModelScope.launch {
            val sideLabel = if (isBack) "Back" else "Front"
            _docScanState.value = _docScanState.value.copy(
                isScanning = true,
                activeSide = if (isBack) 1 else 0,
                statusMessage = "Saving & scanning $sideLabel side offline..."
            )
            try {
                val savedPath = withContext(Dispatchers.IO) {
                    ImageMetadataExtractor.saveCompressedScan(
                        context = context,
                        sourceUri = uri,
                        maxDimensionPx = 1800,
                        subfolder = "vault",
                        prefix = if (isBack) "doc_back_" else "doc_"
                    )
                }
                val parsed = OfflineOcrScanner.scanDocument(context, uri, hintedDocType)
                val merged = DocumentOcrParser.mergeExtractedData(
                    existing = _docScanState.value.extracted,
                    incoming = parsed,
                    preferredDocType = hintedDocType ?: parsed.detectedDocType
                )
                val detectedLabel = merged.detectedDocType?.let { type ->
                    BikeBrainEngine.essentialDocOrder.firstOrNull { it.first == type }?.second ?: type
                }
                val fieldCount = merged.fields.size
                _docScanState.value = _docScanState.value.copy(
                    isScanning = false,
                    savedPhotoPath = if (!isBack) (savedPath ?: _docScanState.value.savedPhotoPath) else _docScanState.value.savedPhotoPath,
                    savedBackPhotoPath = if (isBack) (savedPath ?: _docScanState.value.savedBackPhotoPath) else _docScanState.value.savedBackPhotoPath,
                    extracted = merged,
                    statusMessage = when {
                        fieldCount > 0 || merged.docNumber.isNotBlank() || merged.expiryDateMillis != null ->
                            "$sideLabel scanned${detectedLabel?.let { " ($it)" }.orEmpty()} • $fieldCount detail(s) extracted"
                        else ->
                            "$sideLabel photo saved. Scan the other side or fill details below."
                    }
                )
            } catch (e: Exception) {
                _docScanState.value = _docScanState.value.copy(
                    isScanning = false,
                    statusMessage = "Saved $sideLabel image; OCR unavailable (${e.localizedMessage ?: "error"})."
                )
            }
        }
    }

    fun scanDocumentPdf(
        uri: Uri,
        hintedDocType: String? = _docScanState.value.extracted.detectedDocType
    ) {
        viewModelScope.launch {
            _docScanState.value = _docScanState.value.copy(
                isScanning = true,
                statusMessage = "Reading PDF pages & extracting details offline..."
            )
            try {
                val savedPdfPath = withContext(Dispatchers.IO) {
                    ImageMetadataExtractor.savePdfToVault(context, uri, subfolder = "vault", prefix = "doc_pdf_")
                }
                val existingFront = _docScanState.value.savedPhotoPath
                val pdfThumb = if (existingFront.isNullOrBlank() && !savedPdfPath.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                        ImageMetadataExtractor.renderPdfFirstPageThumbnail(context, savedPdfPath)
                    }
                } else {
                    null
                }
                val parsed = OfflineOcrScanner.scanDocumentPdf(context, uri, hintedDocType)
                val merged = DocumentOcrParser.mergeExtractedData(
                    existing = _docScanState.value.extracted,
                    incoming = parsed,
                    preferredDocType = hintedDocType ?: parsed.detectedDocType
                )
                val detectedLabel = merged.detectedDocType?.let { type ->
                    BikeBrainEngine.essentialDocOrder.firstOrNull { it.first == type }?.second ?: type
                }
                val fieldCount = merged.fields.size
                _docScanState.value = _docScanState.value.copy(
                    isScanning = false,
                    savedPhotoPath = existingFront ?: pdfThumb,
                    savedPdfPath = savedPdfPath ?: _docScanState.value.savedPdfPath,
                    extracted = merged,
                    statusMessage = when {
                        fieldCount > 0 || merged.docNumber.isNotBlank() || merged.expiryDateMillis != null ->
                            "PDF attached${detectedLabel?.let { " ($it)" }.orEmpty()} • $fieldCount detail(s) fetched"
                        else ->
                            "PDF saved to Dickey Vault. Verify or enter details below."
                    }
                )
            } catch (e: Exception) {
                _docScanState.value = _docScanState.value.copy(
                    isScanning = false,
                    statusMessage = "PDF scan failed: ${e.localizedMessage ?: "error"}"
                )
            }
        }
    }

    fun scanCroppedDocumentAndAutoSave(
        uri: Uri,
        requestedDocType: String?,
        defaultTitle: String?,
        existing: BikeDocument?,
        onComplete: (savedDoc: BikeDocument?, message: String) -> Unit
    ) = scanCroppedDocumentsAndAutoSave(
        uris = listOf(uri),
        requestedDocType = requestedDocType,
        defaultTitle = defaultTitle,
        existing = existing,
        onComplete = onComplete
    )

    /**
     * Instantly saves 1 or 2 smart-cropped document pages (e.g. Front + Back for RC/DL),
     * extracts rich metadata offline via ML Kit OCR, syncs Bike Brain profile, and updates vault.
     */
    fun scanCroppedDocumentsAndAutoSave(
        uris: List<Uri>,
        requestedDocType: String?,
        defaultTitle: String?,
        existing: BikeDocument?,
        onComplete: (savedDoc: BikeDocument?, message: String) -> Unit
    ) {
        if (uris.isEmpty()) {
            onComplete(null, "No scanned pages received")
            return
        }
        viewModelScope.launch {
            _docScanState.value = _docScanState.value.copy(
                isScanning = true,
                statusMessage = "Cropping & reading ${uris.size} page(s) offline..."
            )
            try {
                val frontUri = uris[0]
                val backUri = uris.getOrNull(1)
                val savedFrontPath = withContext(Dispatchers.IO) {
                    ImageMetadataExtractor.saveCompressedScan(
                        context = context,
                        sourceUri = frontUri,
                        maxDimensionPx = 1800,
                        subfolder = "vault",
                        prefix = "doc_"
                    )
                }
                val savedBackPath = if (backUri != null) {
                    withContext(Dispatchers.IO) {
                        ImageMetadataExtractor.saveCompressedScan(
                            context = context,
                            sourceUri = backUri,
                            maxDimensionPx = 1800,
                            subfolder = "vault",
                            prefix = "doc_back_"
                        )
                    }
                } else null

                val frontParsed = OfflineOcrScanner.scanDocument(context, frontUri, requestedDocType)
                var merged = frontParsed
                val resolvedType = requestedDocType
                    ?: frontParsed.detectedDocType
                    ?: BikeDocument.TYPE_BILL
                if (backUri != null) {
                    val backParsed = OfflineOcrScanner.scanDocument(context, backUri, resolvedType)
                    merged = DocumentOcrParser.mergeExtractedData(merged, backParsed, resolvedType)
                }

                val isEssentialSlot = BikeBrainEngine.essentialDocOrder.any { it.first == resolvedType }
                val matchedExisting = existing ?: if (isEssentialSlot) {
                    uiState.value.documents.firstOrNull { it.docType == resolvedType }
                } else {
                    null
                }
                val existingFields = matchedExisting?.extractedDetailsJson
                    ?.takeIf { it.isNotBlank() }
                    ?.let { DocumentOcrParser.decodeFieldsJson(it) }
                    ?: emptyMap()
                val combinedFields = LinkedHashMap<String, String>(existingFields).apply {
                    putAll(merged.fields)
                }

                val defaultSlotTitle = BikeBrainEngine.essentialDocOrder
                    .firstOrNull { it.first == resolvedType }?.second
                    ?: when (resolvedType) {
                        BikeDocument.TYPE_BILL -> "Service Bill"
                        else -> "Scanned Document"
                    }

                val resolvedTitle = matchedExisting?.title?.takeIf { it.isNotBlank() }
                    ?: defaultTitle?.takeIf { it.isNotBlank() }
                    ?: defaultSlotTitle
                val resolvedNumber = merged.docNumber.takeIf { it.isNotBlank() }
                    ?: matchedExisting?.docNumber.orEmpty()
                val resolvedExpiry = merged.expiryDateMillis ?: matchedExisting?.expiryDateMillis

                val draft = BikeDocument(
                    id = matchedExisting?.id ?: 0L,
                    docType = resolvedType,
                    title = resolvedTitle,
                    docNumber = resolvedNumber.trim(),
                    expiryDateMillis = resolvedExpiry,
                    photoPath = savedFrontPath ?: matchedExisting?.photoPath,
                    backPhotoPath = savedBackPath ?: matchedExisting?.backPhotoPath,
                    pdfPath = matchedExisting?.pdfPath,
                    extractedDetailsJson = DocumentOcrParser.encodeFieldsJson(combinedFields),
                    notes = matchedExisting?.notes.orEmpty(),
                    updatedAtMillis = System.currentTimeMillis()
                )
                val savedDoc = if (draft.id == 0L) {
                    val insertedId = docDao.insert(draft)
                    draft.copy(id = insertedId)
                } else {
                    docDao.update(draft)
                    draft
                }

                syncBikeBrainFromDocument(resolvedType, resolvedNumber, combinedFields)

                _docScanState.value = DocScanState(
                    isScanning = false,
                    statusMessage = "Saved $resolvedTitle",
                    savedPhotoPath = savedDoc.photoPath,
                    savedBackPhotoPath = savedDoc.backPhotoPath,
                    savedPdfPath = savedDoc.pdfPath,
                    extracted = merged.copy(fields = combinedFields)
                )
                settingsRepo.updateSettings { it.copy(lastNotificationSignature = "") }
                ReminderWorker.runImmediateCheck(context)
                GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)

                val detailSummary = listOfNotNull(
                    resolvedNumber.takeIf { it.isNotBlank() },
                    resolvedExpiry?.let {
                        "Exp ${SimpleDateFormat("dd MMM yy", Locale.getDefault()).format(Date(it))}"
                    },
                    combinedFields.size.takeIf { it > 0 }?.let { "$it details" }
                ).joinToString(" • ")

                val msg = if (detailSummary.isNotBlank()) {
                    "Smart-saved $resolvedTitle ($detailSummary)"
                } else {
                    "Smart-cropped & saved $resolvedTitle"
                }
                onComplete(savedDoc, msg)
            } catch (e: Exception) {
                _docScanState.value = _docScanState.value.copy(
                    isScanning = false,
                    statusMessage = "Smart scan failed: ${e.localizedMessage ?: "error"}"
                )
                onComplete(null, "Could not save scanned document: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    fun scanWithOfflineOcr(uri: Uri) = scanMultipleWithOfflineOcr(listOf(uri))

    fun scanMultipleWithOfflineOcr(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _scanState.value = _scanState.value.copy(
                isScanning = true,
                errorMessage = null,
                statusMessage = if (uris.size > 1) "Reading ${uris.size} photos (Bill / Odometer / UPI) offline..." else "Reading photo offline...",
                lastImageUri = uris.first(),
                lastImageUris = (_scanState.value.lastImageUris + uris).distinct()
            )
            try {
                val lastOdo = uiState.value.summary.latestOdometerKm.takeIf { it > 0.0 }
                val newSavedPaths = mutableListOf<String>()
                var merged = _scanState.value.extracted

                for (uri in uris) {
                    val savedPath = withContext(Dispatchers.IO) {
                        ImageMetadataExtractor.saveCompressedScan(context, uri)
                    }
                    if (!savedPath.isNullOrBlank()) newSavedPaths.add(savedPath)
                    val result = OfflineOcrScanner.scanImage(context, uri, lastOdo)
                    merged = ReceiptAndOdometerParser.mergeExtraction(merged, result)
                }

                val allSavedPaths = (_scanState.value.savedPhotoPaths + newSavedPaths).distinct()
                val capturedSummary = buildList {
                    if (merged.odometerKm != null) add("Odo")
                    if (merged.liters != null) add("Liters")
                    if (merged.priceInr != null) add("Amount")
                    if (merged.pricePerLiter != null) add("Rate")
                }

                _scanState.value = _scanState.value.copy(
                    isScanning = false,
                    savedPhotoPath = _scanState.value.savedPhotoPath ?: allSavedPaths.firstOrNull(),
                    savedPhotoPaths = allSavedPaths,
                    extracted = merged,
                    statusMessage = if (capturedSummary.isNotEmpty()) {
                        "Auto-filled ${capturedSummary.joinToString(", ")} from ${uris.size} photo(s)"
                    } else {
                        "Scanned offline (date/time captured). Add Bill / Odo / UPI photo or try AI Scan."
                    }
                )
            } catch (e: Exception) {
                _scanState.value = _scanState.value.copy(
                    isScanning = false,
                    errorMessage = "Could not scan image: ${e.localizedMessage ?: "unknown error"}"
                )
            }
        }
    }

    fun retryWithGeminiAi() {
        val uris = _scanState.value.lastImageUris.ifEmpty {
            listOfNotNull(_scanState.value.lastImageUri)
        }
        if (uris.isEmpty()) {
            _scanState.value = _scanState.value.copy(errorMessage = "Pick or take a photo first.")
            return
        }
        viewModelScope.launch {
            val settings = uiState.value.settings
            _scanState.value = _scanState.value.copy(
                isScanning = true,
                errorMessage = null,
                statusMessage = "Running Smart AI Scan (${uris.size} photo(s))..."
            )
            val lastOdo = uiState.value.summary.latestOdometerKm.takeIf { it > 0.0 }
            when (val res = GeminiAiScanner.scanImages(
                context = context,
                imageUris = uris,
                apiKey = settings.geminiApiKey,
                model = settings.geminiModel,
                lastKnownOdoKm = lastOdo
            )) {
                is GeminiAiScanner.AiScanResult.Success -> {
                    val merged = ReceiptAndOdometerParser.mergeExtraction(_scanState.value.extracted, res.data)
                    _scanState.value = _scanState.value.copy(
                        isScanning = false,
                        extracted = merged,
                        statusMessage = "Smart AI Scan complete — verify & save"
                    )
                }
                is GeminiAiScanner.AiScanResult.Error -> {
                    _scanState.value = _scanState.value.copy(
                        isScanning = false,
                        errorMessage = res.message,
                        statusMessage = null
                    )
                }
            }
        }
    }

    fun saveFuelEntry(
        editingId: Long = 0L,
        timestampMillis: Long,
        odometerKm: Double,
        liters: Double,
        priceInr: Double,
        isFullTank: Boolean,
        notes: String,
        photoPath: String?,
        source: String
    ) {
        viewModelScope.launch {
            val pricePerLiter = if (liters > 0.0 && priceInr > 0.0) priceInr / liters else 0.0
            val entry = FuelEntry(
                id = editingId,
                timestampMillis = timestampMillis,
                odometerKm = odometerKm,
                liters = liters,
                priceInr = priceInr,
                pricePerLiter = pricePerLiter,
                isFullTank = isFullTank,
                notes = notes.trim(),
                photoPath = photoPath,
                extractionSource = source
            )
            if (editingId == 0L) {
                fuelDao.insert(entry)
            } else {
                fuelDao.update(entry)
            }
            ReminderWorker.runImmediateCheck(context)
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun deleteFuelEntry(entry: FuelEntry) {
        viewModelScope.launch {
            fuelDao.delete(entry)
            entry.photoPath?.let { path ->
                withContext(Dispatchers.IO) { runCatching { File(path).delete() } }
            }
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun saveServiceRecord(
        timestampMillis: Long,
        odometerKm: Double,
        costInr: Double,
        serviceType: String,
        notes: String
    ) {
        viewModelScope.launch {
            serviceDao.insert(
                ServiceRecord(
                    timestampMillis = timestampMillis,
                    odometerKm = odometerKm,
                    costInr = costInr,
                    serviceType = serviceType.ifBlank { "Periodic Service" },
                    notes = notes.trim()
                )
            )
            settingsRepo.updateSettings { it.copy(lastNotificationSignature = "") }
            ReminderWorker.runImmediateCheck(context)
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun deleteServiceRecord(record: ServiceRecord) {
        viewModelScope.launch {
            serviceDao.delete(record)
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun savePucRecord(
        timestampMillis: Long,
        validityDays: Int,
        costInr: Double,
        notes: String
    ) {
        viewModelScope.launch {
            val zone = ZoneId.systemDefault()
            val testDate = Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalDate()
            val expiryMillis = testDate.plusDays(validityDays.toLong())
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()

            pucDao.insert(
                PucRecord(
                    timestampMillis = timestampMillis,
                    validityDays = validityDays,
                    expiryMillis = expiryMillis,
                    costInr = costInr,
                    notes = notes.trim()
                )
            )
            settingsRepo.updateSettings { it.copy(lastNotificationSignature = "") }
            ReminderWorker.runImmediateCheck(context)
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun deletePucRecord(record: PucRecord) {
        viewModelScope.launch {
            pucDao.delete(record)
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun saveDocument(
        editingId: Long = 0L,
        docType: String,
        title: String,
        docNumber: String,
        expiryDateMillis: Long?,
        photoPath: String?,
        backPhotoPath: String? = null,
        pdfPath: String? = null,
        detailsMap: Map<String, String> = emptyMap(),
        notes: String
    ) {
        viewModelScope.launch {
            val doc = BikeDocument(
                id = editingId,
                docType = docType,
                title = title.ifBlank { docType },
                docNumber = docNumber.trim(),
                expiryDateMillis = expiryDateMillis,
                photoPath = photoPath,
                backPhotoPath = backPhotoPath,
                pdfPath = pdfPath,
                extractedDetailsJson = DocumentOcrParser.encodeFieldsJson(detailsMap),
                notes = notes.trim(),
                updatedAtMillis = System.currentTimeMillis()
            )
            if (editingId == 0L) {
                docDao.insert(doc)
            } else {
                docDao.update(doc)
            }
            syncBikeBrainFromDocument(docType, docNumber, detailsMap)
            settingsRepo.updateSettings { it.copy(lastNotificationSignature = "") }
            ReminderWorker.runImmediateCheck(context)
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    private suspend fun syncBikeBrainFromDocument(
        docType: String,
        docNumber: String,
        detailsMap: Map<String, String>
    ) {
        if (docType != BikeDocument.TYPE_RC) return
        val owner = detailsMap[DocumentDetailKeys.OWNER_NAME]?.trim().orEmpty()
        val model = detailsMap[DocumentDetailKeys.MAKER_MODEL]?.trim().orEmpty()
        val mfgYear = detailsMap[DocumentDetailKeys.MFG_YEAR]?.toIntOrNull()?.takeIf { it in 1990..2035 }
        val reg = docNumber.trim().uppercase()
        if (owner.isBlank() && model.isBlank() && mfgYear == null && reg.isBlank()) return

        settingsRepo.updateSettings { current ->
            current.copy(
                regNumber = if (reg.isNotBlank() && current.regNumber.isBlank()) reg else current.regNumber,
                ownerName = if (owner.isNotBlank() && current.ownerName.isBlank()) owner else current.ownerName,
                bikeName = if (model.isNotBlank() && !current.profileConfigured && current.bikeName == "Honda Dio 110") {
                    model
                } else {
                    current.bikeName
                },
                vehicleYear = if (mfgYear != null && !current.profileConfigured) mfgYear else current.vehicleYear
            )
        }
    }

    fun deleteDocument(doc: BikeDocument) {
        viewModelScope.launch {
            docDao.delete(doc)
            listOfNotNull(doc.photoPath, doc.backPhotoPath, doc.pdfPath).forEach { path ->
                withContext(Dispatchers.IO) { runCatching { File(path).delete() } }
            }
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun logCareTask(
        taskKey: String,
        title: String,
        odometerKm: Double,
        timestampMillis: Long = System.currentTimeMillis(),
        notes: String = ""
    ) {
        viewModelScope.launch {
            careTaskDao.insert(
                CareTaskRecord(
                    taskKey = taskKey,
                    title = title,
                    odometerKm = odometerKm,
                    timestampMillis = timestampMillis,
                    notes = notes.trim()
                )
            )
        }
    }

    suspend fun exportFullBackupJson(): String = withContext(Dispatchers.IO) {
        val snap = uiState.value
        val root = JSONObject()
        root.put("app", "GloveBox")
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val fuelArr = JSONArray()
        snap.fuelEntries.forEach { e ->
            fuelArr.put(JSONObject().apply {
                put("timestampMillis", e.timestampMillis)
                put("odometerKm", e.odometerKm)
                put("liters", e.liters)
                put("priceInr", e.priceInr)
                put("pricePerLiter", e.pricePerLiter)
                put("isFullTank", e.isFullTank)
                put("notes", e.notes)
                put("extractionSource", e.extractionSource)
            })
        }
        root.put("fuelEntries", fuelArr)

        val svcArr = JSONArray()
        snap.serviceRecords.forEach { s ->
            svcArr.put(JSONObject().apply {
                put("timestampMillis", s.timestampMillis)
                put("odometerKm", s.odometerKm)
                put("costInr", s.costInr)
                put("serviceType", s.serviceType)
                put("notes", s.notes)
            })
        }
        root.put("serviceRecords", svcArr)

        val pucArr = JSONArray()
        snap.pucRecords.forEach { p ->
            pucArr.put(JSONObject().apply {
                put("timestampMillis", p.timestampMillis)
                put("validityDays", p.validityDays)
                put("expiryMillis", p.expiryMillis)
                put("costInr", p.costInr)
                put("notes", p.notes)
            })
        }
        root.put("pucRecords", pucArr)

        val careArr = JSONArray()
        snap.careTasks.forEach { c ->
            careArr.put(JSONObject().apply {
                put("taskKey", c.taskKey)
                put("title", c.title)
                put("odometerKm", c.odometerKm)
                put("timestampMillis", c.timestampMillis)
                put("notes", c.notes)
            })
        }
        root.put("careTasks", careArr)

        root.toString(2)
    }

    suspend fun importFullBackupJson(rawJson: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(rawJson)
        var restored = 0

        root.optJSONArray("fuelEntries")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                fuelDao.insert(
                    FuelEntry(
                        timestampMillis = o.getLong("timestampMillis"),
                        odometerKm = o.getDouble("odometerKm"),
                        liters = o.getDouble("liters"),
                        priceInr = o.getDouble("priceInr"),
                        pricePerLiter = o.optDouble("pricePerLiter", 0.0),
                        isFullTank = o.optBoolean("isFullTank", true),
                        notes = o.optString("notes", ""),
                        extractionSource = o.optString("extractionSource", FuelEntry.SOURCE_MANUAL)
                    )
                )
                restored++
            }
        }
        root.optJSONArray("serviceRecords")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                serviceDao.insert(
                    ServiceRecord(
                        timestampMillis = o.getLong("timestampMillis"),
                        odometerKm = o.getDouble("odometerKm"),
                        costInr = o.optDouble("costInr", 0.0),
                        serviceType = o.optString("serviceType", "Periodic Service"),
                        notes = o.optString("notes", "")
                    )
                )
                restored++
            }
        }
        root.optJSONArray("pucRecords")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                pucDao.insert(
                    PucRecord(
                        timestampMillis = o.getLong("timestampMillis"),
                        validityDays = o.optInt("validityDays", 180),
                        expiryMillis = o.getLong("expiryMillis"),
                        costInr = o.optDouble("costInr", 0.0),
                        notes = o.optString("notes", "")
                    )
                )
                restored++
            }
        }
        root.optJSONArray("careTasks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                careTaskDao.insert(
                    CareTaskRecord(
                        taskKey = o.getString("taskKey"),
                        title = o.getString("title"),
                        odometerKm = o.getDouble("odometerKm"),
                        timestampMillis = o.getLong("timestampMillis"),
                        notes = o.optString("notes", "")
                    )
                )
                restored++
            }
        }
        ReminderWorker.runImmediateCheck(context)
        GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        restored
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepo.updateSettings(transform)
            ReminderWorker.runImmediateCheck(context)
            GloveBoxWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }

    fun sendTestNotification() {
        NotificationHelper.sendTestNotification(context, uiState.value.settings.bikeName)
    }

    suspend fun exportFuelCsvFile(): File = withContext(Dispatchers.IO) {
        val entries = fuelDao.getAllAsc()
        val mileageMap = uiState.value.summary.mileageByEntryId
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "diolog_fuel_export.csv")
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        val sb = StringBuilder()
        sb.appendLine("DateTime,Odometer_KM,Liters,Price_INR,Rate_Per_L,Full_Tank,Mileage_KmPerL,Source,Notes")
        for (e in entries) {
            val dt = fmt.format(Date(e.timestampMillis))
            val mil = mileageMap[e.id]?.let { String.format(Locale.US, "%.2f", it) } ?: ""
            val safeNotes = e.notes.replace("\"", "\"\"")
            sb.appendLine(
                "$dt,${e.odometerKm},${e.liters},${e.priceInr},${String.format(Locale.US, "%.2f", e.pricePerLiter)},${e.isFullTank},$mil,${e.extractionSource},\"$safeNotes\""
            )
        }
        file.writeText(sb.toString())
        file
    }
}
