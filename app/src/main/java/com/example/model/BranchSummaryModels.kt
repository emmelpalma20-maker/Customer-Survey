package com.example.model

import com.example.data.local.SurveyEntity
import com.example.util.DateTimeUtils

data class DailyFootTrafficSummary(
    val transactionDate: String,
    val dateMillis: Long,
    val totalPumasok: Int,
    val totalBumili: Int,
    val totalHindiBumili: Int,
    val shiftsLogged: List<Shift>,
    val allSynced: Boolean
) {
    val conversionPercent: Int
        get() = if (totalPumasok > 0) {
            ((totalBumili.toFloat() / totalPumasok.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else {
            0
        }
}

data class ShiftAggregate(
    val shift: Shift,
    val recordCount: Int,
    val totalPumasok: Int,
    val totalBumili: Int,
    val totalHindiBumili: Int
) {
    val conversionPercent: Int
        get() = if (totalPumasok > 0) {
            ((totalBumili.toFloat() / totalPumasok.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else {
            0
        }
}

data class ReasonAggregate(
    val category: ReasonCategory,
    val totalQty: Int,
    val totalItemizedEntries: Int
)

data class BranchDashboardSummary(
    val branch: Branch,
    val totalDays: Int,
    val totalShifts: Int,
    val syncedShifts: Int,
    val totalPumasok: Int,
    val totalBumili: Int,
    val totalHindiBumili: Int,
    val shiftBreakdown: List<ShiftAggregate>,
    val reasonBreakdown: List<ReasonAggregate>,
    val dailySummariesDesc: List<DailyFootTrafficSummary>
) {
    val conversionPercent: Int
        get() = if (totalPumasok > 0) {
            ((totalBumili.toFloat() / totalPumasok.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else {
            0
        }

    val totalReasonQty: Int
        get() = reasonBreakdown.sumOf { it.totalQty }

    val dailySummariesChronological: List<DailyFootTrafficSummary>
        get() = dailySummariesDesc.asReversed()
}

object BranchSummaryAggregator {
    fun aggregate(
        branch: Branch,
        allRecords: List<SurveyEntity>
    ): BranchDashboardSummary {
        val branchRecords = allRecords.filter {
            Branch.fromDisplayName(it.branch) == branch
        }

        val byDate = branchRecords.groupBy { it.transactionDate.trim() }
        val dailyDesc = byDate.map { (dateStr, recordsForDay) ->
            val millis = DateTimeUtils.parseDateToUtcMillis(dateStr) ?: 0L
            val shifts = recordsForDay
                .map { Shift.fromLabel(it.shift) }
                .distinct()
                .sortedBy { it.ordinal }
            DailyFootTrafficSummary(
                transactionDate = dateStr,
                dateMillis = millis,
                totalPumasok = recordsForDay.sumOf { it.pumasok },
                totalBumili = recordsForDay.sumOf { it.bumili },
                totalHindiBumili = recordsForDay.sumOf { it.hindiBumili },
                shiftsLogged = shifts,
                allSynced = recordsForDay.all { it.isSynced }
            )
        }.sortedWith(
            compareByDescending<DailyFootTrafficSummary> { it.dateMillis }
                .thenByDescending { it.transactionDate }
        )

        val shiftAggregates = Shift.entries.map { shift ->
            val matching = branchRecords.filter { Shift.fromLabel(it.shift) == shift }
            ShiftAggregate(
                shift = shift,
                recordCount = matching.size,
                totalPumasok = matching.sumOf { it.pumasok },
                totalBumili = matching.sumOf { it.bumili },
                totalHindiBumili = matching.sumOf { it.hindiBumili }
            )
        }

        val reasonAggregates = ReasonCategory.entries.map { category ->
            ReasonAggregate(
                category = category,
                totalQty = branchRecords.sumOf { it.qtyFor(category) },
                totalItemizedEntries = branchRecords.sumOf { it.itemsFor(category).size }
            )
        }

        return BranchDashboardSummary(
            branch = branch,
            totalDays = dailyDesc.size,
            totalShifts = branchRecords.size,
            syncedShifts = branchRecords.count { it.isSynced },
            totalPumasok = branchRecords.sumOf { it.pumasok },
            totalBumili = branchRecords.sumOf { it.bumili },
            totalHindiBumili = branchRecords.sumOf { it.hindiBumili },
            shiftBreakdown = shiftAggregates,
            reasonBreakdown = reasonAggregates,
            dailySummariesDesc = dailyDesc
        )
    }
}
