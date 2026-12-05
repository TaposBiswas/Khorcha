package com.example.util

import android.content.Context
import com.example.data.model.Account
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelExporter {

    private fun escapeXml(input: String): String {
        return input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    /**
     * Builds a real, standards-compliant OpenXML (.xlsx) multi-sheet workbook.
     */
    fun exportToExcel(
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
        val fileName = "Khorcha_Statement_${safePeriod}_${System.currentTimeMillis()}.xlsx"
        val outputFile = File(exportDir, fileName)

        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
        val incomes = transactions.filter { it.type == TransactionType.INCOME }
        val transfers = transactions.filter { it.type == TransactionType.TRANSFER }

        ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
            // 1. [Content_Types].xml
            addZipEntry(zip, "[Content_Types].xml", getContentTypesXml())

            // 2. _rels/.rels
            addZipEntry(zip, "_rels/.rels", getRootRelsXml())

            // 3. xl/_rels/workbook.xml.rels
            addZipEntry(zip, "xl/_rels/workbook.xml.rels", getWorkbookRelsXml())

            // 4. xl/workbook.xml
            addZipEntry(zip, "xl/workbook.xml", getWorkbookXml())

            // 5. xl/styles.xml
            addZipEntry(zip, "xl/styles.xml", getStylesXml())

            // 6. xl/worksheets/sheet1.xml (Summary)
            val sheet1Xml = buildSummarySheet(
                periodLabel,
                openingBalancePoisha,
                totalIncomePoisha,
                totalExpensePoisha,
                netFlowPoisha,
                closingBalancePoisha,
                transactions.size,
                expenses.size,
                incomes.size,
                transfers.size
            )
            addZipEntry(zip, "xl/worksheets/sheet1.xml", sheet1Xml)

            // 7. xl/worksheets/sheet2.xml (Transactions)
            val sheet2Xml = buildTransactionsSheet(transactions, accountMap)
            addZipEntry(zip, "xl/worksheets/sheet2.xml", sheet2Xml)

            // 8. xl/worksheets/sheet3.xml (Expenses)
            val sheet3Xml = buildExpensesSheet(expenses, accountMap)
            addZipEntry(zip, "xl/worksheets/sheet3.xml", sheet3Xml)

            // 9. xl/worksheets/sheet4.xml (Income)
            val sheet4Xml = buildIncomeSheet(incomes, accountMap)
            addZipEntry(zip, "xl/worksheets/sheet4.xml", sheet4Xml)

            // 10. xl/worksheets/sheet5.xml (Accounts)
            val sheet5Xml = buildAccountsSheet(accounts, accountBalances)
            addZipEntry(zip, "xl/worksheets/sheet5.xml", sheet5Xml)

            // 11. xl/worksheets/sheet6.xml (Transfers)
            val sheet6Xml = buildTransfersSheet(transfers, accountMap)
            addZipEntry(zip, "xl/worksheets/sheet6.xml", sheet6Xml)
        }

        return outputFile
    }

    private fun addZipEntry(zip: ZipOutputStream, path: String, content: String) {
        val entry = ZipEntry(path)
        zip.putNextEntry(entry)
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun getContentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet4.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet5.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet6.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private fun getRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun getWorkbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet4.xml"/>
  <Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet5.xml"/>
  <Relationship Id="rId6" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet6.xml"/>
  <Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun getWorkbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Summary" sheetId="1" r:id="rId1"/>
    <sheet name="Transactions" sheetId="2" r:id="rId2"/>
    <sheet name="Expenses" sheetId="3" r:id="rId3"/>
    <sheet name="Income" sheetId="4" r:id="rId4"/>
    <sheet name="Accounts" sheetId="5" r:id="rId5"/>
    <sheet name="Transfers" sheetId="6" r:id="rId6"/>
  </sheets>
</workbook>"""

    private fun getStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><name val="Calibri"/><sz val="11"/></font>
    <font><b/><name val="Calibri"/><sz val="11"/></font>
    <font><b/><name val="Calibri"/><sz val="14"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE2E8F0"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""

    private fun buildSummarySheet(
        periodLabel: String,
        openingBal: Long,
        totalIncome: Long,
        totalExpense: Long,
        netFlow: Long,
        closingBal: Long,
        totalTx: Int,
        expenseCount: Int,
        incomeCount: Int,
        transferCount: Int
    ): String {
        val rows = StringBuilder()
        var r = 1

        rows.append(createTitleRow(r++, "KHORCHA — FINANCIAL STATEMENT"))
        rows.append(createRow(r++, listOf("Tagline", "Every Taka, Accounted For.")))
        rows.append(createRow(r++, listOf("Reporting Period", periodLabel)))
        rows.append(createRow(r++, listOf("Generated On", DateUtils.formatDateTime(System.currentTimeMillis()))))
        rows.append(createRow(r++, listOf("Currency", "Bangladeshi Taka (BDT ৳)")))
        r++

        rows.append(createHeaderRow(r++, listOf("Financial Metric", "Amount (BDT)", "Notes")))
        rows.append(createDataRow(r++, listOf("Opening Balance", formatTakaVal(openingBal), "Prior balance before reporting period")))
        rows.append(createDataRow(r++, listOf("Total Income", formatTakaVal(totalIncome), "$incomeCount income transactions")))
        rows.append(createDataRow(r++, listOf("Total Expenses", formatTakaVal(totalExpense), "$expenseCount expense transactions")))
        rows.append(createDataRow(r++, listOf("Net Cash Flow", formatTakaVal(netFlow), "Income minus Expenses")))
        rows.append(createDataRow(r++, listOf("Closing Balance", formatTakaVal(closingBal), "Total available funds across accounts")))
        r++

        rows.append(createHeaderRow(r++, listOf("Transaction Counts", "Quantity", "")))
        rows.append(createDataRow(r++, listOf("Total Recorded", totalTx.toString(), "")))
        rows.append(createDataRow(r++, listOf("Expense Entries", expenseCount.toString(), "")))
        rows.append(createDataRow(r++, listOf("Income Entries", incomeCount.toString(), "")))
        rows.append(createDataRow(r++, listOf("Account-to-Account Transfers", transferCount.toString(), "Excluded from income/expenses")))

        return wrapSheetXml(rows.toString())
    }

    private fun buildTransactionsSheet(
        transactions: List<TransactionItem>,
        accountMap: Map<Long, Account>
    ): String {
        val rows = StringBuilder()
        var r = 1
        rows.append(createTitleRow(r++, "ALL TRANSACTIONS"))
        rows.append(createHeaderRow(r++, listOf("Date & Time", "Type", "Category", "Subcategory", "Account", "Amount (BDT)", "Fee (BDT)", "Recipient / Source", "Description")))

        for (tx in transactions) {
            val typeStr = tx.type.name
            val accStr = when (tx.type) {
                TransactionType.EXPENSE -> accountMap[tx.fromAccountId]?.name ?: "—"
                TransactionType.INCOME -> accountMap[tx.toAccountId]?.name ?: "—"
                TransactionType.TRANSFER -> {
                    val from = accountMap[tx.fromAccountId]?.name ?: "Account"
                    val to = accountMap[tx.toAccountId]?.name ?: "Account"
                    "$from ➔ $to"
                }
            }
            val amountVal = formatTakaVal(tx.amountPoisha)
            val feeVal = if (tx.feePoisha > 0) formatTakaVal(tx.feePoisha) else "0.00"

            rows.append(
                createDataRow(
                    r++,
                    listOf(
                        DateUtils.formatDateTime(tx.date),
                        typeStr,
                        tx.category,
                        tx.subcategory ?: "—",
                        accStr,
                        amountVal,
                        feeVal,
                        tx.merchantOrRecipient,
                        tx.description
                    )
                )
            )
        }
        return wrapSheetXml(rows.toString())
    }

    private fun buildExpensesSheet(
        expenses: List<TransactionItem>,
        accountMap: Map<Long, Account>
    ): String {
        val rows = StringBuilder()
        var r = 1
        rows.append(createTitleRow(r++, "EXPENSE BREAKDOWN & RECORDS"))
        val totalExpPoisha = expenses.sumOf { it.amountPoisha }
        rows.append(createRow(r++, listOf("Total Period Expenses", formatTakaVal(totalExpPoisha))))
        r++

        rows.append(createHeaderRow(r++, listOf("Date & Time", "Category", "Subcategory", "Account", "Amount (BDT)", "Merchant", "Notes")))
        for (tx in expenses) {
            rows.append(
                createDataRow(
                    r++,
                    listOf(
                        DateUtils.formatDateTime(tx.date),
                        tx.category,
                        tx.subcategory ?: "—",
                        accountMap[tx.fromAccountId]?.name ?: "—",
                        formatTakaVal(tx.amountPoisha),
                        tx.merchantOrRecipient,
                        tx.description
                    )
                )
            )
        }
        return wrapSheetXml(rows.toString())
    }

    private fun buildIncomeSheet(
        incomes: List<TransactionItem>,
        accountMap: Map<Long, Account>
    ): String {
        val rows = StringBuilder()
        var r = 1
        rows.append(createTitleRow(r++, "INCOME RECORDS"))
        val totalIncPoisha = incomes.sumOf { it.amountPoisha }
        rows.append(createRow(r++, listOf("Total Period Income", formatTakaVal(totalIncPoisha))))
        r++

        rows.append(createHeaderRow(r++, listOf("Date & Time", "Category", "Destination Account", "Amount (BDT)", "Source / Sender", "Notes")))
        for (tx in incomes) {
            rows.append(
                createDataRow(
                    r++,
                    listOf(
                        DateUtils.formatDateTime(tx.date),
                        tx.category,
                        accountMap[tx.toAccountId]?.name ?: "—",
                        formatTakaVal(tx.amountPoisha),
                        tx.merchantOrRecipient,
                        tx.description
                    )
                )
            )
        }
        return wrapSheetXml(rows.toString())
    }

    private fun buildAccountsSheet(
        accounts: List<Account>,
        accountBalances: Map<Long, Long>
    ): String {
        val rows = StringBuilder()
        var r = 1
        rows.append(createTitleRow(r++, "ACCOUNT BALANCES SUMMARY"))
        val totalBal = accounts.filter { it.isActive }.sumOf { accountBalances[it.id] ?: it.initialBalancePoisha }
        rows.append(createRow(r++, listOf("Total Active Available Balance", formatTakaVal(totalBal))))
        r++

        rows.append(createHeaderRow(r++, listOf("Account Name", "Type", "Account Number", "Opening Balance (BDT)", "Current Balance (BDT)", "Status")))
        for (acc in accounts) {
            val curBal = accountBalances[acc.id] ?: acc.initialBalancePoisha
            rows.append(
                createDataRow(
                    r++,
                    listOf(
                        acc.name,
                        acc.type,
                        acc.accountNumber.ifBlank { "—" },
                        formatTakaVal(acc.initialBalancePoisha),
                        formatTakaVal(curBal),
                        if (acc.isActive) "Active" else "Deactivated"
                    )
                )
            )
        }
        return wrapSheetXml(rows.toString())
    }

    private fun buildTransfersSheet(
        transfers: List<TransactionItem>,
        accountMap: Map<Long, Account>
    ): String {
        val rows = StringBuilder()
        var r = 1
        rows.append(createTitleRow(r++, "ACCOUNT-TO-ACCOUNT TRANSFERS"))
        val totalTransferAmount = transfers.sumOf { it.amountPoisha }
        val totalFees = transfers.sumOf { it.feePoisha }
        rows.append(createRow(r++, listOf("Total Transferred", formatTakaVal(totalTransferAmount))))
        rows.append(createRow(r++, listOf("Total Transfer Fees", formatTakaVal(totalFees))))
        r++

        rows.append(createHeaderRow(r++, listOf("Date & Time", "From Account", "To Account", "Amount (BDT)", "Transfer Fee (BDT)", "Notes")))
        for (tx in transfers) {
            rows.append(
                createDataRow(
                    r++,
                    listOf(
                        DateUtils.formatDateTime(tx.date),
                        accountMap[tx.fromAccountId]?.name ?: "—",
                        accountMap[tx.toAccountId]?.name ?: "—",
                        formatTakaVal(tx.amountPoisha),
                        formatTakaVal(tx.feePoisha),
                        tx.description
                    )
                )
            )
        }
        return wrapSheetXml(rows.toString())
    }

    private fun wrapSheetXml(sheetData: String): String {
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
$sheetData
  </sheetData>
</worksheet>"""
    }

    private fun createTitleRow(rowNum: Int, title: String): String {
        return "    <row r=\"$rowNum\"><c r=\"A$rowNum\" t=\"inlineStr\" s=\"2\"><is><t>${escapeXml(title)}</t></is></c></row>\n"
    }

    private fun createHeaderRow(rowNum: Int, cells: List<String>): String {
        val sb = StringBuilder("    <row r=\"$rowNum\">")
        cells.forEachIndexed { i, text ->
            val colLetter = getColumnLetter(i)
            sb.append("<c r=\"$colLetter$rowNum\" t=\"inlineStr\" s=\"1\"><is><t>${escapeXml(text)}</t></is></c>")
        }
        sb.append("</row>\n")
        return sb.toString()
    }

    private fun createDataRow(rowNum: Int, cells: List<String>): String {
        val sb = StringBuilder("    <row r=\"$rowNum\">")
        cells.forEachIndexed { i, text ->
            val colLetter = getColumnLetter(i)
            sb.append("<c r=\"$colLetter$rowNum\" t=\"inlineStr\" s=\"0\"><is><t>${escapeXml(text)}</t></is></c>")
        }
        sb.append("</row>\n")
        return sb.toString()
    }

    private fun createRow(rowNum: Int, cells: List<String>): String {
        return createDataRow(rowNum, cells)
    }

    private fun getColumnLetter(colIndex: Int): String {
        return when (colIndex) {
            0 -> "A"; 1 -> "B"; 2 -> "C"; 3 -> "D"; 4 -> "E"
            5 -> "F"; 6 -> "G"; 7 -> "H"; 8 -> "I"; 9 -> "J"
            else -> "K"
        }
    }

    private fun formatTakaVal(poisha: Long): String {
        return String.format(java.util.Locale.US, "%.2f", poisha / 100.0)
    }
}
