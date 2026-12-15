package com.diolog.tracker

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diolog.tracker.data.BikeDocument
import com.diolog.tracker.data.FuelEntry
import com.diolog.tracker.notifications.NotificationHelper
import com.diolog.tracker.ui.AddDocumentDialog
import com.diolog.tracker.ui.AddFuelSheet
import com.diolog.tracker.ui.AddPucDialog
import com.diolog.tracker.ui.AddServiceDialog
import com.diolog.tracker.ui.DickeyVaultScreen
import com.diolog.tracker.ui.DioLogTheme
import com.diolog.tracker.ui.DioViewModel
import com.diolog.tracker.ui.GbBackground
import com.diolog.tracker.ui.GbOnPrimary
import com.diolog.tracker.ui.GbOutline
import com.diolog.tracker.ui.GbPrimary
import com.diolog.tracker.ui.GbSurface
import com.diolog.tracker.ui.GbSurfaceElevated
import com.diolog.tracker.ui.GbTextPrimary
import com.diolog.tracker.ui.GbTextSecondary
import com.diolog.tracker.ui.GloveBoxSplashScreen
import com.diolog.tracker.ui.GuideAndProfileHubScreen
import com.diolog.tracker.ui.HomeDashboardScreen
import com.diolog.tracker.ui.LogsHubScreen
import com.diolog.tracker.ui.MoreScreen
import com.diolog.tracker.ui.OnboardingWelcomeScreen
import com.diolog.tracker.ui.ReportsStatisticsScreen
import com.diolog.tracker.ui.ServiceMaintenanceScreen
import com.diolog.tracker.ui.SettingsScreen
import com.diolog.tracker.ui.VehicleProfileDialog
import com.diolog.tracker.ui.WidgetsGalleryScreen
import com.diolog.tracker.widgets.GloveBoxWidgetCatalog
import com.diolog.tracker.widgets.WidgetRoutes
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch
import java.io.File

private data class EditingDocTarget(
    val docType: String,
    val defaultTitle: String,
    val existing: BikeDocument?
)

private data class PendingSmartScanTarget(
    val docType: String?,
    val defaultTitle: String,
    val existing: BikeDocument?,
    val autoSave: Boolean,
    val isBackSide: Boolean = false
)

private enum class OverlayScreen {
    NONE,
    REPORTS,
    PROFILE,
    DEFAULTS_SETTINGS,
    WIDGETS
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class MainActivity : ComponentActivity() {

    private val viewModel: DioViewModel by viewModels()
    private val widgetRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetRouteState.value = intent?.getStringExtra(WidgetRoutes.EXTRA_ROUTE)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            DioLogTheme {
                GloveBoxRoot(
                    viewModel = viewModel,
                    pendingWidgetRoute = widgetRouteState.value,
                    onConsumeWidgetRoute = { widgetRouteState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        widgetRouteState.value = intent.getStringExtra(WidgetRoutes.EXTRA_ROUTE)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GloveBoxRoot(
    viewModel: DioViewModel,
    pendingWidgetRoute: String?,
    onConsumeWidgetRoute: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val docScanState by viewModel.docScanState.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(pendingWidgetRoute == null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var guideSegment by remember { mutableIntStateOf(0) }
    var overlayScreen by remember { mutableStateOf(OverlayScreen.NONE) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var dismissedOnboarding by remember { mutableStateOf(false) }
    var showFuelSheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<FuelEntry?>(null) }
    var showServiceDialog by remember { mutableStateOf(false) }
    var showPucDialog by remember { mutableStateOf(false) }
    var showVehicleProfileDialog by remember { mutableStateOf(false) }
    var editingDocTarget by remember { mutableStateOf<EditingDocTarget?>(null) }

    LaunchedEffect(pendingWidgetRoute) {
        when (pendingWidgetRoute) {
            WidgetRoutes.ROUTE_ADD_FUEL -> {
                showSplash = false
                dismissedOnboarding = true
                overlayScreen = OverlayScreen.NONE
                selectedTab = 1
                editingEntry = null
                viewModel.resetScanSession(null)
                showFuelSheet = true
                onConsumeWidgetRoute()
            }
            WidgetRoutes.ROUTE_SERVICE -> {
                showSplash = false
                dismissedOnboarding = true
                overlayScreen = OverlayScreen.NONE
                selectedTab = 2
                onConsumeWidgetRoute()
            }
            WidgetRoutes.ROUTE_DICKEY -> {
                showSplash = false
                dismissedOnboarding = true
                overlayScreen = OverlayScreen.NONE
                selectedTab = 3
                onConsumeWidgetRoute()
            }
            WidgetRoutes.ROUTE_HOME -> {
                showSplash = false
                dismissedOnboarding = true
                overlayScreen = OverlayScreen.NONE
                selectedTab = 0
                onConsumeWidgetRoute()
            }
        }
    }

    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingDocCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingDocCaptureIsBack by remember { mutableStateOf(false) }
    var pendingSmartScan by remember { mutableStateOf<PendingSmartScanTarget?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted || NotificationHelper.hasNotificationPermission(context)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            showFuelSheet = true
            viewModel.scanWithOfflineOcr(uri)
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            showFuelSheet = true
            viewModel.scanMultipleWithOfflineOcr(uris)
        }
    }

    val takeDocPictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingDocCameraUri
        if (success && uri != null) {
            viewModel.scanDocumentSidePhoto(
                uri = uri,
                isBack = pendingDocCaptureIsBack,
                hintedDocType = editingDocTarget?.docType
            )
        }
    }

    val pickDocMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.scanDocumentSidePhoto(
                uri = uri,
                isBack = pendingDocCaptureIsBack,
                hintedDocType = editingDocTarget?.docType
            )
        }
    }

    val pickDocPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.scanDocumentPdf(uri, hintedDocType = editingDocTarget?.docType)
        }
    }

