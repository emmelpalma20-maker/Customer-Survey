package com.example.ui.screens

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.CustomerSurveyApplication
import com.example.R
import com.example.data.local.SurveyEntity
import com.example.model.Branch
import com.example.model.ReasonCategory
import com.example.model.Shift
import com.example.model.SyncStatus
import com.example.ui.SurveyUiState
import com.example.ui.SurveyViewModel
import com.example.ui.components.AdminPasswordDialog
import com.example.ui.components.DirectNumberInputDialog
import com.example.ui.components.ItemizedLogBottomSheet
import com.example.ui.components.LaunchSplashOverlay
import com.example.ui.components.PdfExportDialog
import com.example.ui.components.PdfExportScope
import com.example.ui.components.SavedRecordsSheet
import com.example.ui.components.SettingsAndScriptDialog
import com.example.ui.components.StartupDutyDialog
import com.example.ui.components.TallyCounterCard
import com.example.ui.theme.AnimatedCounterText
import com.example.ui.theme.AppMotion
import com.example.ui.theme.pressScale
import com.example.util.DateTimeUtils
import com.example.util.DirectPrintResult
import com.example.util.ExportFormat
import com.example.util.PrinterConnectionState
import com.example.util.SurveyPdfExporter
import kotlinx.coroutines.launch

private enum class ActiveTimePickerTarget {
    OPENING, CLOSING
}

