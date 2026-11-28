package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.SurveyEntity
import com.example.model.Branch
import com.example.ui.theme.AppMotion
import com.example.ui.theme.pressScale
import com.example.util.ExportFormat
import com.example.util.PrinterConnectionState

enum class PdfExportScope {
    CURRENT_SHIFT,
    ACTIVE_BRANCH,
    ALL_RECORDS
}

@Composable
fun PdfExportDialog(
    currentRecord: SurveyEntity,
    activeBranch: Branch,
    allRecords: List<SurveyEntity>,
    initialScope: PdfExportScope = PdfExportScope.CURRENT_SHIFT,
    isExporting: Boolean,
    isPrinting: Boolean,
    printerState: PrinterConnectionState,
    onRescanPrinter: () -> Unit,
    onSaveToDevice: (records: List<SurveyEntity>, scopeLabel: String, format: ExportFormat) -> Unit,
    onShareFile: (records: List<SurveyEntity>, scopeLabel: String, format: ExportFormat) -> Unit,
    onPrintRecords: (records: List<SurveyEntity>, scopeLabel: String) -> Unit,
    onSystemPrintFallback: (records: List<SurveyEntity>, scopeLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedScope by remember(initialScope) { mutableStateOf(initialScope) }
    var selectedFormat by remember { mutableStateOf(ExportFormat.PDF) }
    var visible by remember { mutableStateOf(false) }
    val isBusy = isExporting || isPrinting

    LaunchedEffect(Unit) {
        visible = true
    }

    val branchRecords = remember(allRecords, activeBranch) {
        allRecords.filter { Branch.fromDisplayName(it.branch) == activeBranch }
    }

    val selectedRecords: List<SurveyEntity> = when (selectedScope) {
        PdfExportScope.CURRENT_SHIFT -> listOf(currentRecord)
        PdfExportScope.ACTIVE_BRANCH -> branchRecords.ifEmpty { listOf(currentRecord) }
        PdfExportScope.ALL_RECORDS -> allRecords.ifEmpty { listOf(currentRecord) }
    }

    val scopeLabel: String = when (selectedScope) {
        PdfExportScope.CURRENT_SHIFT -> "${currentRecord.branch}_${currentRecord.transactionDate}_${currentRecord.shift}"
        PdfExportScope.ACTIVE_BRANCH -> "${activeBranch.displayName}_All_Days"
        PdfExportScope.ALL_RECORDS -> "All_Branches_Backup"
    }

    val unitSingular = if (selectedFormat == ExportFormat.PDF) "page" else "${selectedFormat.label} image"
    val unitPlural = if (selectedFormat == ExportFormat.PDF) "pages" else "${selectedFormat.label} images"

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = AppMotion.DialogEnter
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (selectedFormat == ExportFormat.PDF) {
                                            Icons.Filled.PictureAsPdf
                                        } else {
                                            Icons.Filled.Image
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.pdf_export_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(R.string.pdf_export_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("pdf_export_close_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close")
                            }
                        }

                        // Format Selector (PDF | PNG | JPG)
                        Text(
                            text = stringResource(R.string.export_format_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExportFormat.entries.forEach { format ->
                                FormatChip(
                                    format = format,
                                    selected = selectedFormat == format,
                                    onClick = { selectedFormat = format },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Scope Selection Cards
                        Text(
                            text = stringResource(R.string.export_scope_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        PdfScopeOptionCard(
                            title = stringResource(R.string.pdf_scope_current_shift),
                            subtitle = "${currentRecord.branch} • ${currentRecord.shift} • ${currentRecord.transactionDate} (1 $unitSingular)",
                            selected = selectedScope == PdfExportScope.CURRENT_SHIFT,
                            onClick = { selectedScope = PdfExportScope.CURRENT_SHIFT },
                            testTagName = "pdf_scope_current"
                        )

                        val branchCount = branchRecords.size.coerceAtLeast(1)
                        PdfScopeOptionCard(
                            title = stringResource(R.string.pdf_scope_active_branch, activeBranch.displayName),
                            subtitle = "${branchRecords.size} saved shift${if (branchRecords.size == 1) "" else "s"} ($branchCount ${if (branchCount == 1) unitSingular else unitPlural})",
                            selected = selectedScope == PdfExportScope.ACTIVE_BRANCH,
                            onClick = { selectedScope = PdfExportScope.ACTIVE_BRANCH },
                            testTagName = "pdf_scope_branch"
                        )

                        val allCount = allRecords.size.coerceAtLeast(1)
                        PdfScopeOptionCard(
                            title = stringResource(R.string.pdf_scope_all_records),
                            subtitle = "${allRecords.size} total shift record${if (allRecords.size == 1) "" else "s"} ($allCount ${if (allCount == 1) unitSingular else unitPlural})",
                            selected = selectedScope == PdfExportScope.ALL_RECORDS,
                            onClick = { selectedScope = PdfExportScope.ALL_RECORDS },
                            testTagName = "pdf_scope_all"
                        )

                        // Default Wi-Fi Printer Status Banner (EPSON L5290 Series)
                        DefaultPrinterStatusCard(
                            printerState = printerState,
                            onRescan = onRescanPrinter
                        )

                        // Row 1: Save Locally vs Share File
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSaveToDevice(selectedRecords, scopeLabel, selectedFormat) },
                                enabled = !isBusy && selectedRecords.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("pdf_save_locally_button")
                            ) {
                                if (isExporting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.pdf_action_save),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = { onShareFile(selectedRecords, scopeLabel, selectedFormat) },
                                enabled = !isBusy && selectedRecords.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("pdf_share_button")
                            ) {
                                if (isExporting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.pdf_action_share, selectedFormat.label),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Row 2: Direct Print to Default Printer (EPSON L5290 Series)
                        val connectedPrinter = (printerState as? PrinterConnectionState.Connected)?.printer
                        val printButtonLabel = if (connectedPrinter != null) {
                            "Print to ${connectedPrinter.displayName} (${selectedRecords.size})"
                        } else {
                            "${stringResource(R.string.action_print)} (${selectedRecords.size} ${if (selectedRecords.size == 1) "page" else "pages"})"
                        }

                        FilledTonalButton(
                            onClick = { onPrintRecords(selectedRecords, scopeLabel) },
                            enabled = !isBusy && selectedRecords.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("export_print_button")
                        ) {
                            if (isPrinting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Print,
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = printButtonLabel,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Optional system print dialog trigger for custom copies/other printers
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(
                                onClick = { onSystemPrintFallback(selectedRecords, scopeLabel) },
                                enabled = !isBusy && selectedRecords.isNotEmpty(),
                                modifier = Modifier.testTag("export_system_print_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.printer_action_system_dialog),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultPrinterStatusCard(
    printerState: PrinterConnectionState,
    onRescan: () -> Unit
) {
    val isConnected = printerState is PrinterConnectionState.Connected
    val isSearching = printerState is PrinterConnectionState.Searching

    val containerColor = when (printerState) {
        is PrinterConnectionState.Connected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        is PrinterConnectionState.Searching -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        is PrinterConnectionState.NotFound -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val borderColor = when (printerState) {
        is PrinterConnectionState.Connected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
        is PrinterConnectionState.Searching -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        is PrinterConnectionState.NotFound -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("default_printer_status_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isConnected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                            isSearching -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = if (isConnected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(R.string.printer_default_label)}: ${stringResource(R.string.printer_default_name)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusText = when (printerState) {
                    is PrinterConnectionState.Connected ->
                        stringResource(R.string.printer_status_connected, printerState.printer.endpointLabel)
                    is PrinterConnectionState.Searching ->
                        stringResource(R.string.printer_status_searching)
                    is PrinterConnectionState.NotFound ->
                        stringResource(R.string.printer_status_not_found)
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isConnected) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (!isSearching) {
                IconButton(
                    onClick = onRescan,
                    modifier = Modifier.testTag("printer_rescan_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.printer_action_rescan),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatChip(
    format: ExportFormat,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = AppMotion.SmoothColorSpec,
        label = "format_chip_bg_${format.name}"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.SmoothColorSpec,
        label = "format_chip_fg_${format.name}"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(48.dp)
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick
            )
            .testTag("export_format_${format.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (format == ExportFormat.PDF) Icons.Filled.PictureAsPdf else Icons.Filled.Image,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = format.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
private fun PdfScopeOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
        },
        animationSpec = AppMotion.SmoothColorSpec,
        label = "pdf_scope_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = AppMotion.SmoothColorSpec,
        label = "pdf_scope_border"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick
            )
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