    val pickVehiclePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.saveCustomVehiclePhoto(uri, uiState.settings.bikeName) { ok ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (ok) "Vehicle photo updated" else "Could not load selected photo"
                    )
                }
            }
        }
    }

    val smartDocScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val target = pendingSmartScan
        pendingSmartScan = null
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pageUris = scanResult?.pages?.mapNotNull { it.imageUri }.orEmpty()
            if (pageUris.isNotEmpty()) {
                if (target?.autoSave == true) {
                    viewModel.scanCroppedDocumentsAndAutoSave(
                        uris = pageUris,
                        requestedDocType = target.docType,
                        defaultTitle = target.defaultTitle,
                        existing = target.existing
                    ) { savedDoc, message ->
                        scope.launch {
                            if (savedDoc != null) {
                                val snack = snackbarHostState.showSnackbar(
                                    message = message,
                                    actionLabel = "Edit",
                                    duration = SnackbarDuration.Long
                                )
                                if (snack == SnackbarResult.ActionPerformed) {
                                    viewModel.resetDocScanSession(savedDoc)
                                    editingDocTarget = EditingDocTarget(
                                        savedDoc.docType,
                                        savedDoc.title,
                                        savedDoc
                                    )
                                }
                            } else {
                                snackbarHostState.showSnackbar(message)
                            }
                        }
                    }
                } else {
                    if (pageUris.size >= 2) {
                        viewModel.scanDocumentSidePhoto(
                            uri = pageUris[0],
                            isBack = false,
                            hintedDocType = target?.docType
                        )
                        viewModel.scanDocumentSidePhoto(
                            uri = pageUris[1],
                            isBack = true,
                            hintedDocType = target?.docType
                        )
                    } else {
                        viewModel.scanDocumentSidePhoto(
                            uri = pageUris[0],
                            isBack = target?.isBackSide == true,
                            hintedDocType = target?.docType
                        )
                    }
                }
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportFullBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Backup saved successfully")
                }.onFailure {
                    snackbarHostState.showSnackbar("Backup failed: ${it.localizedMessage}")
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: error("Could not read file")
                    viewModel.importFullBackupJson(raw)
                }.onSuccess { count ->
                    snackbarHostState.showSnackbar("Restored $count item(s)")
                }.onFailure {
                    snackbarHostState.showSnackbar("Restore failed: ${it.localizedMessage}")
                }
            }
        }
    }

    fun launchCameraScan(resetFirst: Boolean) {
        if (resetFirst) {
            editingEntry = null
            viewModel.resetScanSession(null)
        }
        val photoFile = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    fun launchPhotoPicker(resetFirst: Boolean) {
        if (resetFirst) {
            editingEntry = null
            viewModel.resetScanSession(null)
        }
        pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun launchDocCamera(isBack: Boolean = false) {
        pendingDocCaptureIsBack = isBack
        val photoFile = File(context.cacheDir, "doc_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingDocCameraUri = uri
        takeDocPictureLauncher.launch(uri)
    }

    fun launchDocPicker(isBack: Boolean = false) {
        pendingDocCaptureIsBack = isBack
        pickDocMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun launchDocPdfPicker() {
        pickDocPdfLauncher.launch(arrayOf("application/pdf"))
    }

    fun launchSmartDocumentScanner(
        docType: String?,
        defaultTitle: String,
        existing: BikeDocument?,
        autoSave: Boolean,
        isBackSide: Boolean = false
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            launchDocCamera(isBackSide)
            return
        }
        val allowTwoPages = autoSave || docType == null || docType == BikeDocument.TYPE_RC || docType == BikeDocument.TYPE_LICENCE
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(if (allowTwoPages) 2 else 1)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        pendingSmartScan = PendingSmartScanTarget(docType, defaultTitle, existing, autoSave, isBackSide)
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                smartDocScannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { err ->
                pendingSmartScan = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Smart scanner unavailable (${err.localizedMessage ?: "error"}) — opening camera"
                    )
                }
                if (!autoSave) {
                    launchDocCamera(isBackSide)
                }
            }
    }

    fun exportCsv() {
        scope.launch {
            runCatching {
                val file = viewModel.exportFuelCsvFile()
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Export Fuel Log CSV"))
            }.onFailure {
                snackbarHostState.showSnackbar("Export failed: ${it.localizedMessage}")
            }
        }
    }

    fun shareSavedImage(path: String) {
        runCatching {
            val file = File(path)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Bike Document"))
        }
    }

    fun openOrSharePdf(path: String) {
        runCatching {
            val file = File(path)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (viewIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(Intent.createChooser(viewIntent, "Open Document PDF"))
            } else {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Document PDF"))
            }
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Could not open PDF") }
        }
    }

    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val showOnboarding = !uiState.settings.profileConfigured &&
        uiState.fuelEntries.isEmpty() &&
        !dismissedOnboarding

    if (showSplash) {
        GloveBoxSplashScreen(onFinished = { showSplash = false })
    } else if (showOnboarding) {
        OnboardingWelcomeScreen(
            bikeName = uiState.settings.bikeName,
            onGetStarted = {
                dismissedOnboarding = true
                showVehicleProfileDialog = true
            },
            onSkip = { dismissedOnboarding = true }
        )
    } else {
        BackHandler(enabled = overlayScreen != OverlayScreen.NONE || selectedTab != 0) {
            when {
                overlayScreen == OverlayScreen.DEFAULTS_SETTINGS -> overlayScreen = OverlayScreen.PROFILE
                overlayScreen != OverlayScreen.NONE -> overlayScreen = OverlayScreen.NONE
                else -> selectedTab = 0
            }
        }

        Scaffold(
            containerColor = GbBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == 1 && overlayScreen == OverlayScreen.NONE && uiState.fuelEntries.isNotEmpty()) {
                    FloatingActionButton(
                        shape = CircleShape,
                        containerColor = GbPrimary,
                        contentColor = GbOnPrimary,
                        onClick = {
                            editingEntry = null
                            viewModel.resetScanSession(null)
                            showFuelSheet = true
                        }
                    ) {
                        Icon(
                            painterResource(R.drawable.gb_ic_plus),
                            contentDescription = "Log Fuel",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            },
            bottomBar = {
                GloveBoxBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = {
                        selectedTab = it
                        overlayScreen = OverlayScreen.NONE
                        if (it == 4) guideSegment = 0
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GbBackground)
                    .padding(innerPadding)
            ) {
                when (overlayScreen) {
                    OverlayScreen.WIDGETS -> {
                        WidgetsGalleryScreen(
                            uiState = uiState,
                            onBack = { overlayScreen = OverlayScreen.PROFILE },
                            onPinWidget = { item ->
                                val requested = GloveBoxWidgetCatalog.requestPin(context, item.providerClass)
                                scope.launch {
                                    if (requested) {
                                        snackbarHostState.showSnackbar("Confirm adding '${item.title}' on your home screen")
                                    } else {
                                        snackbarHostState.showSnackbar("Long-press home screen → Widgets → GloveBox")
                                    }
                                }
                            }
                        )
                    }
                    OverlayScreen.REPORTS -> {
                        ReportsStatisticsScreen(
                            uiState = uiState,
                            onBack = { overlayScreen = OverlayScreen.NONE },
                            onExportCsv = ::exportCsv
                        )
                    }
                    OverlayScreen.DEFAULTS_SETTINGS -> {
                        SettingsScreen(
                            settings = uiState.settings,
                            hasNotificationPermission = hasNotifPerm,
                            onBack = { overlayScreen = OverlayScreen.PROFILE },
                            onRequestNotificationPermission = requestNotifPermission,
                            onOpenVehicleProfile = { showVehicleProfileDialog = true },
                            onUpdateSettings = { viewModel.updateSettings(it) },
                            onSendTestNotification = { viewModel.sendTestNotification() },
                            onExportCsv = ::exportCsv
                        )
                    }
                    OverlayScreen.PROFILE -> {
                        MoreScreen(
                            uiState = uiState,
                            hasNotificationPermission = hasNotifPerm,
                            onBack = { overlayScreen = OverlayScreen.NONE },
                            onRequestNotificationPermission = requestNotifPermission,
                            onOpenVehicleProfile = { showVehicleProfileDialog = true },
                            onOpenSettingsTab = { overlayScreen = OverlayScreen.DEFAULTS_SETTINGS },
                            onOpenWidgetsGallery = { overlayScreen = OverlayScreen.WIDGETS },
                            onSendTestNotification = {
                                viewModel.sendTestNotification()
                                scope.launch { snackbarHostState.showSnackbar("Test reminder sent") }
                            },
                            onToggleNotifications = { enabled ->
                                viewModel.updateSettings { it.copy(notificationsEnabled = enabled) }
                            },
                            onExportCsv = ::exportCsv,
                            onBackupJson = { createBackupLauncher.launch("glovebox_backup.json") },
                            onRestoreJson = { restoreBackupLauncher.launch(arrayOf("application/json")) }
                        )
                    }
                    OverlayScreen.NONE -> {
                        when (selectedTab) {
                            0 -> HomeDashboardScreen(
                                uiState = uiState,
                                hasNotificationPermission = hasNotifPerm,
                                onRequestNotificationPermission = requestNotifPermission,
                                onClickPhotoScan = { launchCameraScan(resetFirst = true) },
                                onPickPhotoScan = { launchPhotoPicker(resetFirst = true) },
                                onManualFuelEntry = {
                                    editingEntry = null
                                    viewModel.resetScanSession(null)
                                    showFuelSheet = true
                                },
                                onOpenVehicleProfile = { showVehicleProfileDialog = true },
                                onOpenServiceDialog = { showServiceDialog = true },
                                onOpenPucDialog = { showPucDialog = true },
                                onOpenFuelTab = { selectedTab = 1 },
                                onOpenServiceTab = { selectedTab = 2 },
                                onOpenDickeyTab = { selectedTab = 3 },
                                onOpenMenu = { showMenuSheet = true },
                                onSendTestNotification = {
                                    viewModel.sendTestNotification()
                                    scope.launch { snackbarHostState.showSnackbar("Test reminder sent") }
                                }
                            )
                            1 -> LogsHubScreen(
                                uiState = uiState,
                                onBackHome = { selectedTab = 0 },
                                onOpenReports = { overlayScreen = OverlayScreen.REPORTS },
                                onAddFuelManual = {
                                    editingEntry = null
                                    viewModel.resetScanSession(null)
                                    showFuelSheet = true
                                },
                                onScanFuelPhoto = { launchPhotoPicker(resetFirst = true) },
                                onEditEntry = { entry ->
                                    editingEntry = entry
                                    viewModel.resetScanSession(entry)
                                    showFuelSheet = true
                                },
                                onDeleteEntry = { entry ->
                                    viewModel.deleteFuelEntry(entry)
                                    scope.launch { snackbarHostState.showSnackbar("Fuel entry deleted") }
                                },
                                onExportCsv = ::exportCsv,
                                onAddService = { showServiceDialog = true },
                                onDeleteService = { viewModel.deleteServiceRecord(it) },
                                onAddPuc = { showPucDialog = true },
                                onDeletePuc = { viewModel.deletePucRecord(it) }
                            )
                            2 -> ServiceMaintenanceScreen(
                                uiState = uiState,
                                onBackHome = { selectedTab = 0 },
                                onAddService = { showServiceDialog = true },
                                onDeleteService = { viewModel.deleteServiceRecord(it) },
                                onAddPuc = { showPucDialog = true },
                                onDeletePuc = { viewModel.deletePucRecord(it) },
                                onOpenVehicleProfile = { showVehicleProfileDialog = true },
                                onOpenCareTab = {
                                    guideSegment = 1
                                    selectedTab = 4
                                },
                                onLogCareTask = { spec, odo, ts, notes ->
                                    viewModel.logCareTask(spec.key, spec.title, odo, ts, notes)
                                    scope.launch { snackbarHostState.showSnackbar("Logged: ${spec.title}") }
                                }
                            )
                            3 -> DickeyVaultScreen(
                                uiState = uiState,
                                isSmartScanning = docScanState.isScanning,
                                onBackHome = { selectedTab = 0 },
                                onSmartScanDoc = { docType, defaultTitle, existing ->
                                    launchSmartDocumentScanner(docType, defaultTitle, existing, autoSave = true)
                                },
                                onAddOrEditDoc = { docType, defaultTitle, existing ->
                                    viewModel.resetDocScanSession(existing)
                                    editingDocTarget = EditingDocTarget(docType, defaultTitle, existing)
                                },
                                onDeleteDoc = { doc ->
                                    viewModel.deleteDocument(doc)
                                    scope.launch { snackbarHostState.showSnackbar("Document removed") }
                                },
                                onShareDocImage = ::shareSavedImage,
                                onOpenDocPdf = ::openOrSharePdf
                            )
                            else -> GuideAndProfileHubScreen(
                                uiState = uiState,
                                initialSegment = guideSegment,
                                onBackHome = { selectedTab = 0 },
                                onLogCareTask = { spec, odo, ts, notes ->
                                    viewModel.logCareTask(spec.key, spec.title, odo, ts, notes)
                                    scope.launch { snackbarHostState.showSnackbar("Logged: ${spec.title}") }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = GbSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "GloveBox Menu",
                    style = MaterialTheme.typography.titleLarge,
                    color = GbTextPrimary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                DrawerActionRow(R.drawable.gb_ic_bike, "Profile & Settings", "Vehicle photo, defaults, backup & alerts") {
                    showMenuSheet = false
                    overlayScreen = OverlayScreen.PROFILE
                }
                DrawerActionRow(R.drawable.gb_ic_chart, "Reports & Statistics", "Month, 3-month & yearly mileage graph") {
                    showMenuSheet = false
                    overlayScreen = OverlayScreen.REPORTS
                }
                DrawerActionRow(R.drawable.gb_ic_fuel, "Add Fuel Entry", "Scan meter/UPI receipt or log refill") {
                    showMenuSheet = false
                    editingEntry = null
                    viewModel.resetScanSession(null)
                    showFuelSheet = true
                }
                DrawerActionRow(R.drawable.gb_ic_camera, "Smart Scan Document", "Auto-crop & save RC, Insurance or PUC") {
                    showMenuSheet = false
                    selectedTab = 3
                    overlayScreen = OverlayScreen.NONE
                    launchSmartDocumentScanner(null, "", null, autoSave = true)
                }
                DrawerActionRow(R.drawable.gb_ic_settings, "Home Screen Widgets", "Pin live fuel, service & dickey widgets") {
                    showMenuSheet = false
                    overlayScreen = OverlayScreen.WIDGETS
                }
            }
        }
    }

    if (showFuelSheet) {
        AddFuelSheet(
            editingEntry = editingEntry,
            scanState = scanState,
            lastKnownOdoKm = uiState.summary.latestOdometerKm,
            lastFuelPricePerLiter = uiState.summary.lastFuelPricePerLiter,
            hasGeminiKey = uiState.settings.geminiApiKey.isNotBlank(),
            onDismiss = { showFuelSheet = false },
            onTakePhoto = { launchCameraScan(resetFirst = false) },
            onPickPhoto = { launchPhotoPicker(resetFirst = false) },
            onRetryAiScan = { viewModel.retryWithGeminiAi() },
            onSave = { id, ts, odo, liters, price, full, notes, photoPath, source ->
                viewModel.saveFuelEntry(id, ts, odo, liters, price, full, notes, photoPath, source)
                showFuelSheet = false
                scope.launch { snackbarHostState.showSnackbar("Fuel log saved") }
            }
        )
    }

    editingDocTarget?.let { target ->
        AddDocumentDialog(
            docType = target.docType,
            defaultTitle = target.defaultTitle,
            existing = target.existing,
            docScanState = docScanState,
            onDismiss = { editingDocTarget = null },
            onSmartScan = { activeSide ->
                launchSmartDocumentScanner(
                    docType = target.docType,
                    defaultTitle = target.defaultTitle,
                    existing = target.existing,
                    autoSave = false,
                    isBackSide = activeSide == 1
                )
            },
            onTakePhoto = { activeSide -> launchDocCamera(isBack = activeSide == 1) },
            onPickPhoto = { activeSide -> launchDocPicker(isBack = activeSide == 1) },
            onPickPdf = { launchDocPdfPicker() },
            onSave = { id, docType, title, docNumber, expiryMillis, photoPath, backPhotoPath, pdfPath, detailsMap, notes ->
                viewModel.saveDocument(
                    editingId = id,
                    docType = docType,
                    title = title,
                    docNumber = docNumber,
                    expiryDateMillis = expiryMillis,
                    photoPath = photoPath,
                    backPhotoPath = backPhotoPath,
                    pdfPath = pdfPath,
                    detailsMap = detailsMap,
                    notes = notes
                )
                editingDocTarget = null
                scope.launch { snackbarHostState.showSnackbar("Saved to Dickey Vault & Bike Brain") }
            }
        )
    }

    if (showVehicleProfileDialog) {
        VehicleProfileDialog(
            settings = uiState.settings,
            onPickVehiclePhoto = {
                pickVehiclePhotoLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onClearVehiclePhoto = {
                viewModel.clearCustomVehiclePhoto()
                scope.launch { snackbarHostState.showSnackbar("Reset to default vehicle graphic") }
            },
            onDismiss = { showVehicleProfileDialog = false },
            onApplyProfile = { bikeName, regNumber, ownerName, year, cc, tankL, condition, svcKm, svcDays, pucDays, expectedMileage ->
                viewModel.updateSettings {
                    it.copy(
                        bikeName = bikeName,
                        regNumber = regNumber,
                        ownerName = ownerName,
                        vehicleYear = year,
                        engineCc = cc,
                        tankCapacityL = tankL,
                        ridingCondition = condition,
                        serviceIntervalKm = svcKm,
                        serviceIntervalDays = svcDays,
                        pucValidityDays = pucDays,
                        expectedMileageKmPerL = expectedMileage,
                        profileConfigured = true
                    )
                }
                showVehicleProfileDialog = false
                scope.launch { snackbarHostState.showSnackbar("Vehicle profile updated") }
            }
        )
    }

    if (showServiceDialog) {
        AddServiceDialog(
            defaultOdoKm = uiState.summary.latestOdometerKm,
            onDismiss = { showServiceDialog = false },
            onConfirm = { ts, odo, cost, type, notes ->
                viewModel.saveServiceRecord(ts, odo, cost, type, notes)
                showServiceDialog = false
                scope.launch { snackbarHostState.showSnackbar("Service record saved") }
            }
        )
    }

    if (showPucDialog) {
        AddPucDialog(
            defaultValidityDays = uiState.settings.pucValidityDays,
            onDismiss = { showPucDialog = false },
            onConfirm = { ts, days, cost, notes ->
                viewModel.savePucRecord(ts, days, cost, notes)
                showPucDialog = false
                scope.launch { snackbarHostState.showSnackbar("PUC record saved") }
            }
        )
    }
}

@Composable
private fun DrawerActionRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GbSurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = GbPrimary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = GbTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GbTextSecondary)
        }
    }
}

@Composable
private fun GloveBoxBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0E10))
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = GbOutline.copy(alpha = 0.45f), thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTabItem("Home", R.drawable.gb_ic_home, selectedTab == 0, Modifier.weight(1f)) { onSelectTab(0) }
            BottomTabItem("Fuel", R.drawable.gb_ic_fuel, selectedTab == 1, Modifier.weight(1f)) { onSelectTab(1) }
            BottomTabItem("Service", R.drawable.gb_ic_wrench, selectedTab == 2, Modifier.weight(1f)) { onSelectTab(2) }
            BottomTabItem("Dickey", R.drawable.gb_ic_folder, selectedTab == 3, Modifier.weight(1f)) { onSelectTab(3) }
            BottomTabItem("Guide", R.drawable.gb_ic_book, selectedTab == 4, Modifier.weight(1f)) { onSelectTab(4) }
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    iconRes: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tint = if (selected) GbPrimary else GbTextSecondary
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) GbPrimary.copy(alpha = 0.14f) else Color.Transparent)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
