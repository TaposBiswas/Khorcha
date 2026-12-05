package com.example.util

import android.content.Context
import com.example.data.model.Account
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import java.io.File
import java.io.FileOutputStream

object CsvExporter {

    fun exportTransactionsToCsv(
        context: Context,
        transactions: List<TransactionItem>,
        accountMap: Map<Long, Account>
    ): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val fileName = "Khorcha_Transactions_${System.currentTimeMillis()}.csv"
        val outputFile = File(exportDir, fileName)

        FileOutputStream(outputFile).bufferedWriter().use { writer ->
            // Header
            writer.write("ID,Date,Type,Category,Subcategory,Account,DestinationAccount,Amount_BDT,Fee_BDT,Recipient_or_Source,Description\n")

            for (tx in transactions) {
                val fromAccName = accountMap[tx.fromAccountId]?.name ?: ""
                val toAccName = accountMap[tx.toAccountId]?.name ?: ""
                val amountStr = String.format(java.util.Locale.US, "%.2f", tx.amountPoisha / 100.0)
                val feeStr = String.format(java.util.Locale.US, "%.2f", tx.feePoisha / 100.0)
                val dateStr = DateUtils.formatStandardDate(tx.date)

                val line = listOf(
                    tx.id.toString(),
                    dateStr,
                    tx.type.name,
                    escapeCsv(tx.category),
                    escapeCsv(tx.subcategory ?: ""),
                    escapeCsv(fromAccName),
                    escapeCsv(toAccName),
                    amountStr,
                    feeStr,
                    escapeCsv(tx.merchantOrRecipient),
                    escapeCsv(tx.description)
                ).joinToString(",")

                writer.write("$line\n")
            }
        }

        return outputFile
    }

    fun generateBlankTemplateCsv(context: Context): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val outputFile = File(exportDir, "Khorcha_Import_Template.csv")
        FileOutputStream(outputFile).bufferedWriter().use { writer ->
            writer.write("Date,Type,Category,Subcategory,Account,DestinationAccount,Amount_BDT,Fee_BDT,Recipient_or_Source,Description\n")
            writer.write("12/10/2026,EXPENSE,Food and Groceries,Vegetables,bKash,,250.00,0.00,Local Bazar,Weekly fresh bazaar\n")
            writer.write("12/10/2026,INCOME,Salary,,Bank Account 1,,65000.00,0.00,Company Ltd,Monthly Salary\n")
            writer.write("12/10/2026,TRANSFER,,,,Bank Account 1,bKash,5000.00,10.00,,Transfer to mobile wallet\n")
        }
        return outputFile
    }

    private fun escapeCsv(str: String): String {
        return if (str.contains(",") || str.contains("\"") || str.contains("\n")) {
            "\"" + str.replace("\"", "\"\"") + "\""
        } else {
            str
        }
    }
}
