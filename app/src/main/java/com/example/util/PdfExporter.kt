package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.Account
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    // Standard A4 dimensions in points (72 DPI): 595 x 842
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun exportToPdf(
        context: Context,
        periodLabel: String,
        openingBalancePoisha: Long,
        totalIncomePoisha: Long,
        totalExpensePoisha: Long,
        netFlowPoisha: Long,
        closingBalancePoisha: Long,
        accounts: List<Account>,
        accountBalances: Map<Long, Long>,
        transactions: List<TransactionItem>,
        accountMap: Map<Long, Account>
    ): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val safePeriod = periodLabel.replace("[^a-zA-Z0-9]".toRegex(), "_")
        val fileName = "Khorcha_Statement_${safePeriod}_${System.currentTimeMillis()}.pdf"
        val outputFile = File(exportDir, fileName)

        val document = PdfDocument()

        // Paint definitions
        val titlePaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val subtitlePaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val sectionHeadingPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val colHeaderPaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val textPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val boldTextPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val rightIncomePaint = Paint().apply {
            color = Color.rgb(4, 120, 87) // Warm dark green
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val rightExpensePaint = Paint().apply {
            color = Color.rgb(153, 27, 27) // Warm dark maroon
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val rightTransferPaint = Paint().apply {
            color = Color.rgb(14, 116, 144) // Muted deep cyan
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.5f
            isAntiAlias = true
        }

        val headerBgPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val boxBgPaint = Paint().apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        val boxBorderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            isAntiAlias = true
        }

        fun drawTruncated(canvas: Canvas, text: String, x: Float, y: Float, maxWidth: Float, paint: Paint) {
            val measuredWidth = paint.measureText(text)
            if (measuredWidth <= maxWidth) {
                canvas.drawText(text, x, y, paint)
                return
            }
            val ellipsis = "…"
            val ellipsisWidth = paint.measureText(ellipsis)
            val availableWidth = maxWidth - ellipsisWidth
            if (availableWidth <= 0) {
                canvas.drawText(ellipsis, x, y, paint)
                return
            }
            val count = paint.breakText(text, true, availableWidth, null)
            val truncated = text.substring(0, count) + ellipsis
            canvas.drawText(truncated, x, y, paint)
        }

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas
        var currentY = MARGIN

        fun drawHeader() {
            // Heading 1: Date or Time Period Range as specifically requested by user
            val headerTitle = periodLabel.uppercase()
            canvas.drawText(headerTitle, MARGIN, currentY + 15f, titlePaint)
            currentY += 19f

            // Heading 2: Transaction History
            canvas.drawText("TRANSACTION HISTORY", MARGIN, currentY + 11f, sectionHeadingPaint)
            currentY += 15f

            val metaText = "Khorcha • Every Taka, Accounted For.   |   Generated: ${DateUtils.formatDateTime(System.currentTimeMillis())}   |   Currency: BDT (৳)"
            canvas.drawText(metaText, MARGIN, currentY + 8f, subtitlePaint)
            currentY += 14f

            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
            currentY += 12f
        }

        fun drawFooter() {
            canvas.drawLine(MARGIN, PAGE_HEIGHT - MARGIN - 8f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - MARGIN - 8f, linePaint)
            canvas.drawText("Khorcha Statement • Private & Confidential", MARGIN, PAGE_HEIGHT - MARGIN + 4f, subtitlePaint)
            val pageStr = "Page $pageNumber"
            val textWidth = subtitlePaint.measureText(pageStr)
            canvas.drawText(pageStr, PAGE_WIDTH - MARGIN - textWidth, PAGE_HEIGHT - MARGIN + 4f, subtitlePaint)
        }

        drawHeader()

        // Page 1: Financial Summary Box
        val boxHeight = 74f
        val boxRect = RectF(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + boxHeight)
        canvas.drawRoundRect(boxRect, 6f, 6f, boxBgPaint)
        canvas.drawRoundRect(boxRect, 6f, 6f, boxBorderPaint)

        val col1X = MARGIN + 12f
        val col2X = MARGIN + 185f
        val col3X = MARGIN + 355f

        // Row 1
        canvas.drawText("OPENING BALANCE", col1X, currentY + 17f, colHeaderPaint)
        canvas.drawText(CurrencyFormatter.formatTaka(openingBalancePoisha, showDecimals = true), col1X, currentY + 31f, boldTextPaint)

        canvas.drawText("TOTAL INCOME", col2X, currentY + 17f, colHeaderPaint)
        canvas.drawText("+" + CurrencyFormatter.formatTaka(totalIncomePoisha, showDecimals = true), col2X, currentY + 31f, Paint(boldTextPaint).apply { color = Color.rgb(4, 120, 87) })

        canvas.drawText("TOTAL EXPENSES", col3X, currentY + 17f, colHeaderPaint)
        canvas.drawText("-" + CurrencyFormatter.formatTaka(totalExpensePoisha, showDecimals = true), col3X, currentY + 31f, Paint(boldTextPaint).apply { color = Color.rgb(153, 27, 27) })

        // Row 2
        canvas.drawText("NET CASH FLOW", col1X, currentY + 49f, colHeaderPaint)
        val netPaint = Paint(boldTextPaint).apply { color = if (netFlowPoisha >= 0) Color.rgb(4, 120, 87) else Color.rgb(153, 27, 27) }
        canvas.drawText(CurrencyFormatter.formatTaka(netFlowPoisha, showSign = true), col1X, currentY + 63f, netPaint)

        canvas.drawText("CLOSING BALANCE", col2X, currentY + 49f, colHeaderPaint)
        canvas.drawText(CurrencyFormatter.formatTaka(closingBalancePoisha, showDecimals = true), col2X, currentY + 63f, boldTextPaint)

        val totalActiveBal = accounts.filter { it.isActive }.sumOf { accountBalances[it.id] ?: it.initialBalancePoisha }
        canvas.drawText("TOTAL AVAILABLE FUNDS", col3X, currentY + 49f, colHeaderPaint)
        canvas.drawText(CurrencyFormatter.formatTaka(totalActiveBal, showDecimals = true), col3X, currentY + 63f, boldTextPaint)

        currentY += boxHeight + 14f

        // Account Balances Section
        canvas.drawText("ACCOUNT BALANCES", MARGIN, currentY + 10f, sectionHeadingPaint)
        currentY += 15f

        val activeAccs = accounts.filter { it.isActive }
        val accColW = (PAGE_WIDTH - 2 * MARGIN) / 2f
        activeAccs.chunked(2).forEach { chunk ->
            chunk.forEachIndexed { i, acc ->
                val x = MARGIN + i * accColW
                val bal = accountBalances[acc.id] ?: acc.initialBalancePoisha
                val label = "${acc.name} (${acc.type}): "
                drawTruncated(canvas, label, x, currentY + 9f, accColW * 0.6f, subtitlePaint)
                val labelW = subtitlePaint.measureText(label).coerceAtMost(accColW * 0.6f)
                canvas.drawText(CurrencyFormatter.formatTaka(bal), x + labelW + 4f, currentY + 9f, boldTextPaint)
            }
            currentY += 14f
        }

        currentY += 8f
        canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
        currentY += 14f

        // Column offsets and maximum widths to completely prevent overlapping fonts:
        // Col 1: TIME       (MARGIN + 4f, width = 50f)
        // Col 2: TYPE       (MARGIN + 58f, width = 48f)
        // Col 3: CATEGORY   (MARGIN + 110f, width = 115f)
        // Col 4: ACCOUNT    (MARGIN + 230f, width = 85f)
        // Col 5: RECIPIENT  (MARGIN + 320f, width = 110f)
        // Col 6: AMOUNT     (PAGE_WIDTH - MARGIN - 6f, right aligned, width = 85f)
        val colTimeX = MARGIN + 4f
        val colTimeW = 50f

        val colTypeX = MARGIN + 58f
        val colTypeW = 48f

        val colCatX = MARGIN + 110f
        val colCatW = 115f

        val colAccX = MARGIN + 230f
        val colAccW = 85f

        val colNoteX = MARGIN + 320f
        val colNoteW = 110f

        val colAmtRight = PAGE_WIDTH - MARGIN - 6f

        fun drawTableColumnHeader() {
            canvas.drawRect(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + 18f, headerBgPaint)
            canvas.drawText("TIME", colTimeX, currentY + 12f, colHeaderPaint)
            canvas.drawText("TYPE", colTypeX, currentY + 12f, colHeaderPaint)
            canvas.drawText("CATEGORY", colCatX, currentY + 12f, colHeaderPaint)
            canvas.drawText("ACCOUNT", colAccX, currentY + 12f, colHeaderPaint)
            canvas.drawText("RECIPIENT / NOTES", colNoteX, currentY + 12f, colHeaderPaint)

            val amtHeaderPaint = Paint(colHeaderPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("AMOUNT (BDT)", colAmtRight, currentY + 12f, amtHeaderPaint)
            currentY += 21f
        }

        drawTableColumnHeader()

        // Group transactions by date
        val groupedByDate = transactions.groupBy { DateUtils.getDayLabel(it.date) }

        for ((dayLabel, dayTxs) in groupedByDate) {
            // Check page break
            if (currentY > PAGE_HEIGHT - MARGIN - 60f) {
                drawFooter()
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                currentY = MARGIN
                drawHeader()
                drawTableColumnHeader()
            }

            val dayExp = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                    dayTxs.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
            val dayInc = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }

            // Day Header Bar
            canvas.drawRect(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + 16f, boxBgPaint)
            canvas.drawText(dayLabel, MARGIN + 6f, currentY + 11f, boldTextPaint)

            var subtotalStr = ""
            if (dayExp > 0) subtotalStr += "Spent: -${CurrencyFormatter.formatTaka(dayExp, showDecimals = false)}   "
            if (dayInc > 0) subtotalStr += "Income: +${CurrencyFormatter.formatTaka(dayInc, showDecimals = false)}"
            if (subtotalStr.isNotEmpty()) {
                val subPaint = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText(subtotalStr, PAGE_WIDTH - MARGIN - 6f, currentY + 11f, subPaint)
            }
            currentY += 20f

            // Day Transactions
            for (tx in dayTxs) {
                if (currentY > PAGE_HEIGHT - MARGIN - 38f) {
                    drawFooter()
                    document.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    page = document.startPage(pageInfo)
                    canvas = page.canvas
                    currentY = MARGIN
                    drawHeader()
                    drawTableColumnHeader()
                }

                val timeStr = DateUtils.formatTime(tx.date)
                val typeStr = tx.type.name
                val catStr = if (!tx.subcategory.isNullOrBlank()) "${tx.category} • ${tx.subcategory}" else tx.category
                val accStr = when (tx.type) {
                    TransactionType.EXPENSE -> accountMap[tx.fromAccountId]?.name ?: "—"
                    TransactionType.INCOME -> accountMap[tx.toAccountId]?.name ?: "—"
                    TransactionType.TRANSFER -> {
                        val from = accountMap[tx.fromAccountId]?.name ?: "Acc"
                        val to = accountMap[tx.toAccountId]?.name ?: "Acc"
                        "$from ➔ $to"
                    }
                }
                val noteStr = buildString {
                    if (tx.merchantOrRecipient.isNotBlank()) append(tx.merchantOrRecipient)
                    if (tx.description.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(tx.description)
                    }
                }.ifBlank { "—" }

                val (amtPaint, prefix) = when (tx.type) {
                    TransactionType.EXPENSE -> Pair(rightExpensePaint, "-")
                    TransactionType.INCOME -> Pair(rightIncomePaint, "+")
                    TransactionType.TRANSFER -> Pair(rightTransferPaint, "⇄ ")
                }
                val amtStr = prefix + CurrencyFormatter.formatTaka(tx.amountPoisha, showDecimals = true)

                // Render each column strictly bounded with drawTruncated: NO overlapping fonts!
                drawTruncated(canvas, timeStr, colTimeX, currentY + 11f, colTimeW, subtitlePaint)
                drawTruncated(canvas, typeStr, colTypeX, currentY + 11f, colTypeW, textPaint)
                drawTruncated(canvas, catStr, colCatX, currentY + 11f, colCatW, boldTextPaint)
                drawTruncated(canvas, accStr, colAccX, currentY + 11f, colAccW, textPaint)
                drawTruncated(canvas, noteStr, colNoteX, currentY + 11f, colNoteW, subtitlePaint)
                // Right aligned amount sits at colAmtRight
                canvas.drawText(amtStr, colAmtRight, currentY + 11f, amtPaint)

                currentY += 18f
                canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
                currentY += 2f
            }
            currentY += 7f
        }

        drawFooter()
        document.finishPage(page)

        FileOutputStream(outputFile).use { out ->
            document.writeTo(out)
        }
        document.close()

        return outputFile
    }
}
