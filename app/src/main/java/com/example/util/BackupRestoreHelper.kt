package com.example.util

import android.content.Context
import com.example.data.model.Account
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ParsedCsvRow(
    val rowNumber: Int,
    val dateMillis: Long,
    val type: TransactionType,
    val category: String,
    val subcategory: String?,
    val accountName: String,
    val destinationAccountName: String,
    val amountPoisha: Long,
    val feePoisha: Long,
    val recipientOrSource: String,
    val description: String,
    val isDuplicate: Boolean = false,
    val error: String? = null
)

data class FullBackupData(
    val accounts: List<Account>,
    val categories: List<CategoryItem>,
    val transactions: List<TransactionItem>
)

object BackupRestoreHelper {

    fun exportFullJsonBackup(
        context: Context,
        accounts: List<Account>,
        categories: List<CategoryItem>,
        transactions: List<TransactionItem>
    ): File {
        val root = JSONObject().apply {
            put("app", "Khorcha")
            put("version", 2)
            put("exportedAt", System.currentTimeMillis())

            val accountsArray = JSONArray()
            accounts.forEach { acc ->
                accountsArray.put(JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("type", acc.type)
                    put("accountNumber", acc.accountNumber)
                    put("initialBalancePoisha", acc.initialBalancePoisha)
                    put("openingDate", acc.openingDate)
                    put("iconKey", acc.iconKey)
                    put("colorHex", acc.colorHex)
                    put("isActive", acc.isActive)
                    put("orderIndex", acc.orderIndex)
                })
            }
            put("accounts", accountsArray)

            val categoriesArray = JSONArray()
            categories.forEach { cat ->
                categoriesArray.put(JSONObject().apply {
                    put("id", cat.id)
                    put("kind", cat.kind.name)
                    put("name", cat.name)
                    put("subcategoriesRaw", cat.subcategoriesRaw)
                    put("iconKey", cat.iconKey)
                    put("colorHex", cat.colorHex)
                    put("isCustom", cat.isCustom)
                    put("orderIndex", cat.orderIndex)
                })
            }
            put("categories", categoriesArray)

            val accMap = accounts.associateBy { it.id }
            val txArray = JSONArray()
            transactions.forEach { tx ->
                txArray.put(JSONObject().apply {
                    put("id", tx.id)
                    put("type", tx.type.name)
                    put("amountPoisha", tx.amountPoisha)
                    put("feePoisha", tx.feePoisha)
                    put("fromAccountId", tx.fromAccountId ?: JSONObject.NULL)
                    put("toAccountId", tx.toAccountId ?: JSONObject.NULL)
                    put("fromAccountName", accountMapName(tx.fromAccountId, accMap))
                    put("toAccountName", accountMapName(tx.toAccountId, accMap))
                    put("category", tx.category)
                    put("subcategory", tx.subcategory ?: "")
                    put("description", tx.description)
                    put("merchantOrRecipient", tx.merchantOrRecipient)
                    put("date", tx.date)
                })
            }
            put("transactions", txArray)
        }

        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val backupFile = File(exportDir, "Khorcha_Backup_${System.currentTimeMillis()}.json")
        FileOutputStream(backupFile).bufferedWriter().use {
            it.write(root.toString(2))
        }
        return backupFile
    }

    private fun accountMapName(id: Long?, map: Map<Long, Account>): String {
        if (id == null) return ""
        return map[id]?.name ?: ""
    }

    fun parseFullJsonBackup(jsonStr: String): FullBackupData? {
        return try {
            val root = JSONObject(jsonStr)
            val accountsList = mutableListOf<Account>()
            val accArray = root.optJSONArray("accounts") ?: JSONArray()
            for (i in 0 until accArray.length()) {
                val obj = accArray.getJSONObject(i)
                accountsList.add(
                    Account(
                        id = obj.optLong("id", 0L),
                        name = obj.getString("name"),
                        type = obj.getString("type"),
                        accountNumber = obj.optString("accountNumber", ""),
                        initialBalancePoisha = obj.optLong("initialBalancePoisha", 0L),
                        openingDate = obj.optLong("openingDate", System.currentTimeMillis()),
                        iconKey = obj.optString("iconKey", "bank"),
                        colorHex = obj.optString("colorHex", "#0284C7"),
                        isActive = obj.optBoolean("isActive", true),
                        orderIndex = obj.optInt("orderIndex", i)
                    )
                )
            }

            val categoriesList = mutableListOf<CategoryItem>()
            val catArray = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArray.length()) {
                val obj = catArray.getJSONObject(i)
                val kind = try {
                    CategoryKind.valueOf(obj.getString("kind"))
                } catch (e: Exception) {
                    CategoryKind.EXPENSE
                }
                categoriesList.add(
                    CategoryItem(
                        id = obj.optLong("id", 0L),
                        kind = kind,
                        name = obj.getString("name"),
                        subcategoriesRaw = obj.optString("subcategoriesRaw", ""),
                        iconKey = obj.optString("iconKey", "category"),
                        colorHex = obj.optString("colorHex", "#10B981"),
                        isCustom = obj.optBoolean("isCustom", false),
                        orderIndex = obj.optInt("orderIndex", i)
                    )
                )
            }

            val transactionsList = mutableListOf<TransactionItem>()
            val txArray = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until txArray.length()) {
                val obj = txArray.getJSONObject(i)
                val type = try {
                    TransactionType.valueOf(obj.getString("type"))
                } catch (e: Exception) {
                    TransactionType.EXPENSE
                }
                val fromId = if (obj.isNull("fromAccountId")) null else obj.optLong("fromAccountId")
                val toId = if (obj.isNull("toAccountId")) null else obj.optLong("toAccountId")

                transactionsList.add(
                    TransactionItem(
                        id = obj.optLong("id", 0L),
                        type = type,
                        amountPoisha = obj.getLong("amountPoisha"),
                        feePoisha = obj.optLong("feePoisha", 0L),
                        fromAccountId = fromId,
                        toAccountId = toId,
                        category = obj.getString("category"),
                        subcategory = obj.optString("subcategory", "").ifBlank { null },
                        description = obj.optString("description", ""),
                        merchantOrRecipient = obj.optString("merchantOrRecipient", ""),
                        date = obj.optLong("date", System.currentTimeMillis())
                    )
                )
            }

            FullBackupData(accountsList, categoriesList, transactionsList)
        } catch (e: Exception) {
            null
        }
    }

    fun parseAndValidateCsv(
        csvContent: String,
        accountsByName: Map<String, Account>,
        existingTransactions: List<TransactionItem>
    ): List<ParsedCsvRow> {
        val lines = csvContent.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val results = mutableListOf<ParsedCsvRow>()
        val startIdx = if (lines.first().contains("Date", ignoreCase = true) && lines.first().contains("Amount", ignoreCase = true)) 1 else 0

        for (i in startIdx until lines.size) {
            val line = lines[i]
            val tokens = parseCsvLine(line)
            if (tokens.size < 6) {
                results.add(
                    ParsedCsvRow(
                        rowNumber = i + 1,
                        dateMillis = 0L,
                        type = TransactionType.EXPENSE,
                        category = "",
                        subcategory = null,
                        accountName = "",
                        destinationAccountName = "",
                        amountPoisha = 0L,
                        feePoisha = 0L,
                        recipientOrSource = "",
                        description = "",
                        error = "Malformed row: expected at least 6 columns"
                    )
                )
                continue
            }

            val dateStr = tokens.getOrNull(0) ?: ""
            val typeStr = tokens.getOrNull(1)?.uppercase() ?: "EXPENSE"
            val category = tokens.getOrNull(2) ?: "Miscellaneous"
            val subcategory = tokens.getOrNull(3)?.ifBlank { null }
            val accountName = tokens.getOrNull(4) ?: ""
            val destAccountName = tokens.getOrNull(5) ?: ""
            val amountStr = tokens.getOrNull(6) ?: "0"
            val feeStr = tokens.getOrNull(7) ?: "0"
            val recipient = tokens.getOrNull(8) ?: ""
            val description = tokens.getOrNull(9) ?: ""

            val dateMillis = DateUtils.parseStandardDate(dateStr) ?: System.currentTimeMillis()
            val type = try {
                TransactionType.valueOf(typeStr)
            } catch (e: Exception) {
                TransactionType.EXPENSE
            }

            val amountPoisha = CurrencyFormatter.parseTakaToPoisha(amountStr)
            val feePoisha = CurrencyFormatter.parseTakaToPoisha(feeStr)

            var validationError: String? = null
            if (amountPoisha <= 0) {
                validationError = "Invalid amount: must be greater than 0"
            } else if (type == TransactionType.TRANSFER && (accountName.isBlank() || destAccountName.isBlank())) {
                validationError = "Transfer requires both source and destination accounts"
            } else if (type != TransactionType.TRANSFER && accountName.isBlank()) {
                validationError = "Account name is required"
            }

            // Duplicate detection heuristic
            val isDuplicate = existingTransactions.any { existing ->
                existing.amountPoisha == amountPoisha &&
                        existing.type == type &&
                        Math.abs(existing.date - dateMillis) < 86_400_000L &&
                        existing.category.equals(category, ignoreCase = true)
            }

            results.add(
                ParsedCsvRow(
                    rowNumber = i + 1,
                    dateMillis = dateMillis,
                    type = type,
                    category = category,
                    subcategory = subcategory,
                    accountName = accountName,
                    destinationAccountName = destAccountName,
                    amountPoisha = amountPoisha,
                    feePoisha = feePoisha,
                    recipientOrSource = recipient,
                    description = description,
                    isDuplicate = isDuplicate,
                    error = validationError
                )
            )
        }
        return results
    }

    private fun parseCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '\"') {
                    sb.append('\"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == ',' && !inQuotes) {
                tokens.add(sb.toString().trim())
                sb.clear()
            } else {
                sb.append(c)
            }
            i++
        }
        tokens.add(sb.toString().trim())
        return tokens
    }
}
