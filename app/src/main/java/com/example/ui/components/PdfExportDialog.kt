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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.SurveyEntity
import com.example.model.Branch
import com.example.ui.theme.AppMotion
import com.example.ui.theme.pressScale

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
    onSaveToDevice: (records: List<SurveyEntity>, scopeLabel: String) -> Unit,
    onSharePdf: (records: List<SurveyEntity>, scopeLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedScope by remember(initialScope) { mutableStateOf(initialScope) }
    var visible by remember { mutableStateOf(false) }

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

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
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
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.errorContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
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
                                enabled = !isExporting,
                                modifier = Modifier.testTag("pdf_export_close_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close")
                            }
                        }

                        // Scope Selection Cards
                        PdfScopeOptionCard(
                            title = stringResource(R.string.pdf_scope_current_shift),
                            subtitle = "${currentRecord.branch} • ${currentRecord.shift} • ${currentRecord.transactionDate} (1 page)",
                            selected = selectedScope == PdfExportScope.CURRENT_SHIFT,
                            onClick = { selectedScope = PdfExportScope.CURRENT_SHIFT },
                            testTagName = "pdf_scope_current"
                        )

                        PdfScopeOptionCard(
                            title = stringResource(R.string.pdf_scope_active_branch, activeBranch.displayName),
                            subtitle = "${branchRecords.size} saved shift${if (branchRecords.size == 1) "" else "s"} for ${activeBranch.displayName}",
                            selected = selectedScope == PdfExportScope.ACTIVE_BRANCH,
                            onClick = { selectedScope = PdfExportScope.ACTIVE_BRANCH },
                            testTagName = "pdf_scope_branch"
                        )

                        PdfScopeOptionCard(
                            title = stringResource(R.string.pdf_scope_all_records),
                            subtitle = "${allRecords.size} total shift record${if (allRecords.size == 1) "" else "s"} across all branches",
                            selected = selectedScope == PdfExportScope.ALL_RECORDS,
                            onClick = { selectedScope = PdfExportScope.ALL_RECORDS },
                            testTagName = "pdf_scope_all"
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        // Action Buttons: Save Locally vs Share PDF
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSaveToDevice(selectedRecords, scopeLabel) },
                                enabled = !isExporting && selectedRecords.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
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
                                Text(stringResource(R.string.pdf_action_save))
                            }

                            Button(
                                onClick = { onSharePdf(selectedRecords, scopeLabel) },
                                enabled = !isExporting && selectedRecords.isNotEmpty(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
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
                                Text(stringResource(R.string.pdf_action_share))
                            }
                        }
                    }
                }
            }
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
