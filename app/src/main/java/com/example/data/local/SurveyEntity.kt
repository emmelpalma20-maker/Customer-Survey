package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.Branch
import com.example.model.ReasonCategory
import com.example.model.Shift

@Entity(
    tableName = "survey_records",
    indices = [Index(value = ["branch", "transactionDate", "shift"], unique = true)]
)
data class SurveyEntity(
    @PrimaryKey
    val id: String,
    val branch: String,
    val transactionDate: String,
    val shift: String,
    val salesStaffOnDuty: String = "",
    val openingTime: String = "",
    val closingTime: String = "",
    val pumasok: Int = 0,
    val bumili: Int = 0,
    val hindiBumili: Int = 0,
    val autoComputePumasok: Boolean = true,
    val outOfStockQty: Int = 0,
    val priceIssuesQty: Int = 0,
    val noMoneyQty: Int = 0,
    val canvassQty: Int = 0,
    val outOfStockItems: List<String> = emptyList(),
    val priceIssuesItems: List<String> = emptyList(),
    val noMoneyItems: List<String> = emptyList(),
    val canvassItems: List<String> = emptyList(),
    val isSynced: Boolean = false,
    val lastModifiedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long? = null,
    val lastSyncError: String? = null
) {
    val totalReasonQty: Int
        get() = outOfStockQty + priceIssuesQty + noMoneyQty + canvassQty

    fun qtyFor(category: ReasonCategory): Int = when (category) {
        ReasonCategory.OUT_OF_STOCK -> outOfStockQty
        ReasonCategory.PRICE_ISSUES -> priceIssuesQty
        ReasonCategory.NO_MONEY -> noMoneyQty
        ReasonCategory.CANVASS -> canvassQty
    }

    fun itemsFor(category: ReasonCategory): List<String> = when (category) {
        ReasonCategory.OUT_OF_STOCK -> outOfStockItems
        ReasonCategory.PRICE_ISSUES -> priceIssuesItems
        ReasonCategory.NO_MONEY -> noMoneyItems
        ReasonCategory.CANVASS -> canvassItems
    }

    companion object {
        const val MAX_ITEMIZED_ENTRIES = 20

        fun buildId(branch: String, transactionDate: String, shift: String): String =
            "${branch.trim().uppercase()}_${transactionDate.trim()}_${shift.trim().uppercase()}"

        fun createEmpty(
            branch: Branch,
            transactionDate: String,
            shift: Shift
        ): SurveyEntity = SurveyEntity(
            id = buildId(branch.displayName, transactionDate, shift.label),
            branch = branch.displayName,
            transactionDate = transactionDate,
            shift = shift.label,
            openingTime = shift.defaultOpeningTime,
            closingTime = shift.defaultClosingTime,
            isSynced = false,
            lastModifiedAt = System.currentTimeMillis()
        )
    }
}
