package com.example.util

import android.util.Log
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.CategoryItem
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

object GeminiVoiceAnalyzer {
    private const val TAG = "GeminiVoiceAnalyzer"

    private val model by lazy {
        try {
            val config = generationConfig {
                responseMimeType = "application/json"
            }
            Firebase.ai.generativeModel(
                modelName = "gemini-3.8-flash",
                generationConfig = config
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Firebase.ai generativeModel", e)
            null
        }
    }

    /**
     * Analyzes voice input using Gemini 3.8 Flash with full phonetic tolerance.
     * Maps misspellings ("bikas", "vikas" -> bKash, "nagot" -> Nagad, etc.) and
     * powers all app tasks by voice (Ledger, Balance, Statement, Debt, Budget, Navigation, Undo).
     */
    suspend fun analyze(
        input: String,
        accounts: List<Account>,
        categories: List<CategoryItem>,
        accountBalances: Map<Long, Long> = emptyMap(),
        recentTransactions: List<TransactionItem> = emptyList()
    ): VoiceCommandResult {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            return VoiceCommandResult.Error("Voice command is empty.")
        }

        // Try Gemini 3.8 Flash analysis first
        try {
            val generativeModel = model
            if (generativeModel != null) {
                val accountsSummary = accounts.joinToString(", ") {
                    val balTaka = (accountBalances[it.id] ?: it.initialBalancePoisha) / 100
                    "ID:${it.id} Name:'${it.name}' Type:${it.type} Balance:৳$balTaka"
                }
                val categoriesSummary = categories.take(30).joinToString(", ") { "'${it.name}' (${it.kind.name})" }

                val prompt = """
                    You are an intelligent voice AI engine for a financial ledger app in Bangladesh named 'Khorcha'.
                    User spoken voice input (transcription may contain phonetic typos, accents, or Banglish words):
                    "$trimmed"

                    USER'S AVAILABLE ACCOUNTS: [$accountsSummary]
                    USER'S AVAILABLE CATEGORIES: [$categoriesSummary]

                    CRITICAL PHONETIC & STT ERROR CORRECTION RULES:
                    - "bikas", "vikas", "bikash", "bekash", "b kash", "vikash", "bikashe" ALWAYS means 'bKash' account. NEVER deduct from Cash when bikas/vikas is spoken!
                    - "nogod", "nagot", "nogot", "nokod", "nogode" ALWAYS means 'Nagad' account.
                    - "roket", "rocat", "dutch bangla" ALWAYS means 'Rocket' account.
                    - "kesh", "cash", "hathe", "pocket" means 'Cash' account.
                    - "benk", "bank", "city", "brac", "ebl", "islami" means user's Bank account.
                    - "taka", "tk", "takar" means BDT currency.
                    - "dim" = egg, "cha" = tea, "bazaar" = groceries, "rickshaw" / "cng" = transport.

                    CAPABILITIES (Support every task in the app):
                    1. "ADD_TRANSACTION": Adding expenses, income, transfers (auto-saved to ledger).
                       - Expense example: "cash 50tk food egg", "vikas 200 rickshaw", "bikas 500 grocery", "100tk cash tea"
                         Structure: account -> tk -> category -> note. Default category to 'Other' if unknown, note to 'Random Expense' if missing.
                       - Income example: "income 30000 bank salary november", "paisi 5000 freelance bkash", "income 2500 cash"
                       - Transfer example: "transfer 500 from bank to bkash", "transfer 1000 cash to nagad"
                    2. "CHECK_BALANCE": Inquiring balances.
                       - Examples: "how much money do i have", "check balance", "what is my bkash balance", "vikas balance koto", "cash balance"
                    3. "STATEMENT": Requesting PDF statement/report.
                       - Examples: "gimme statement of full october month", "gimme only cash account statement for october 2nd to october 15", "pdf report of bkash"
                    4. "RECORD_DEBT": Lending or borrowing money from someone.
                       - Examples: "Rahim owes me 500 taka", "dhar dilam Karim ke 1000", "borrowed 2000 from friend"
                    5. "CREATE_ACCOUNT": Adding a new account.
                       - Examples: "create account Islami Bank with 5000 balance", "add nagad account"
                    6. "SET_BUDGET": Setting budget.
                       - Examples: "set food budget to 5000", "monthly budget 20000"
                    7. "QUERY_SPENDING": Inquiring spending analytics.
                       - Examples: "how much did i spend on food this month", "total expense today"
                    8. "NAVIGATE": Switching screens.
                       - Examples: "open statistics", "go to statements", "show transactions", "settings"
                    9. "UNDO": Reverting last action.
                       - Examples: "undo last transaction", "delete last entry", "cancel previous expense"

                    Return ONLY a JSON object in this exact schema:
                    {
                      "action": "ADD_TRANSACTION" | "CHECK_BALANCE" | "STATEMENT" | "RECORD_DEBT" | "CREATE_ACCOUNT" | "SET_BUDGET" | "QUERY_SPENDING" | "NAVIGATE" | "UNDO",
                      "type": "EXPENSE" | "INCOME" | "TRANSFER",
                      "amountPoisha": integer (1 Taka = 100 poisha. E.g. 50 Tk = 5000),
                      "accountId": integer (Target account ID from user's accounts list. If 'bikas' or 'vikas' was spoken, select the bKash account ID!),
                      "accountName": string,
                      "targetAccountId": integer or null (for transfer destination),
                      "targetAccountName": string or null,
                      "category": string,
                      "note": string,
                      "statementPeriodLabel": string or null,
                      "personName": string or null,
                      "isLend": boolean or null (true = lent/owes me, false = borrowed),
                      "destination": "HOME" | "TRANSACTIONS" | "STATISTICS" | "STATEMENTS" | "SETTINGS" or null,
                      "feedbackSummary": string (Clear friendly message in English)
                    }
                """.trimIndent()

                val response = withTimeout(15_000L) {
                    generativeModel.generateContent(prompt)
                }

                val rawJson = response.text
                if (!rawJson.isNullOrBlank()) {
                    val parsed = parseGeminiJson(rawJson, accounts, categories, accountBalances, recentTransactions)
                    if (parsed != null) {
                        Log.d(TAG, "Gemini parsed voice command successfully: $parsed")
                        return parsed
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gemini voice analysis failed or timed out (${e.message}). Falling back to local parser.")
        }

        // 100% deterministic local fallback ensures offline and instant reliability
        return VoiceCommandParser.parse(input, accounts, categories, accountBalances, recentTransactions)
    }

    private fun parseGeminiJson(
        jsonString: String,
        accounts: List<Account>,
        categories: List<CategoryItem>,
        accountBalances: Map<Long, Long>,
        recentTransactions: List<TransactionItem>
    ): VoiceCommandResult? {
        return try {
            val cleanJson = jsonString.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val json = JSONObject(cleanJson)

            val action = json.optString("action", "ADD_TRANSACTION").uppercase(Locale.ROOT)

            when (action) {
                "UNDO" -> {
                    val feedback = json.optString("feedbackSummary", "Undoing last transaction...")
                    VoiceCommandResult.UndoLastTransaction(feedback)
                }
                "NAVIGATE" -> {
                    val destStr = json.optString("destination", "HOME").uppercase(Locale.ROOT)
                    val dest = when (destStr) {
                        "STATISTICS" -> VoiceNavDestination.STATISTICS
                        "STATEMENTS" -> VoiceNavDestination.STATEMENTS
                        "TRANSACTIONS" -> VoiceNavDestination.TRANSACTIONS
                        "SETTINGS" -> VoiceNavDestination.SETTINGS
                        else -> VoiceNavDestination.HOME
                    }
                    val feedback = json.optString("feedbackSummary", "Navigating to ${dest.name.lowercase()}...")
                    VoiceCommandResult.Navigate(dest, feedback)
                }
                "CHECK_BALANCE" -> {
                    val accId = json.optLong("accountId", -1L)
                    val matchedAcc = accounts.firstOrNull { it.id == accId }
                    val breakdowns = accounts.map { acc ->
                        val bal = accountBalances[acc.id] ?: acc.initialBalancePoisha
                        acc.name to bal
                    }
                    val totalBal = breakdowns.sumOf { it.second }
                    val totalTaka = totalBal / 100

                    if (matchedAcc != null) {
                        val accBal = accountBalances[matchedAcc.id] ?: matchedAcc.initialBalancePoisha
                        val accTaka = accBal / 100
                        val feedback = json.optString("feedbackSummary").ifBlank {
                            "${matchedAcc.name} balance: ৳$accTaka (Total: ৳$totalTaka)"
                        }
                        VoiceCommandResult.CheckBalance(
                            targetAccountName = matchedAcc.name,
                            specificBalancePoisha = accBal,
                            totalBalancePoisha = totalBal,
                            accountBreakdowns = breakdowns,
                            feedbackSummary = feedback
                        )
                    } else {
                        val feedback = json.optString("feedbackSummary").ifBlank {
                            "Total balance: ৳$totalTaka across ${accounts.size} accounts"
                        }
                        VoiceCommandResult.CheckBalance(
                            targetAccountName = null,
                            specificBalancePoisha = null,
                            totalBalancePoisha = totalBal,
                            accountBreakdowns = breakdowns,
                            feedbackSummary = feedback
                        )
                    }
                }
                "STATEMENT" -> {
                    val periodLabel = json.optString("statementPeriodLabel", "Full Month")
                    val accId = json.optLong("accountId", -1L)
                    val matchedAcc = accounts.firstOrNull { it.id == accId }
                    // Use parser statement helper to set accurate dates
                    val parsedStmt = VoiceCommandParser.parse(periodLabel, accounts, categories)
                    if (parsedStmt is VoiceCommandResult.GenerateStatement) {
                        parsedStmt.copy(
                            accountId = matchedAcc?.id ?: parsedStmt.accountId,
                            accountName = matchedAcc?.name ?: parsedStmt.accountName,
                            feedbackSummary = json.optString("feedbackSummary", parsedStmt.feedbackSummary)
                        )
                    } else {
                        parsedStmt
                    }
                }
                "RECORD_DEBT" -> {
                    val amountPoisha = json.optLong("amountPoisha", 0L)
                    val isLend = json.optBoolean("isLend", true)
                    val person = json.optString("personName", "Friend")
                    val accId = json.optLong("accountId", -1L)
                    val matchedAcc = accounts.firstOrNull { it.id == accId } ?: accounts.firstOrNull()
                    val accIdFinal = matchedAcc?.id ?: 1L
                    val accNameFinal = matchedAcc?.name ?: "Cash"
                    val amountTaka = amountPoisha / 100
                    val feedback = json.optString("feedbackSummary").ifBlank {
                        if (isLend) "Recorded: $person owes you ৳$amountTaka" else "Recorded: You borrowed ৳$amountTaka from $person"
                    }
                    VoiceCommandResult.RecordDebt(
                        personName = person,
                        amountPoisha = amountPoisha,
                        isLend = isLend,
                        note = json.optString("note", "Voice debt record"),
                        accountId = accIdFinal,
                        accountName = accNameFinal,
                        feedbackSummary = feedback
                    )
                }
                "CREATE_ACCOUNT" -> {
                    val name = json.optString("accountName", "New Account")
                    val amountPoisha = json.optLong("amountPoisha", 0L)
                    val type = when {
                        name.contains("bkash", true) -> AccountType.BKASH
                        name.contains("nagad", true) -> AccountType.NAGAD
                        name.contains("rocket", true) -> AccountType.ROCKET
                        name.contains("cash", true) -> AccountType.CASH
                        else -> AccountType.BANK
                    }
                    val feedback = json.optString("feedbackSummary", "Created account '$name'")
                    VoiceCommandResult.CreateAccount(
                        name = name,
                        type = type,
                        initialBalancePoisha = amountPoisha,
                        feedbackSummary = feedback
                    )
                }
                "SET_BUDGET" -> {
                    val amountPoisha = json.optLong("amountPoisha", 0L)
                    val cat = json.optString("category").takeIf { it.isNotBlank() }
                    val feedback = json.optString("feedbackSummary", "Budget updated to ৳${amountPoisha / 100}")
                    VoiceCommandResult.SetBudget(
                        categoryName = cat,
                        monthlyBudgetPoisha = amountPoisha,
                        feedbackSummary = feedback
                    )
                }
                "QUERY_SPENDING" -> {
                    val cat = json.optString("category", "All Expenses")
                    val period = json.optString("statementPeriodLabel", "This Month")
                    VoiceCommandParser.parse("how much did i spend on $cat $period", accounts, categories, accountBalances, recentTransactions)
                }
                else -> {
                    // Default: ADD_TRANSACTION
                    val typeStr = json.optString("type", "EXPENSE").uppercase(Locale.ROOT)
                    val type = when (typeStr) {
                        "INCOME" -> TransactionType.INCOME
                        "TRANSFER" -> TransactionType.TRANSFER
                        else -> TransactionType.EXPENSE
                    }

                    val amountPoisha = json.optLong("amountPoisha", 0L)
                    if (amountPoisha <= 0) return null

                    var accountId = json.optLong("accountId", -1L)
                    var matchedAccount = accounts.firstOrNull { it.id == accountId }
                    if (matchedAccount == null) {
                        val accName = json.optString("accountName", "")
                        matchedAccount = accounts.firstOrNull { it.name.equals(accName, ignoreCase = true) }
                            ?: VoiceCommandParser.findAccountInTokens(accName, accounts)
                            ?: accounts.firstOrNull { it.name.contains("cash", ignoreCase = true) }
                            ?: accounts.firstOrNull()
                    }
                    if (matchedAccount == null) return null

                    var targetAccountId: Long? = null
                    var targetAccountName: String? = null
                    if (type == TransactionType.TRANSFER) {
                        val targetId = json.optLong("targetAccountId", -1L)
                        val matchedTarget = accounts.firstOrNull { it.id == targetId }
                            ?: accounts.firstOrNull { it.id != matchedAccount?.id }
                        targetAccountId = matchedTarget?.id
                        targetAccountName = matchedTarget?.name
                    }

                    val category = json.optString("category", "").ifBlank {
                        if (type == TransactionType.INCOME) "Salary" else "Other"
                    }
                    val note = json.optString("note", "").ifBlank {
                        if (type == TransactionType.EXPENSE) "Random Expense" else "Voice Entry"
                    }

                    val amountTaka = amountPoisha / 100
                    val feedback = json.optString("feedbackSummary").ifBlank {
                        when (type) {
                            TransactionType.EXPENSE -> "Added ৳$amountTaka Expense from ${matchedAccount.name} under $category ($note)"
                            TransactionType.INCOME -> "Added ৳$amountTaka Income to ${matchedAccount.name} ($category)"
                            TransactionType.TRANSFER -> "Transfer ৳$amountTaka from ${matchedAccount.name} to ${targetAccountName ?: "Account"}"
                        }
                    }

                    VoiceCommandResult.AddTransaction(
                        type = type,
                        amountPoisha = amountPoisha,
                        accountId = matchedAccount.id,
                        accountName = matchedAccount.name,
                        targetAccountId = targetAccountId,
                        targetAccountName = targetAccountName,
                        category = category,
                        note = note,
                        feedbackSummary = feedback
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing Gemini JSON response", e)
            null
        }
    }
}
