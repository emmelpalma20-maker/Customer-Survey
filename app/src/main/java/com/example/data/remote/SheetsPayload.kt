package com.example.data.remote

import com.example.data.local.SurveyEntity
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SurveySyncPayload(
    val branchOutlet: String,
    val transactionDate: String,
    val shift: String,
    val salesStaffOnDuty: String,
    val openingTime: String,
    val closingTime: String,
    val pumasok: Int,
    val bumili: Int,
    val hindiBumili: Int,
    val outOfStockQty: Int,
    val priceIssuesQty: Int,
    val dontHaveEnoughMoneyQty: Int,
    val canvassQty: Int,
    val outOfStockItems: List<String>,
    val priceIssuesItems: List<String>,
    val dontHaveEnoughMoneyItems: List<String>,
    val canvassItems: List<String>
)

@JsonClass(generateAdapter = true)
data class SheetsSyncResponse(
    val status: String? = null,
    val message: String? = null,
    val sheetName: String? = null,
    val createdNewTab: Boolean? = null,
    val shift: String? = null
)

fun SurveyEntity.toSyncPayload(): SurveySyncPayload = SurveySyncPayload(
    branchOutlet = branch,
    transactionDate = transactionDate,
    shift = shift,
    salesStaffOnDuty = salesStaffOnDuty.trim(),
    openingTime = openingTime.trim(),
    closingTime = closingTime.trim(),
    pumasok = pumasok,
    bumili = bumili,
    hindiBumili = hindiBumili,
    outOfStockQty = outOfStockQty,
    priceIssuesQty = priceIssuesQty,
    dontHaveEnoughMoneyQty = noMoneyQty,
    canvassQty = canvassQty,
    outOfStockItems = outOfStockItems.take(SurveyEntity.MAX_ITEMIZED_ENTRIES),
    priceIssuesItems = priceIssuesItems.take(SurveyEntity.MAX_ITEMIZED_ENTRIES),
    dontHaveEnoughMoneyItems = noMoneyItems.take(SurveyEntity.MAX_ITEMIZED_ENTRIES),
    canvassItems = canvassItems.take(SurveyEntity.MAX_ITEMIZED_ENTRIES)
)
