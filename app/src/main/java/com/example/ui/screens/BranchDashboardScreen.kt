package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Branch
import com.example.model.BranchDashboardSummary
import com.example.model.DailyFootTrafficSummary
import com.example.model.ReasonAggregate
import com.example.model.ReasonCategory
import com.example.model.ShiftAggregate
import com.example.ui.theme.AnimatedCounterText
import com.example.ui.theme.AppMotion
import com.example.ui.theme.pressScale

@Composable
fun BranchDashboardScreen(
    selectedBranch: Branch,
    summary: BranchDashboardSummary,
    onSelectBranch: (Branch) -> Unit,
    onOpenDate: (Branch, String) -> Unit,
    onExportBranchPdf: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            val isWideScreen = maxWidth >= 720.dp

            Column(modifier = Modifier.fillMaxSize()) {
                DashboardTopHeader(
                    selectedBranch = selectedBranch,
                    canExportPdf = summary.totalShifts > 0,
                    onSelectBranch = onSelectBranch,
                    onExportBranchPdf = onExportBranchPdf,
                    onBack = onBack
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AnimatedContent(
                        targetState = summary,
                        transitionSpec = {
                            fadeIn(tween(240, easing = FastOutSlowInEasing))
                                .togetherWith(fadeOut(tween(180, easing = FastOutSlowInEasing)))
                        },
                        label = "dashboard_branch_content"
                    ) { activeSummary ->
                        Column(
                            modifier = Modifier
                                .widthIn(max = 880.dp)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                                .navigationBarsPadding(),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            if (activeSummary.totalShifts == 0) {
                                DashboardEmptyState(branch = activeSummary.branch)
                            } else {
                                // Hero Foot Traffic Aggregate KPI Card
                                HeroAggregateCard(summary = activeSummary)

                                // Daily Trend Grouped Bar Chart
                                DailyTrendChartCard(
                                    days = activeSummary.dailySummariesChronological.takeLast(7)
                                )

                                // Side-by-side on wide screens, stacked on phones
                                if (isWideScreen) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        ShiftComparisonCard(
                                            shifts = activeSummary.shiftBreakdown,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ReasonBreakdownCard(
                                            reasons = activeSummary.reasonBreakdown,
                                            totalReasons = activeSummary.totalReasonQty,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    ShiftComparisonCard(shifts = activeSummary.shiftBreakdown)
                                    ReasonBreakdownCard(
                                        reasons = activeSummary.reasonBreakdown,
                                        totalReasons = activeSummary.totalReasonQty
                                    )
                                }

                                // Day-by-Day Aggregated Ledger
                                DailyBreakdownSection(
                                    branch = activeSummary.branch,
                                    days = activeSummary.dailySummariesDesc,
                                    onOpenDate = onOpenDate
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTopHeader(
    selectedBranch: Branch,
    canExportPdf: Boolean,
    onSelectBranch: (Branch) -> Unit,
    onExportBranchPdf: () -> Unit,
    onBack: () -> Unit
) {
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
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("dashboard_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_dashboard_back),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dashboard_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = stringResource(R.string.dashboard_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    )
                }

                IconButton(
                    onClick = onExportBranchPdf,
                    enabled = canExportPdf,
                    modifier = Modifier.testTag("dashboard_export_pdf_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.onPrimary.copy(
                                    alpha = if (canExportPdf) 0.18f else 0.08f
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = stringResource(R.string.action_export_pdf),
                            tint = MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = if (canExportPdf) 1f else 0.45f
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Branch Selector Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Branch.entries.forEach { branch ->
                    val isSelected = branch == selectedBranch
                    val interaction = remember { MutableInteractionSource() }
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
                        },
                        animationSpec = AppMotion.SmoothColorSpec,
                        label = "dash_branch_bg_${branch.name}"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        animationSpec = AppMotion.SmoothColorSpec,
                        label = "dash_branch_fg_${branch.name}"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        modifier = Modifier
                            .weight(1f)
                            .pressScale(interaction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple()
                            ) { onSelectBranch(branch) }
                            .testTag("dashboard_branch_${branch.name.lowercase()}")
                    ) {
                        Text(
                            text = branch.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAggregateCard(summary: BranchDashboardSummary) {
    val animatedConversion by animateIntAsState(
        targetValue = summary.conversionPercent,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "hero_conversion_pct"
    )
    val conversionFraction by animateFloatAsState(
        targetValue = (summary.conversionPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "hero_conversion_bar"
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "${summary.branch.displayName} — All-Time Totals",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${summary.totalDays} day${if (summary.totalDays == 1) "" else "s"} • ${summary.totalShifts} shift${if (summary.totalShifts == 1) "" else "s"} (${summary.syncedShifts} synced)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3-Column KPI Strip: PUMASOK | BUMILI | HINDI BUMILI
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricTile(
                    label = stringResource(R.string.label_pumasok),
                    subtitle = stringResource(R.string.subtitle_pumasok),
                    value = summary.totalPumasok,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
                    testTagName = "dashboard_total_pumasok",
                    modifier = Modifier.weight(1f)
                )
                KpiMetricTile(
                    label = stringResource(R.string.label_bumili),
                    subtitle = stringResource(R.string.subtitle_bumili),
                    value = summary.totalBumili,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    testTagName = "dashboard_total_bumili",
                    modifier = Modifier.weight(1f)
                )
                KpiMetricTile(
                    label = stringResource(R.string.label_hindi_bumili),
                    subtitle = stringResource(R.string.subtitle_hindi_bumili),
                    value = summary.totalHindiBumili,
                    accentColor = MaterialTheme.colorScheme.error,
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    testTagName = "dashboard_total_hindi_bumili",
                    modifier = Modifier.weight(1f)
                )
            }

            // Overall Conversion Rate Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_conversion_rate),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$animatedConversion%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MaterialTheme.typography.displaySmall.fontFamily
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(conversionFraction)
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiMetricTile(
    label: String,
    subtitle: String,
    value: Int,
    accentColor: Color,
    containerColor: Color,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier.testTag(testTagName)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            AnimatedCounterText(
                count = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = MaterialTheme.typography.displaySmall.fontFamily
                ),
                color = accentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyTrendChartCard(days: List<DailyFootTrafficSummary>) {
    val enteredColor = MaterialTheme.colorScheme.primary
    val boughtColor = MaterialTheme.colorScheme.secondary
    val noBuyColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant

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
                Column {
                    Text(
                        text = stringResource(R.string.dashboard_daily_trend),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Last ${days.size} recorded day${if (days.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChartLegendDot(color = enteredColor, label = "In")
                    ChartLegendDot(color = boughtColor, label = "Buy")
                    ChartLegendDot(color = noBuyColor, label = "No")
                }
            }

            val maxVal = remember(days) {
                (days.maxOfOrNull { maxOf(it.totalPumasok, it.totalBumili, it.totalHindiBumili) } ?: 1)
                    .coerceAtLeast(1)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val chartHeight = size.height - 8.dp.toPx()
                // Subtle horizontal guide lines
                for (step in 0..3) {
                    val y = chartHeight * (step / 3f) + 4.dp.toPx()
                    drawLine(
                        color = gridColor.copy(alpha = 0.6f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val groupCount = days.size.coerceAtLeast(1)
                val groupWidth = size.width / groupCount
                val barGap = 3.dp.toPx()
                val maxBarWidth = 14.dp.toPx()
                val computedBarWidth = ((groupWidth * 0.72f) - (barGap * 2f)) / 3f
                val barWidth = computedBarWidth.coerceIn(4.dp.toPx(), maxBarWidth)
                val totalBarsWidth = barWidth * 3f + barGap * 2f
                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                days.forEachIndexed { idx, day ->
                    val groupLeft = idx * groupWidth + (groupWidth - totalBarsWidth) / 2f
                    val values = listOf(
                        day.totalPumasok to enteredColor,
                        day.totalBumili to boughtColor,
                        day.totalHindiBumili to noBuyColor
                    )
                    values.forEachIndexed { bIdx, (count, color) ->
                        val fraction = (count.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                        val barHeight = (chartHeight * fraction).coerceAtLeast(if (count > 0) 4.dp.toPx() else 0f)
                        val left = groupLeft + bIdx * (barWidth + barGap)
                        val top = chartHeight - barHeight + 4.dp.toPx()
                        if (barHeight > 0f) {
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(left, top),
                                size = Size(barWidth, barHeight),
                                cornerRadius = corner
                            )
                        }
                    }
                }
            }

            // Date labels under bar groups
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                days.forEach { day ->
                    val shortDate = day.transactionDate.take(5) // MM-dd
                    Text(
                        text = shortDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ShiftComparisonCard(
    shifts: List<ShiftAggregate>,
    modifier: Modifier = Modifier
) {
    val maxShiftEntered = remember(shifts) {
        (shifts.maxOfOrNull { it.totalPumasok } ?: 1).coerceAtLeast(1)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.dashboard_by_shift),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            shifts.forEach { agg ->
                val fillFraction by animateFloatAsState(
                    targetValue = (agg.totalPumasok.toFloat() / maxShiftEntered.toFloat()).coerceIn(0f, 1f),
                    animationSpec = tween(380, easing = FastOutSlowInEasing),
                    label = "shift_bar_${agg.shift.name}"
                )

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${agg.shift.label} (${agg.recordCount})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "In: ${agg.totalPumasok} • Buy: ${agg.totalBumili} (${agg.conversionPercent}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillFraction)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasonBreakdownCard(
    reasons: List<ReasonAggregate>,
    totalReasons: Int,
    modifier: Modifier = Modifier
) {
    val safeTotal = totalReasons.coerceAtLeast(1)

    Surface(
        modifier = modifier.fillMaxWidth(),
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
                    text = stringResource(R.string.dashboard_reasons_summary),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total: $totalReasons",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            reasons.forEach { agg ->
                val accentColor = when (agg.category) {
                    ReasonCategory.OUT_OF_STOCK -> MaterialTheme.colorScheme.error
                    ReasonCategory.PRICE_ISSUES -> MaterialTheme.colorScheme.tertiary
                    ReasonCategory.NO_MONEY -> MaterialTheme.colorScheme.primary
                    ReasonCategory.CANVASS -> MaterialTheme.colorScheme.secondary
                }
                val shareFraction by animateFloatAsState(
                    targetValue = if (totalReasons > 0) (agg.totalQty.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f) else 0f,
                    animationSpec = tween(380, easing = FastOutSlowInEasing),
                    label = "reason_bar_${agg.category.name}"
                )

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = agg.category.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${agg.totalQty} qty • ${agg.totalItemizedEntries} notes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(shareFraction)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(accentColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyBreakdownSection(
    branch: Branch,
    days: List<DailyFootTrafficSummary>,
    onOpenDate: (Branch, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.dashboard_daily_ledger),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Tap a date to open",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        days.forEach { day ->
            val interaction = remember { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(interaction, pressedScale = 0.98f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple()
                    ) { onOpenDate(branch, day.transactionDate) }
                    .testTag("dashboard_day_row_${day.transactionDate}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = day.transactionDate,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = MaterialTheme.typography.labelSmall.fontFamily
                                ),
                                fontWeight = FontWeight.Bold
                            )
                            day.shiftsLogged.forEach { shift ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = shift.label.take(3),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Icon(
                            imageVector = if (day.allSynced) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                            contentDescription = if (day.allSynced) "Synced" else "Local",
                            tint = if (day.allSynced) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Entered: ${day.totalPumasok}  •  Bought: ${day.totalBumili}  •  No Buy: ${day.totalHindiBumili}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${day.conversionPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardEmptyState(branch: Branch) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = stringResource(R.string.dashboard_empty_title, branch.displayName),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.dashboard_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