private data class PdfExportRequest(
    val initialScope: PdfExportScope,
    val targetRecord: SurveyEntity,
    val activeBranch: Branch
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurveyScreen(
    uiState: SurveyUiState,
    viewModel: SurveyViewModel
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val printerManager = remember(context) {
        (context.applicationContext as CustomerSurveyApplication).networkPrinterManager
    }
    val printerState by printerManager.connectionState.collectAsStateWithLifecycle()

    DisposableEffect(printerManager) {
        printerManager.startAutoDiscovery()
        onDispose {
            printerManager.stopAutoDiscovery()
        }
    }

    var timePickerTarget by remember { mutableStateOf<ActiveTimePickerTarget?>(null) }
    var pdfExportRequest by remember { mutableStateOf<PdfExportRequest?>(null) }
    var pendingSaveRecords by remember { mutableStateOf<List<SurveyEntity>?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var isPrinting by remember { mutableStateOf(false) }
    val bottomSyncInteraction = remember { MutableInteractionSource() }
    val bottomPdfInteraction = remember { MutableInteractionSource() }
    val bottomPrintInteraction = remember { MutableInteractionSource() }

    val mergedAllRecords = remember(uiState.allSavedRecords, uiState.currentRecord) {
        val active = uiState.currentRecord
        val hasActiveInDb = uiState.allSavedRecords.any { it.id == active.id }
        if (hasActiveInDb) {
            uiState.allSavedRecords.map { if (it.id == active.id) active else it }
        } else {
            uiState.allSavedRecords
        }
    }

    fun handleSafWrite(uri: Uri?, format: ExportFormat) {
        val recordsToSave = pendingSaveRecords
        pendingSaveRecords = null
        if (uri == null || recordsToSave.isNullOrEmpty()) return
        isExportingPdf = true
        coroutineScope.launch {
            val result = runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("Could not open destination file.")
                stream.use { out ->
                    if (format == ExportFormat.PDF) {
                        SurveyPdfExporter.writePdfToOutputStream(recordsToSave, out).getOrThrow()
                    } else {
                        SurveyPdfExporter.writeImageToOutputStream(
                            record = recordsToSave.first(),
                            format = format,
                            outputStream = out
                        ).getOrThrow()
                    }
                }
            }
            isExportingPdf = false
            pdfExportRequest = null
            result.fold(
                onSuccess = { count ->
                    val detail = if (format == ExportFormat.PDF) {
                        "$count page${if (count == 1) "" else "s"}"
                    } else {
                        "1 ${format.label} image"
                    }
                    snackbarHostState.showSnackbar("Saved ${format.label} backup ($detail).")
                },
                onFailure = { error ->
                    snackbarHostState.showSnackbar(
                        "${format.label} save failed: ${error.localizedMessage ?: "Unknown error"}"
                    )
                }
            )
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> handleSafWrite(uri, ExportFormat.PDF) }

    val createPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri -> handleSafWrite(uri, ExportFormat.PNG) }

    val createJpgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri -> handleSafWrite(uri, ExportFormat.JPG) }

    fun openSystemPrintDialog(records: List<SurveyEntity>, scopeLabel: String) {
        pdfExportRequest = null
        SurveyPdfExporter.printRecords(context, records, scopeLabel).onFailure { error ->
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    "Print failed: ${error.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun triggerPrint(records: List<SurveyEntity>, scopeLabel: String) {
        if (isPrinting) return
        isPrinting = true
        coroutineScope.launch {
            val directResult = printerManager.printToDefaultPrinter(records, scopeLabel)
            isPrinting = false
            when (directResult) {
                is DirectPrintResult.Success -> {
                    pdfExportRequest = null
                    snackbarHostState.showSnackbar(
                        "Sent ${directResult.pageCount} page${if (directResult.pageCount == 1) "" else "s"} to ${directResult.printer.displayName} (${directResult.printer.hostAddress})."
                    )
                }
                is DirectPrintResult.PrinterUnavailable -> {
                    pdfExportRequest = null
                    snackbarHostState.showSnackbar(
                        "${directResult.reason} Opening Android Print…"
                    )
                    SurveyPdfExporter.printRecords(context, records, scopeLabel)
                }
                is DirectPrintResult.Failed -> {
                    pdfExportRequest = null
                    snackbarHostState.showSnackbar(
                        "Direct print failed (${directResult.reason}). Opening Android Print…"
                    )
                    SurveyPdfExporter.printRecords(context, records, scopeLabel)
                }
            }
        }
    }

    LaunchedEffect(uiState.syncFeedbackMessage) {
        val message = uiState.syncFeedbackMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearFeedbackMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            val isWideScreen = maxWidth >= 720.dp

            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Branded Top Command Header (full-bleed status bar safe)
                SurveyTopHeader(
                    uiState = uiState,
                    onChangeBranchOrDate = viewModel::openBranchDateDialog,
                    onSyncNow = viewModel::syncCurrentRecordNow,
                    onOpenDashboard = viewModel::openDashboard,
                    onOpenHistory = viewModel::openSavedRecordsSheet,
                    onOpenSettings = viewModel::openSettingsDialog
                )

                // Scrollable Main Survey Workspace
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Shift Selector Strip (MORNING | MID | NIGHT)
                        ShiftSelectorBar(
                            selectedShift = uiState.session.shift,
                            shiftSyncStatus = uiState.shiftSyncStatusMap,
                            onSelectShift = viewModel::selectShift
                        )

                        // Smooth directional slide transition when switching shifts
                        AnimatedContent(
                            targetState = uiState.session.shift,
                            transitionSpec = {
                                val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                (slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { width -> (width / 6) * direction } + fadeIn(tween(220, easing = FastOutSlowInEasing)))
                                    .togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                                        ) { width -> -(width / 6) * direction } + fadeOut(tween(150))
                                    )
                            },
                            label = "shift_workspace_transition"
                        ) { activeShift ->
                            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                // Sync error banner if last sync failed
                                AnimatedVisibility(
                                    visible = !uiState.currentRecord.lastSyncError.isNullOrBlank() && !uiState.currentRecord.isSynced,
                                    enter = AppMotion.SmoothExpandEnter,
                                    exit = AppMotion.SmoothShrinkExit
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                            Text(
                                                text = uiState.currentRecord.lastSyncError.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                // SECTION A: Shift & Duty Details
                                ShiftHeaderDetailsSection(
                                    record = uiState.currentRecord,
                                    shift = activeShift,
                                    onSalesStaffChange = viewModel::updateSalesStaff,
                                    onPickOpeningTime = { timePickerTarget = ActiveTimePickerTarget.OPENING },
                                    onPickClosingTime = { timePickerTarget = ActiveTimePickerTarget.CLOSING },
                                    onEditBranchDate = viewModel::openBranchDateDialog
                                )

                                // SECTION B: Customer Foot Traffic Tally
                                FootTrafficTallySection(
                                    record = uiState.currentRecord,
                                    shift = activeShift,
                                    onPumasokChange = viewModel::updatePumasok,
                                    onBumiliChange = viewModel::updateBumili,
                                    onHindiBumiliChange = viewModel::updateHindiBumili,
                                    onAutoComputeToggle = viewModel::setAutoComputePumasok
                                )

                                // SECTION C: Reasons for Not Buying
                                ReasonsForNotBuyingSection(
                                    record = uiState.currentRecord,
                                    shift = activeShift,
                                    isWideScreen = isWideScreen,
                                    onReasonQtyChange = viewModel::updateReasonQty,
                                    onOpenItemSheet = viewModel::openItemSheet
                                )
                            }
                        }

                        // Bottom prominent Backup & Sync CTA
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "${uiState.session.branch.displayName} • ${uiState.session.transactionDate}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (uiState.currentRecord.isSynced && uiState.currentRecord.lastSyncedAt != null) {
                                            "Last synced ${DateTimeUtils.formatTimestampShort(uiState.currentRecord.lastSyncedAt)}"
                                        } else {
                                            "Saved locally in Room DB • Sync, Export PDF/Image, or Print"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            pdfExportRequest = PdfExportRequest(
                                                initialScope = PdfExportScope.CURRENT_SHIFT,
                                                targetRecord = uiState.currentRecord,
                                                activeBranch = uiState.session.branch
                                            )
                                        },
                                        interactionSource = bottomPdfInteraction,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .pressScale(bottomPdfInteraction, pressedScale = 0.94f)
                                            .testTag("bottom_export_pdf_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PictureAsPdf,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.action_export_pdf),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    val isDefaultPrinterReady = printerState is PrinterConnectionState.Connected
                                    FilledTonalIconButton(
                                        onClick = {
                                            val active = uiState.currentRecord
                                            triggerPrint(
                                                records = listOf(active),
                                                scopeLabel = "${active.branch}_${active.transactionDate}_${active.shift}"
                                            )
                                        },
                                        enabled = !isPrinting,
                                        interactionSource = bottomPrintInteraction,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .pressScale(bottomPrintInteraction, pressedScale = 0.92f)
                                            .testTag("bottom_print_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isPrinting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Print,
                                                    contentDescription = stringResource(R.string.cd_print_report),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            if (isDefaultPrinterReady && !isPrinting) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.secondary)
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = viewModel::syncCurrentRecordNow,
                                        enabled = !uiState.isSyncing,
                                        interactionSource = bottomSyncInteraction,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .pressScale(bottomSyncInteraction, pressedScale = 0.94f)
                                            .testTag("bottom_sync_now_button")
                                    ) {
                                        if (uiState.isSyncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.action_sync_now),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }

    // Branch Summary Dashboard View (slides smoothly over survey screen, preserves scroll state)
    AnimatedVisibility(
        visible = uiState.showDashboard,
        enter = slideInHorizontally(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        ) { width -> width / 3 } + fadeIn(tween(240, easing = FastOutSlowInEasing)),
        exit = slideOutHorizontally(
            animationSpec = tween(200, easing = FastOutSlowInEasing)
        ) { width -> width / 3 } + fadeOut(tween(180))
    ) {
        BranchDashboardScreen(
            selectedBranch = uiState.dashboardBranch,
            summary = uiState.dashboardSummary,
            onSelectBranch = viewModel::selectDashboardBranch,
            onOpenDate = viewModel::openDayFromDashboard,
            onExportBranchPdf = {
                pdfExportRequest = PdfExportRequest(
                    initialScope = PdfExportScope.ACTIVE_BRANCH,
                    targetRecord = uiState.currentRecord,
                    activeBranch = uiState.dashboardBranch
                )
            },
            onBack = viewModel::closeDashboard
        )
    }

    // Full-bleed Knopper App-Opening Animation (Portrait & Landscape aware)
    LaunchSplashOverlay(
        visible = uiState.showLaunchSplash,
        onAnimationFinished = viewModel::completeLaunchSplash
    )
    }

    // Startup / Branch & Date Selection Modal (appears smoothly right after launch splash finishes)
    if (uiState.showStartupDialog && !uiState.showLaunchSplash) {
        StartupDutyDialog(
            initialBranch = uiState.session.branch,
            initialDate = uiState.session.transactionDate,
            isDismissible = !uiState.isInitialStartup,
            onDismiss = viewModel::dismissBranchDateDialog,
            onConfirm = viewModel::confirmDutySelection
        )
    }

    // Itemized Log Bottom Sheet (Rows 33–52)
    uiState.activeItemSheetCategory?.let { category ->
        ItemizedLogBottomSheet(
            category = category,
            shift = uiState.session.shift,
            items = uiState.currentRecord.itemsFor(category),
            onAddItem = { entry -> viewModel.addItemizedEntry(category, entry) },
            onRemoveItem = { index -> viewModel.removeItemizedEntry(category, index) },
            onDismiss = viewModel::closeItemSheet
        )
    }

    // Admin Password Prompt before opening Settings
    if (uiState.showAdminPasswordDialog) {
        AdminPasswordDialog(
            onVerifyPassword = viewModel::verifyAdminPassword,
            onDismiss = viewModel::closeAdminPasswordDialog
        )
    }

    // Settings & Apps Script Dialog
    if (uiState.showSettingsDialog) {
        SettingsAndScriptDialog(
            currentUrls = uiState.endpointUrls,
            onSaveUrls = viewModel::saveEndpointOverrides,
            onResetDefaults = viewModel::resetEndpointDefaults,
            onDismiss = viewModel::closeSettingsDialog
        )
    }

    // Saved Local Records Bottom Sheet
    if (uiState.showSavedRecordsSheet) {
        SavedRecordsSheet(
            records = mergedAllRecords,
            unsyncedCount = uiState.unsyncedCount,
            isSyncing = uiState.isSyncing,
            onSelectRecord = viewModel::jumpToSavedRecord,
            onDeleteRecord = viewModel::deleteSavedRecord,
            onExportAllPdf = {
                viewModel.closeSavedRecordsSheet()
                pdfExportRequest = PdfExportRequest(
                    initialScope = PdfExportScope.ALL_RECORDS,
                    targetRecord = uiState.currentRecord,
                    activeBranch = uiState.session.branch
                )
            },
            onExportSinglePdf = { record ->
                viewModel.closeSavedRecordsSheet()
                pdfExportRequest = PdfExportRequest(
                    initialScope = PdfExportScope.CURRENT_SHIFT,
                    targetRecord = record,
                    activeBranch = Branch.fromDisplayName(record.branch)
                )
            },
            onSyncAllPending = viewModel::syncAllPendingNow,
            onDismiss = viewModel::closeSavedRecordsSheet
        )
    }

    // Export & Print Backup Dialog (PDF / PNG / JPG + Save Locally / Share / EPSON L5290 Auto-Print)
    pdfExportRequest?.let { request ->
        PdfExportDialog(
            currentRecord = request.targetRecord,
            activeBranch = request.activeBranch,
            allRecords = mergedAllRecords,
            initialScope = request.initialScope,
            isExporting = isExportingPdf,
            isPrinting = isPrinting,
            printerState = printerState,
            onRescanPrinter = printerManager::rescanNow,
            onSaveToDevice = { records, scopeLabel, format ->
                if (format == ExportFormat.PDF) {
                    pendingSaveRecords = records
                    createPdfLauncher.launch(SurveyPdfExporter.suggestFileName(scopeLabel, format))
                } else if (records.size == 1) {
                    pendingSaveRecords = records
                    val suggested = SurveyPdfExporter.suggestFileName(scopeLabel, format)
                    if (format == ExportFormat.PNG) {
                        createPngLauncher.launch(suggested)
                    } else {
                        createJpgLauncher.launch(suggested)
                    }
                } else {
                    // Multi-record PNG/JPG: save all images cleanly into Pictures/CustomerSurvey
                    isExportingPdf = true
                    coroutineScope.launch {
                        val saveResult = SurveyPdfExporter.saveImagesToDeviceGallery(
                            context = context,
                            records = records,
                            format = format
                        )
                        isExportingPdf = false
                        pdfExportRequest = null
                        saveResult.fold(
                            onSuccess = { (count, folderLabel) ->
                                snackbarHostState.showSnackbar(
                                    "Saved $count ${format.label} images to $folderLabel."
                                )
                            },
                            onFailure = { error ->
                                snackbarHostState.showSnackbar(
                                    "${format.label} save failed: ${error.localizedMessage ?: "Unknown error"}"
                                )
                            }
                        )
                    }
                }
            },
            onShareFile = { records, scopeLabel, format ->
                isExportingPdf = true
                coroutineScope.launch {
                    val uriResult = SurveyPdfExporter.generateShareableUris(
                        context = context,
                        records = records,
                        scopeLabel = scopeLabel,
                        format = format
                    )
                    isExportingPdf = false
                    pdfExportRequest = null
                    uriResult.fold(
                        onSuccess = { uris ->
                            val subject = SurveyPdfExporter.suggestFileName(scopeLabel, format)
                            val shareIntent = if (uris.size == 1) {
                                Intent(Intent.ACTION_SEND).apply {
                                    type = format.mimeType
                                    putExtra(Intent.EXTRA_STREAM, uris.first())
                                    putExtra(Intent.EXTRA_SUBJECT, subject)
                                    clipData = ClipData.newRawUri(subject, uris.first())
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                            } else {
                                val clip = ClipData.newRawUri(subject, uris.first()).apply {
                                    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                                }
                                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                    type = format.mimeType
                                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                                    putExtra(Intent.EXTRA_SUBJECT, subject)
                                    clipData = clip
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    shareIntent,
                                    "Share Customer Survey ${format.label}"
                                )
                            )
                        },
                        onFailure = { error ->
                            snackbarHostState.showSnackbar(
                                "${format.label} export failed: ${error.localizedMessage ?: "Unknown error"}"
                            )
                        }
                    )
                }
            },
            onPrintRecords = { records, scopeLabel ->
                triggerPrint(records, scopeLabel)
            },
            onSystemPrintFallback = { records, scopeLabel ->
                openSystemPrintDialog(records, scopeLabel)
            },
            onDismiss = { pdfExportRequest = null }
        )
    }

    // Time Picker Dialog for Opening / Closing Time
    timePickerTarget?.let { target ->
        val currentTimeStr = if (target == ActiveTimePickerTarget.OPENING) {
            uiState.currentRecord.openingTime
        } else {
            uiState.currentRecord.closingTime
        }
        val (initHour, initMinute) = DateTimeUtils.parseTime12Hour(currentTimeStr)
        val pickerState = rememberTimePickerState(
            initialHour = initHour,
            initialMinute = initMinute,
            is24Hour = false
        )

        AlertDialog(
            onDismissRequest = { timePickerTarget = null },
            title = {
                Text(
                    text = if (target == ActiveTimePickerTarget.OPENING) {
                        stringResource(R.string.label_opening_time)
                    } else {
                        stringResource(R.string.label_closing_time)
                    }
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val formatted = DateTimeUtils.formatTime12Hour(
                            pickerState.hour,
                            pickerState.minute
                        )
                        if (target == ActiveTimePickerTarget.OPENING) {
                            viewModel.updateOpeningTime(formatted)
                        } else {
                            viewModel.updateClosingTime(formatted)
                        }
                        timePickerTarget = null
                    },
                    modifier = Modifier.testTag("time_picker_confirm_button")
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { timePickerTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SurveyTopHeader(
    uiState: SurveyUiState,
    onChangeBranchOrDate: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val syncInteraction = remember { MutableInteractionSource() }
    val branchBarInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    SyncStatusPill(status = uiState.syncStatus)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                        modifier = Modifier
                            .pressScale(syncInteraction, pressedScale = 0.93f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                enabled = !uiState.isSyncing,
                                interactionSource = syncInteraction,
                                indication = ripple(),
                                onClick = onSyncNow
                            )
                            .testTag("top_sync_now_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = stringResource(R.string.action_sync_now),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.action_sync_now),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenDashboard,
                        modifier = Modifier.testTag("open_dashboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BarChart,
                            contentDescription = stringResource(R.string.action_open_dashboard),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }

                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("open_history_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (uiState.unsyncedCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    ) {
                                        Text(uiState.unsyncedCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = stringResource(R.string.action_saved_history),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(branchBarInteraction, pressedScale = 0.98f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(
                        interactionSource = branchBarInteraction,
                        indication = ripple(),
                        onClick = onChangeBranchOrDate
                    )
                    .testTag("header_branch_date_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = uiState.session.branch.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = uiState.session.transactionDate,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MaterialTheme.typography.labelSmall.fontFamily
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusPill(status: SyncStatus) {
    val infiniteTransition = rememberInfiniteTransition(label = "sync_icon_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sync_rotation"
    )

    AnimatedContent(
        targetState = status,
        transitionSpec = {
            (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(200)))
                .togetherWith(
                    slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(150))
                )
        },
        label = "sync_status_transition",
        modifier = Modifier.testTag("sync_status_badge")
    ) { targetStatus ->
        val (labelRes, icon, tint) = when (targetStatus) {
            SyncStatus.OFFLINE_SAVED_LOCALLY -> Triple(
                R.string.sync_status_offline,
                Icons.Filled.CloudOff,
                Color(0xFFFFD494)
            )
            SyncStatus.PENDING_SYNC -> Triple(
                R.string.sync_status_pending,
                Icons.Filled.CloudSync,
                Color(0xFFFFE0A6)
            )
            SyncStatus.SYNCING -> Triple(
                R.string.sync_status_syncing,
                Icons.Filled.Sync,
                Color(0xFFB5F2E8)
            )
            SyncStatus.SYNCED -> Triple(
                R.string.sync_status_synced,
                Icons.Filled.CloudDone,
                Color(0xFF7CF0B8)
            )
            SyncStatus.ERROR -> Triple(
                R.string.sync_status_error,
                Icons.Filled.ErrorOutline,
                Color(0xFFFFB8AE)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        rotationZ = if (targetStatus == SyncStatus.SYNCING) spinAngle else 0f
                    }
            )
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                color = tint
            )
        }
    }
}

@Composable
private fun ShiftSelectorBar(
    selectedShift: Shift,
    shiftSyncStatus: Map<Shift, Boolean>,
    onSelectShift: (Shift) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Shift.entries.forEach { shift ->
                val isSelected = selectedShift == shift
                val isSynced = shiftSyncStatus[shift] == true
                val tabInteraction = remember { MutableInteractionSource() }

                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                    animationSpec = AppMotion.SmoothColorSpec,
                    label = "shift_bg_${shift.name}"
                )
                val titleColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    animationSpec = AppMotion.SmoothColorSpec,
                    label = "shift_title_${shift.name}"
                )
                val subColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = AppMotion.SmoothColorSpec,
                    label = "shift_sub_${shift.name}"
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    modifier = Modifier
                        .weight(1f)
                        .pressScale(tabInteraction, pressedScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = tabInteraction,
                            indication = ripple()
                        ) { onSelectShift(shift) }
                        .testTag("shift_tab_${shift.name.lowercase()}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = shift.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            AnimatedVisibility(
                                visible = isSynced,
                                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.6f),
                                exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.6f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Synced",
                                    tint = if (isSelected) {
                                        Color(0xFF7CF0B8)
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = shift.columnRange,
                            style = MaterialTheme.typography.labelSmall,
                            color = subColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftHeaderDetailsSection(
    record: SurveyEntity,
    shift: Shift,
    onSalesStaffChange: (String) -> Unit,
    onPickOpeningTime: () -> Unit,
    onPickClosingTime: () -> Unit,
    onEditBranchDate: () -> Unit
) {
    val staffCell = when (shift) {
        Shift.MORNING -> "D4"
        Shift.MID -> "I4"
        Shift.NIGHT -> "N4"
    }
    val openingCell = when (shift) {
        Shift.MORNING -> "B5"
        Shift.MID -> "G5"
        Shift.NIGHT -> "L5"
    }
    val closingCell = when (shift) {
        Shift.MORNING -> "D5"
        Shift.MID -> "I5"
        Shift.NIGHT -> "N5"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_shift_header),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onEditBranchDate,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("edit_branch_date_button")
                ) {
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            OutlinedTextField(
                value = record.salesStaffOnDuty,
                onValueChange = onSalesStaffChange,
                label = { Text("${stringResource(R.string.label_sales_staff)} ($staffCell)") },
                placeholder = { Text(stringResource(R.string.placeholder_sales_staff)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sales_staff_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimeFieldCard(
                    label = stringResource(R.string.label_opening_time),
                    cell = openingCell,
                    value = record.openingTime,
                    onClick = onPickOpeningTime,
                    testTagName = "opening_time_picker",
                    modifier = Modifier.weight(1f)
                )
                TimeFieldCard(
                    label = stringResource(R.string.label_closing_time),
                    cell = closingCell,
                    value = record.closingTime,
                    onClick = onPickClosingTime,
                    testTagName = "closing_time_picker",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TimeFieldCard(
    label: String,
    cell: String,
    value: String,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .testTag(testTagName)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = cell,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AccessTime,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = value.ifBlank { stringResource(R.string.placeholder_select_time) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun FootTrafficTallySection(
    record: SurveyEntity,
    shift: Shift,
    onPumasokChange: (Int) -> Unit,
    onBumiliChange: (Int) -> Unit,
    onHindiBumiliChange: (Int) -> Unit,
    onAutoComputeToggle: (Boolean) -> Unit
) {
    val (pumasokCell, bumiliCell, hindiBumiliCell) = when (shift) {
        Shift.MORNING -> Triple("A10:A30", "B10:B30", "C10:C30")
        Shift.MID -> Triple("F10:F30", "G10:G30", "H10:H30")
        Shift.NIGHT -> Triple("K10:K30", "L10:L30", "M10:M30")
    }

    val computedSum = record.bumili + record.hindiBumili
    val hasMismatch = !record.autoComputePumasok && record.pumasok != computedSum
    val rawConversionPct = if (record.pumasok > 0) {
        ((record.bumili.toFloat() / record.pumasok.toFloat()) * 100f).toInt().coerceIn(0, 100)
    } else {
        0
    }
    val animatedConversionPct by animateIntAsState(
        targetValue = rawConversionPct,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "conversion_pct"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.section_foot_traffic),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "Conversion $animatedConversionPct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        TallyCounterCard(
            title = stringResource(R.string.label_pumasok),
            subtitle = stringResource(R.string.subtitle_pumasok),
            cellCoordinate = pumasokCell,
            count = record.pumasok,
            accentColor = MaterialTheme.colorScheme.primary,
            containerTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            testTagPrefix = "counter_pumasok",
            badgeText = if (record.autoComputePumasok) "AUTO" else "MANUAL",
            onValueChange = onPumasokChange
        )

        TallyCounterCard(
            title = stringResource(R.string.label_bumili),
            subtitle = stringResource(R.string.subtitle_bumili),
            cellCoordinate = bumiliCell,
            count = record.bumili,
            accentColor = MaterialTheme.colorScheme.secondary,
            containerTint = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            testTagPrefix = "counter_bumili",
            onValueChange = onBumiliChange
        )

        TallyCounterCard(
            title = stringResource(R.string.label_hindi_bumili),
            subtitle = stringResource(R.string.subtitle_hindi_bumili),
            cellCoordinate = hindiBumiliCell,
            count = record.hindiBumili,
            accentColor = MaterialTheme.colorScheme.error,
            containerTint = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            testTagPrefix = "counter_hindi_bumili",
            onValueChange = onHindiBumiliChange
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.animateContentSize(AppMotion.SmoothSpringSpec)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_auto_compute_pumasok),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AnimatedVisibility(
                        visible = !record.autoComputePumasok,
                        enter = AppMotion.SmoothExpandEnter,
                        exit = AppMotion.SmoothShrinkExit
                    ) {
                        Text(
                            text = stringResource(R.string.label_manual_override_active),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = record.autoComputePumasok,
                    onCheckedChange = onAutoComputeToggle,
                    modifier = Modifier.testTag("auto_compute_pumasok_switch")
                )
            }
        }

        AnimatedVisibility(
            visible = hasMismatch,
            enter = AppMotion.SmoothExpandEnter,
            exit = AppMotion.SmoothShrinkExit
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.warning_tally_mismatch, record.pumasok, computedSum),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun ReasonsForNotBuyingSection(
    record: SurveyEntity,
    shift: Shift,
    isWideScreen: Boolean,
    onReasonQtyChange: (ReasonCategory, Int) -> Unit,
    onOpenItemSheet: (ReasonCategory) -> Unit
) {
    val isMatched = record.totalReasonQty == record.hindiBumili
    val ratioBg by animateColorAsState(
        targetValue = if (isMatched) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        },
        animationSpec = AppMotion.SmoothColorSpec,
        label = "reason_ratio_bg"
    )
    val ratioFg by animateColorAsState(
        targetValue = if (isMatched) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onTertiaryContainer
        },
        animationSpec = AppMotion.SmoothColorSpec,
        label = "reason_ratio_fg"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.section_reasons),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.section_reasons_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ratioBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedCounterText(
                        count = record.totalReasonQty,
                        style = MaterialTheme.typography.labelSmall,
                        color = ratioFg
                    )
                    Text(
                        text = " / ${record.hindiBumili}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ratioFg
                    )
                }
            }
        }

        val categories = ReasonCategory.entries
        if (isWideScreen) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                categories.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { category ->
                            ReasonCategoryCard(
                                category = category,
                                shift = shift,
                                qty = record.qtyFor(category),
                                items = record.itemsFor(category),
                                onQtyChange = { onReasonQtyChange(category, it) },
                                onOpenItemSheet = { onOpenItemSheet(category) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                categories.forEach { category ->
                    ReasonCategoryCard(
                        category = category,
                        shift = shift,
                        qty = record.qtyFor(category),
                        items = record.itemsFor(category),
                        onQtyChange = { onReasonQtyChange(category, it) },
                        onOpenItemSheet = { onOpenItemSheet(category) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReasonCategoryCard(
    category: ReasonCategory,
    shift: Shift,
    qty: Int,
    items: List<String>,
    onQtyChange: (Int) -> Unit,
    onOpenItemSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var showNumberDialog by remember { mutableStateOf(false) }
    val decInteraction = remember { MutableInteractionSource() }
    val incInteraction = remember { MutableInteractionSource() }
    val qtyInteraction = remember { MutableInteractionSource() }
    val itemsBtnInteraction = remember { MutableInteractionSource() }

    val accentColor = when (category) {
        ReasonCategory.OUT_OF_STOCK -> MaterialTheme.colorScheme.error
        ReasonCategory.PRICE_ISSUES -> MaterialTheme.colorScheme.tertiary
        ReasonCategory.NO_MONEY -> MaterialTheme.colorScheme.primary
        ReasonCategory.CANVASS -> MaterialTheme.colorScheme.secondary
    }

    val cardBorder by animateColorAsState(
        targetValue = if (qty > 0 || items.isNotEmpty()) {
            accentColor.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = AppMotion.SmoothColorSpec,
        label = "reason_card_border"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = AppMotion.SmoothSpringSpec),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Qty: ${category.totalCellFor(shift)} • List: ${category.itemizedRangeFor(shift)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            if (qty > 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onQtyChange(qty - 1)
                            }
                        },
                        enabled = qty > 0,
                        interactionSource = decInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .pressScale(decInteraction, pressedScale = 0.88f)
                            .testTag("reason_${category.name.lowercase()}_dec")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = stringResource(R.string.cd_decrement, category.label)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.12f),
                        modifier = Modifier
                            .widthIn(min = 52.dp)
                            .pressScale(qtyInteraction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = qtyInteraction,
                                indication = ripple()
                            ) { showNumberDialog = true }
                            .testTag("reason_${category.name.lowercase()}_qty")
                    ) {
                        AnimatedCounterText(
                            count = qty,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MaterialTheme.typography.displaySmall.fontFamily
                            ),
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    FilledIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onQtyChange(qty + 1)
                        },
                        interactionSource = incInteraction,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = accentColor,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .pressScale(incInteraction, pressedScale = 0.88f)
                            .testTag("reason_${category.name.lowercase()}_inc")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_increment, category.label)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = items.isNotEmpty(),
                enter = AppMotion.SmoothExpandEnter,
                exit = AppMotion.SmoothShrinkExit
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items.take(4).forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = entry,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (items.size > 4) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "+${items.size - 4} more",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onOpenItemSheet,
                interactionSource = itemsBtnInteraction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pressScale(itemsBtnInteraction, pressedScale = 0.97f)
                    .testTag("reason_${category.name.lowercase()}_items_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ListAlt,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_log_items, items.size),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showNumberDialog) {
        DirectNumberInputDialog(
            title = category.label,
            initialValue = qty,
            onDismiss = { showNumberDialog = false },
            onConfirm = { newVal ->
                onQtyChange(newVal)
                showNumberDialog = false
            }
        )
    }
}
