package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.SurveyEntity
import com.example.model.Shift
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SurveyPdfExporter {

    // Standard US Letter page at 72 DPI (612 x 792 pt) for crisp printing and sharing
    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 28f
    private const val MARGIN_TOP = 26f
    private const val MARGIN_BOTTOM = 26f

    // Palette matching the official Customer Survey Report template
    private val COLOR_TITLE_NAVY = Color.parseColor("#0B3B69")
    private val COLOR_BORDER_DARK = Color.parseColor("#444444")
    private val COLOR_GRID_LIGHT = Color.parseColor("#D5D9DF")
    private val COLOR_HEADER_PUMASOK = Color.parseColor("#FCE29F")
    private val COLOR_HEADER_BUMILI = Color.parseColor("#B7D7A8")
    private val COLOR_HEADER_HINDI = Color.parseColor("#EA866A")
    private val COLOR_HEADER_REASONS = Color.parseColor("#A4C2F4")
    private val COLOR_HEADER_ITEMS = Color.parseColor("#6D9EEB")
    private val COLOR_TEXT_PUMASOK = Color.parseColor("#A61C00")
    private val COLOR_TEXT_BUMILI = Color.parseColor("#274E13")
    private val COLOR_TEXT_HINDI = Color.parseColor("#0000CC")
    private val COLOR_TEXT_DARK = Color.parseColor("#111111")
    private val COLOR_TEXT_MUTED = Color.parseColor("#5F6368")

    fun suggestFileName(scopeLabel: String): String {
        val safeScope = scopeLabel
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "All_Records" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "Customer_Survey_${safeScope}_$stamp.pdf"
    }

    suspend fun writePdfToOutputStream(
        records: List<SurveyEntity>,
        outputStream: OutputStream
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val ordered = sortRecordsForReport(records)
            require(ordered.isNotEmpty()) { "No records available to export." }
            val pdf = buildPdfDocument(ordered)
            try {
                pdf.writeTo(outputStream)
                outputStream.flush()
            } finally {
                pdf.close()
            }
            ordered.size
        }
    }

    suspend fun generateShareablePdfUri(
        context: Context,
        records: List<SurveyEntity>,
        fileName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val ordered = sortRecordsForReport(records)
            require(ordered.isNotEmpty()) { "No records available to export." }
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            // Clean stale temp exports older than 1 day
            exportDir.listFiles()?.forEach { file ->
                if (System.currentTimeMillis() - file.lastModified() > 86_400_000L) {
                    file.delete()
                }
            }
            val outFile = File(exportDir, fileName)
            val pdf = buildPdfDocument(ordered)
            try {
                FileOutputStream(outFile).use { fos ->
                    pdf.writeTo(fos)
                    fos.flush()
                }
            } finally {
                pdf.close()
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        }
    }

    private fun sortRecordsForReport(records: List<SurveyEntity>): List<SurveyEntity> {
        return records.sortedWith(
            compareBy<SurveyEntity> { it.branch }
                .thenByDescending { DateTimeUtils.parseDateToUtcMillis(it.transactionDate) ?: 0L }
                .thenBy { Shift.fromLabel(it.shift).ordinal }
        )
    }

    private fun buildPdfDocument(records: List<SurveyEntity>): PdfDocument {
        val document = PdfDocument()
        val exportTimestamp = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.US).format(Date())

        records.forEachIndexed { index, record ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
            val page = document.startPage(pageInfo)
            drawSurveyReportPage(
                canvas = page.canvas,
                record = record,
                pageNumber = index + 1,
                totalPages = records.size,
                exportTimestamp = exportTimestamp
            )
            document.finishPage(page)
        }
        return document
    }

    private fun drawSurveyReportPage(
        canvas: Canvas,
        record: SurveyEntity,
        pageNumber: Int,
        totalPages: Int,
        exportTimestamp: String
    ) {
        val contentWidth = PAGE_WIDTH - MARGIN_X * 2f
        val left = MARGIN_X
        val right = PAGE_WIDTH - MARGIN_X
        val colWidth = contentWidth / 4f

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER_DARK
            strokeWidth = 0.9f
        }
        val lightGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_GRID_LIGHT
            strokeWidth = 0.55f
        }

        // White page background
        fillPaint.color = Color.WHITE
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), fillPaint)

        // 1. Report Title Header ("Customer Survey Report")
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TITLE_NAVY
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        var currentY = MARGIN_TOP + 18f
        canvas.drawText("Customer Survey Report", PAGE_WIDTH / 2f, currentY, titlePaint)
        currentY += 12f

        // 2. Metadata Grid (3 rows x 4 columns)
        val metaRowHeight = 18f
        val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val metaValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val metaShiftValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val metaRows = listOf(
            arrayOf("Branch Outlet:", record.branch, "Shift:", record.shift),
            arrayOf("Transaction Date:", record.transactionDate, "Sales Staff on Duty:", record.salesStaffOnDuty),
            arrayOf("Opening Time:", record.openingTime, "Closing Time:", record.closingTime)
        )

        val metaTop = currentY
        metaRows.forEachIndexed { rowIdx, row ->
            val top = metaTop + rowIdx * metaRowHeight
            val bottom = top + metaRowHeight
            val textBaseline = top + metaRowHeight * 0.70f

            for (c in 0 until 4) {
                val cLeft = left + c * colWidth
                val cRight = cLeft + colWidth
                canvas.drawRect(cLeft, top, cRight, bottom, borderPaint)
            }

            // Col 0: label right-aligned
            canvas.drawText(row[0], left + colWidth - 6f, textBaseline, metaLabelPaint)
            // Col 1: value left-aligned
            drawEllipsizedText(canvas, row[1], left + colWidth + 6f, textBaseline, colWidth - 12f, metaValuePaint)
            // Col 2: label right-aligned
            canvas.drawText(row[2], left + colWidth * 3f - 6f, textBaseline, metaLabelPaint)
            // Col 3: value (Shift centered bold, others left-aligned)
            if (rowIdx == 0) {
                canvas.drawText(row[3], left + colWidth * 3.5f, textBaseline, metaShiftValuePaint)
            } else {
                drawEllipsizedText(canvas, row[3], left + colWidth * 3f + 6f, textBaseline, colWidth - 12f, metaValuePaint)
            }
        }
        currentY = metaTop + metaRows.size * metaRowHeight + 10f

        // 3. First Section — Foot Traffic Tally & Reasons Summary
        val sectionHeaderHeight = 42f
        val sectionHeaderTop = currentY
        val sectionHeaderBottom = sectionHeaderTop + sectionHeaderHeight

        val headerColors = listOf(
            COLOR_HEADER_PUMASOK,
            COLOR_HEADER_BUMILI,
            COLOR_HEADER_HINDI,
            COLOR_HEADER_REASONS
        )
        headerColors.forEachIndexed { idx, colorInt ->
            val cLeft = left + idx * colWidth
            fillPaint.color = colorInt
            canvas.drawRect(cLeft, sectionHeaderTop, cLeft + colWidth, sectionHeaderBottom, fillPaint)
            canvas.drawRect(cLeft, sectionHeaderTop, cLeft + colWidth, sectionHeaderBottom, borderPaint)
        }

        val headerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val headerAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        // Col 0 Header: PUMASOK
        val c0Center = left + colWidth * 0.5f
        canvas.drawText("No. of Customers who visited", c0Center, sectionHeaderTop + 13f, headerLinePaint)
        canvas.drawText("the Store", c0Center, sectionHeaderTop + 24f, headerLinePaint)
        headerAccentPaint.color = COLOR_TEXT_PUMASOK
        canvas.drawText("(PUMASOK)", c0Center, sectionHeaderTop + 36f, headerAccentPaint)

        // Col 1 Header: BUMILI
        val c1Center = left + colWidth * 1.5f
        canvas.drawText("No. of Customers who", c1Center, sectionHeaderTop + 13f, headerLinePaint)
        canvas.drawText("purchased", c1Center, sectionHeaderTop + 24f, headerLinePaint)
        headerAccentPaint.color = COLOR_TEXT_BUMILI
        canvas.drawText("(BUMILI)", c1Center, sectionHeaderTop + 36f, headerAccentPaint)

        // Col 2 Header: HINDI BUMILI
        val c2Center = left + colWidth * 2.5f
        canvas.drawText("No. of Customers who did", c2Center, sectionHeaderTop + 13f, headerLinePaint)
        canvas.drawText("not Purchase", c2Center, sectionHeaderTop + 24f, headerLinePaint)
        headerAccentPaint.color = COLOR_TEXT_HINDI
        canvas.drawText("(HINDI BUMILI)", c2Center, sectionHeaderTop + 36f, headerAccentPaint)

        // Col 3 Header: REASONS
        val c3Center = left + colWidth * 3.5f
        headerLinePaint.textSize = 9.5f
        canvas.drawText("REASONS", c3Center, sectionHeaderTop + 34f, headerLinePaint)

        // Main Tally Body (height = 240pt, split into 4 equal 60pt reason blocks in Col 3)
        val tallyBodyTop = sectionHeaderBottom
        val tallyBodyHeight = 236f
        val tallyBodyBottom = tallyBodyTop + tallyBodyHeight

        for (c in 0 until 4) {
            val cLeft = left + c * colWidth
            canvas.drawRect(cLeft, tallyBodyTop, cLeft + colWidth, tallyBodyBottom, borderPaint)
        }

        val bigNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bigNumberY = tallyBodyTop + tallyBodyHeight * 0.54f
        canvas.drawText(record.pumasok.toString(), c0Center, bigNumberY, bigNumberPaint)
        canvas.drawText(record.bumili.toString(), c1Center, bigNumberY, bigNumberPaint)
        canvas.drawText(record.hindiBumili.toString(), c2Center, bigNumberY, bigNumberPaint)

        // Col 3: 4 stacked Reason sub-boxes
        val reasonBoxHeight = tallyBodyHeight / 4f
        val reasonTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val reasonQtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val reasonEntries = listOf(
            "Out of stock." to record.outOfStockQty,
            "Price Issues." to record.priceIssuesQty,
            "Don't have enough money" to record.noMoneyQty,
            "Canvass" to record.canvassQty
        )
        val col3Left = left + colWidth * 3f
        val col3Right = right

        reasonEntries.forEachIndexed { idx, (label, qty) ->
            val boxTop = tallyBodyTop + idx * reasonBoxHeight
            val boxBottom = boxTop + reasonBoxHeight
            if (idx > 0) {
                canvas.drawLine(col3Left, boxTop, col3Right, boxTop, borderPaint)
            }
            // Subtle label underline inside each reason block matching template
            val labelDividerY = boxTop + 15f
            canvas.drawLine(col3Left, labelDividerY, col3Right, labelDividerY, lightGridPaint)
            canvas.drawText(label, col3Left + 8f, boxTop + 11.5f, reasonTitlePaint)
            canvas.drawText(qty.toString(), c3Center, labelDividerY + (boxBottom - labelDividerY) * 0.64f, reasonQtyPaint)
        }

        currentY = tallyBodyBottom + 12f

        // 4. Second Section — Itemized Logs Table (20 rows: Rows 33-52)
        val itemHeaderHeight = 20f
        val itemHeaderTop = currentY
        val itemHeaderBottom = itemHeaderTop + itemHeaderHeight

        val itemHeaders = listOf(
            "Out of Stock",
            "Price Issues.",
            "Don't have enough money",
            "Canvass"
        )
        val itemHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        itemHeaders.forEachIndexed { idx, title ->
            val cLeft = left + idx * colWidth
            fillPaint.color = COLOR_HEADER_ITEMS
            canvas.drawRect(cLeft, itemHeaderTop, cLeft + colWidth, itemHeaderBottom, fillPaint)
            canvas.drawRect(cLeft, itemHeaderTop, cLeft + colWidth, itemHeaderBottom, borderPaint)
            canvas.drawText(title, cLeft + colWidth / 2f, itemHeaderTop + 13.5f, itemHeaderPaint)
        }

        val itemRowsTop = itemHeaderBottom
        val footerReserve = 24f
        val availableTableHeight = (PAGE_HEIGHT - MARGIN_BOTTOM - footerReserve) - itemRowsTop
        val rowCount = 20
        val itemRowHeight = (availableTableHeight / rowCount).coerceIn(14f, 18f)
        val itemTableBottom = itemRowsTop + itemRowHeight * rowCount

        val itemColumns = listOf(
            record.outOfStockItems,
            record.priceIssuesItems,
            record.noMoneyItems,
            record.canvassItems
        )

        val itemTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }

        // Draw 20 horizontal ruled lines + itemized remarks
        for (r in 0 until rowCount) {
            val rowTop = itemRowsTop + r * itemRowHeight
            val rowBottom = rowTop + itemRowHeight
            if (r > 0) {
                canvas.drawLine(left, rowTop, right, rowTop, lightGridPaint)
            }
            val baseline = rowTop + itemRowHeight * 0.72f
            itemColumns.forEachIndexed { colIdx, list ->
                val text = list.getOrNull(r)?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val cellLeft = left + colIdx * colWidth + 6f
                    drawEllipsizedText(canvas, text, cellLeft, baseline, colWidth - 12f, itemTextPaint)
                }
            }
        }

        // Crisp vertical column dividers & outer border for the 20-row itemized table
        canvas.drawRect(RectF(left, itemRowsTop, right, itemTableBottom), borderPaint)
        for (c in 1 until 4) {
            val x = left + c * colWidth
            canvas.drawLine(x, itemRowsTop, x, itemTableBottom, borderPaint)
        }

        // 5. Footer metadata line
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
        val footerY = PAGE_HEIGHT - MARGIN_BOTTOM + 6f
        val syncLabel = if (record.isSynced) "Synced to Google Sheets" else "Saved Locally (Offline Backup)"
        canvas.drawText(
            "Status: $syncLabel  •  Exported $exportTimestamp",
            left,
            footerY,
            footerPaint
        )
        footerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            "Page $pageNumber of $totalPages",
            right,
            footerY,
            footerPaint
        )
    }

    private fun drawEllipsizedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: Paint
    ) {
        if (text.isEmpty()) return
        if (paint.measureText(text) <= maxWidth) {
            canvas.drawText(text, x, y, paint)
            return
        }
        val ellipsis = "…"
        val ellipsisWidth = paint.measureText(ellipsis)
        val count = paint.breakText(text, true, (maxWidth - ellipsisWidth).coerceAtLeast(0f), null)
        val clipped = if (count > 0) text.substring(0, count) + ellipsis else ellipsis
        canvas.drawText(clipped, x, y, paint)
    }
}
