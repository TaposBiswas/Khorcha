package com.example.util

import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import java.util.Calendar
import java.util.Locale

enum class VoiceNavDestination {
    HOME,
    TRANSACTIONS,
    STATISTICS,
    STATEMENTS,
    SETTINGS
}

sealed class VoiceCommandResult {
    data class AddTransaction(
        val type: TransactionType,
        val amountPoisha: Long,
        val accountId: Long,
        val accountName: String,
        val targetAccountId: Long? = null,
        val targetAccountName: String? = null,
        val category: String,
        val note: String,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class GenerateStatement(
        val periodLabel: String,
        val startMillis: Long,
        val endMillis: Long,
        val accountId: Long? = null,
        val accountName: String? = null,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class CheckBalance(
        val targetAccountName: String? = null,
        val specificBalancePoisha: Long? = null,
        val totalBalancePoisha: Long,
        val accountBreakdowns: List<Pair<String, Long>>,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class QuerySpending(
        val queryTopic: String,
        val periodLabel: String,
        val totalSpentPoisha: Long,
        val count: Int,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class RecordDebt(
        val personName: String,
        val amountPoisha: Long,
        val isLend: Boolean, // true = lent (they owe me), false = borrowed (I owe them)
        val note: String,
        val accountId: Long,
        val accountName: String,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class CreateAccount(
        val name: String,
        val type: String,
        val initialBalancePoisha: Long,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class SetBudget(
        val categoryName: String?,
        val monthlyBudgetPoisha: Long,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class Navigate(
        val destination: VoiceNavDestination,
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class UndoLastTransaction(
        val feedbackSummary: String
    ) : VoiceCommandResult()

    data class Error(val message: String) : VoiceCommandResult()
}

object VoiceCommandParser {

    // Comprehensive phonetic alias map for Bangladeshi accounts and banks
    private val BKASH_ALIASES = listOf(
        "bkash", "bikas", "vikas", "bikash", "bekash", "b-kash", "b kash",
        "vikash", "vekash", "bikash e", "vikas e", "bikashe", "vikase",
        "bikash theke", "vikas theke", "bkash theke", "bikash er", "b kash e"
    )

    private val NAGAD_ALIASES = listOf(
        "nagad", "nogod", "nagot", "nogot", "nokod", "nagad e", "nogode",
        "nogod theke", "nagad theke", "nogot e", "nagot theke"
    )

    private val ROCKET_ALIASES = listOf(
        "rocket", "roket", "rocat", "rocket e", "roket e", "dutch bangla", "dbbl rocket"
    )

    private val CASH_ALIASES = listOf(
        "cash", "kesh", "cash e", "hathe", "pocket", "wallet", "hater taka", "cashe"
    )

    private val BANK_ALIASES = listOf(
        "bank", "benk", "bank e", "benke", "city bank", "ebl", "brac", "islami bank",
        "sonali bank", "bank account", "account 1", "account 2"
    )

    /**
     * Parses spoken or typed voice input commands into structured actions.
     */
    fun parse(
        rawInput: String,
        accounts: List<Account>,
        categories: List<CategoryItem>,
        accountBalances: Map<Long, Long> = emptyMap(),
        recentTransactions: List<TransactionItem> = emptyList()
    ): VoiceCommandResult {
        val input = rawInput.trim()
        if (input.isBlank()) {
            return VoiceCommandResult.Error("Voice command is empty. Please speak or type your command.")
        }

        val lower = input.lowercase(Locale.ROOT)

        // 1. Undo Command
        if (isUndoCommand(lower)) {
            return VoiceCommandResult.UndoLastTransaction("Undoing the last voice transaction...")
        }

        // 2. Navigation Command
        val navMatch = matchNavigation(lower)
        if (navMatch != null) {
            return navMatch
        }

        // 3. Balance Inquiry Command
        if (isBalanceInquiry(lower)) {
            return parseBalanceInquiry(lower, accounts, accountBalances)
        }

        // 4. Statement / PDF Report Request
        if (isStatementCommand(lower)) {
            return parseStatementCommand(lower, accounts)
        }

        // 5. Debt / Loan Recording
        if (isDebtCommand(lower)) {
            return parseDebtCommand(input, accounts)
        }

        // 6. Spending Query Command
        if (isSpendingQuery(lower)) {
            return parseSpendingQuery(lower, recentTransactions, categories)
        }

        // 7. Budget Setting Command
        if (isBudgetCommand(lower)) {
            return parseBudgetCommand(input)
        }

        // 8. Create Account Command
        if (isCreateAccountCommand(lower)) {
            return parseCreateAccountCommand(input)
        }

        // 9. Transfer Command
        if (lower.startsWith("transfer") || lower.contains("transfer") || lower.contains("pathalam")) {
            return parseTransferCommand(input, accounts)
        }

        // 10. Income Command
        if (isIncomeCommand(lower)) {
            return parseIncomeCommand(input, accounts, categories)
        }

        // 11. Expense Command (Default ledger structure: account -> tk -> category -> note)
        return parseExpenseCommand(input, accounts, categories)
    }

    private fun isUndoCommand(lower: String): Boolean {
        return lower.contains("undo") ||
                lower.contains("delete last") ||
                lower.contains("cancel last") ||
                lower.contains("remove last") ||
                lower.contains("revert") ||
                lower.contains("vul hoise") ||
                lower.contains("bhul hoise") ||
                lower.contains("last transaction cancel")
    }

    private fun matchNavigation(lower: String): VoiceCommandResult.Navigate? {
        if (lower.contains("open stat") || lower.contains("show stat") || lower.contains("analytics") || lower.contains("go to stat")) {
            return VoiceCommandResult.Navigate(VoiceNavDestination.STATISTICS, "Opening Statistics & Analytics...")
        }
        if (lower.contains("open statement") || lower.contains("show statement") || lower.contains("go to statement") || lower.contains("report screen")) {
            return VoiceCommandResult.Navigate(VoiceNavDestination.STATEMENTS, "Opening Statements...")
        }
        if (lower.contains("open transaction") || lower.contains("show transaction") || lower.contains("history") || lower.contains("ledger list")) {
            return VoiceCommandResult.Navigate(VoiceNavDestination.TRANSACTIONS, "Opening Transaction Ledger...")
        }
        if (lower.contains("open setting") || lower.contains("go to setting") || lower.contains("show setting") || lower.contains("options")) {
            return VoiceCommandResult.Navigate(VoiceNavDestination.SETTINGS, "Opening App Settings...")
        }
        if (lower.contains("go home") || lower.contains("open home") || lower.contains("show dashboard") || lower.contains("main screen")) {
            return VoiceCommandResult.Navigate(VoiceNavDestination.HOME, "Navigating to Home Dashboard...")
        }
        return null
    }

    private fun isBalanceInquiry(lower: String): Boolean {
        return lower.contains("balance") ||
                lower.contains("koto taka") ||
                lower.contains("koto ase") ||
                lower.contains("koto ache") ||
                lower.contains("how much money") ||
                lower.contains("total money") ||
                lower.contains("my money")
    }

    private fun parseBalanceInquiry(
        lower: String,
        accounts: List<Account>,
        accountBalances: Map<Long, Long>
    ): VoiceCommandResult {
        val matchedAccount = findAccountInTokens(lower, accounts)
        val breakdowns = accounts.map { acc ->
            val bal = accountBalances[acc.id] ?: acc.initialBalancePoisha
            acc.name to bal
        }
        val totalBal = breakdowns.sumOf { it.second }
        val totalTaka = totalBal / 100

        if (matchedAccount != null) {
            val accBal = accountBalances[matchedAccount.id] ?: matchedAccount.initialBalancePoisha
            val accTaka = accBal / 100
            val summary = "${matchedAccount.name} balance: ৳$accTaka (Total: ৳$totalTaka)"
            return VoiceCommandResult.CheckBalance(
                targetAccountName = matchedAccount.name,
                specificBalancePoisha = accBal,
                totalBalancePoisha = totalBal,
                accountBreakdowns = breakdowns,
                feedbackSummary = summary
            )
        }

        val breakdownText = breakdowns.joinToString(" • ") { "${it.first}: ৳${it.second / 100}" }
        val summary = "Total Balance: ৳$totalTaka ($breakdownText)"

        return VoiceCommandResult.CheckBalance(
            targetAccountName = null,
            specificBalancePoisha = null,
            totalBalancePoisha = totalBal,
            accountBreakdowns = breakdowns,
            feedbackSummary = summary
        )
    }

    private fun isStatementCommand(lower: String): Boolean {
        return lower.contains("statement") ||
                lower.contains("report") ||
                lower.contains("pdf") ||
                (lower.contains("gimme") && (lower.contains("month") || lower.contains("statement")))
    }

    private fun parseStatementCommand(
        lower: String,
        accounts: List<Account>
    ): VoiceCommandResult {
        val matchedAccount = findAccountInTokens(lower, accounts)

        var startMillis = 0L
        var endMillis = Long.MAX_VALUE
        var periodLabel = "Custom Statement"

        val months = listOf(
            "january" to Calendar.JANUARY, "february" to Calendar.FEBRUARY,
            "march" to Calendar.MARCH, "april" to Calendar.APRIL,
            "may" to Calendar.MAY, "june" to Calendar.JUNE,
            "july" to Calendar.JULY, "august" to Calendar.AUGUST,
            "september" to Calendar.SEPTEMBER, "october" to Calendar.OCTOBER,
            "november" to Calendar.NOVEMBER, "december" to Calendar.DECEMBER
        )

        val matchedMonth = months.firstOrNull { lower.contains(it.first) }
        val rangeRegex = Regex("""(\d{1,2})(?:st|nd|rd|th)?\s*(?:to|-|until)\s*(?:[a-zA-Z]+\s*)?(\d{1,2})(?:st|nd|rd|th)?""")
        val rangeMatch = rangeRegex.find(lower)

        if (matchedMonth != null) {
            val monthIdx = matchedMonth.second
            val monthNameCapitalized = matchedMonth.first.replaceFirstChar { it.uppercase() }

            if (rangeMatch != null) {
                val startDay = rangeMatch.groupValues[1].toIntOrNull() ?: 1
                val endDay = rangeMatch.groupValues[2].toIntOrNull() ?: 28

                val startCal = Calendar.getInstance().apply {
                    set(Calendar.MONTH, monthIdx)
                    set(Calendar.DAY_OF_MONTH, startDay.coerceIn(1, 31))
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val endCal = Calendar.getInstance().apply {
                    set(Calendar.MONTH, monthIdx)
                    set(Calendar.DAY_OF_MONTH, endDay.coerceIn(1, 31))
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                startMillis = startCal.timeInMillis
                endMillis = endCal.timeInMillis
                periodLabel = "$monthNameCapitalized $startDay - $monthNameCapitalized $endDay"
            } else {
                val startCal = Calendar.getInstance().apply {
                    set(Calendar.MONTH, monthIdx)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val maxDay = startCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val endCal = Calendar.getInstance().apply {
                    set(Calendar.MONTH, monthIdx)
                    set(Calendar.DAY_OF_MONTH, maxDay)
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                startMillis = startCal.timeInMillis
                endMillis = endCal.timeInMillis
                periodLabel = "Full $monthNameCapitalized ${startCal.get(Calendar.YEAR)}"
            }
        } else if (lower.contains("this month")) {
            val range = DateUtils.getDateRange(TimePeriod.THIS_MONTH)
            startMillis = range.startMillis
            endMillis = range.endMillis
            periodLabel = "This Month"
        } else if (lower.contains("last month")) {
            val range = DateUtils.getDateRange(TimePeriod.LAST_MONTH)
            startMillis = range.startMillis
            endMillis = range.endMillis
            periodLabel = "Last Month"
        } else if (lower.contains("today")) {
            val range = DateUtils.getDateRange(TimePeriod.TODAY)
            startMillis = range.startMillis
            endMillis = range.endMillis
            periodLabel = "Today"
        } else {
            val range = DateUtils.getDateRange(TimePeriod.THIS_MONTH)
            startMillis = range.startMillis
            endMillis = range.endMillis
            periodLabel = "Current Period"
        }

        val accountDesc = matchedAccount?.name ?: "All Accounts"
        val summary = "Ready: PDF Statement for $accountDesc ($periodLabel)"

        return VoiceCommandResult.GenerateStatement(
            periodLabel = periodLabel,
            startMillis = startMillis,
            endMillis = endMillis,
            accountId = matchedAccount?.id,
            accountName = matchedAccount?.name,
            feedbackSummary = summary
        )
    }

    private fun isDebtCommand(lower: String): Boolean {
        return lower.contains("owes") ||
                lower.contains("dhar dilam") ||
                lower.contains("dhar nilam") ||
                lower.contains("borrow") ||
                lower.contains("lend") ||
                lower.contains("karz") ||
                lower.contains("paona") ||
                lower.contains("dena")
    }

    private fun parseDebtCommand(
        input: String,
        accounts: List<Account>
    ): VoiceCommandResult {
        val amountPoisha = extractAmountPoisha(input)
            ?: return VoiceCommandResult.Error("Could not find amount in debt command: \"$input\"")

        val lower = input.lowercase(Locale.ROOT)
        val isLend = lower.contains("owes") || lower.contains("dhar dilam") || lower.contains("lend")

        // Extract person name
        val words = input.split(" ")
        var person = "Friend"
        for (i in words.indices) {
            val w = words[i].lowercase(Locale.ROOT)
            if (w == "owes" && i > 0) {
                person = words[i - 1].replaceFirstChar { it.uppercase() }
                break
            } else if ((w == "dilam" || w == "nilam") && i > 1) {
                person = words[i - 1].replace("ke", "").replaceFirstChar { it.uppercase() }
                break
            } else if (w == "to" || w == "from") {
                if (i + 1 < words.size) {
                    person = words[i + 1].replaceFirstChar { it.uppercase() }
                    break
                }
            }
        }

        val matchedAccount = findAccountInTokens(input, accounts) ?: accounts.firstOrNull()
        val accId = matchedAccount?.id ?: 1L
        val accName = matchedAccount?.name ?: "Cash"

        val amountTaka = amountPoisha / 100
        val summary = if (isLend) {
            "Recorded Debt: $person owes you ৳$amountTaka"
        } else {
            "Recorded Debt: You borrowed ৳$amountTaka from $person"
        }

        return VoiceCommandResult.RecordDebt(
            personName = person,
            amountPoisha = amountPoisha,
            isLend = isLend,
            note = input,
            accountId = accId,
            accountName = accName,
            feedbackSummary = summary
        )
    }

    private fun isSpendingQuery(lower: String): Boolean {
        return (lower.contains("how much") && (lower.contains("spent") || lower.contains("spend"))) ||
                lower.contains("total expense") ||
                lower.contains("koto khoroch")
    }

    private fun parseSpendingQuery(
        lower: String,
        transactions: List<TransactionItem>,
        categories: List<CategoryItem>
    ): VoiceCommandResult {
        val matchedCat = findCategoryInTokens(lower, categories)
        val matchedPeriod = if (lower.contains("today")) {
            DateUtils.getDateRange(TimePeriod.TODAY) to "Today"
        } else if (lower.contains("last month")) {
            DateUtils.getDateRange(TimePeriod.LAST_MONTH) to "Last Month"
        } else {
            DateUtils.getDateRange(TimePeriod.THIS_MONTH) to "This Month"
        }

        val expenses = transactions.filter {
            it.type == TransactionType.EXPENSE &&
                    it.date in matchedPeriod.first.startMillis..matchedPeriod.first.endMillis &&
                    (matchedCat == null || it.category.equals(matchedCat, ignoreCase = true))
        }

        val totalPoisha = expenses.sumOf { it.amountPoisha }
        val totalTaka = totalPoisha / 100
        val topic = matchedCat ?: "All Expenses"
        val summary = "Spent on $topic (${matchedPeriod.second}): ৳$totalTaka across ${expenses.size} transactions"

        return VoiceCommandResult.QuerySpending(
            queryTopic = topic,
            periodLabel = matchedPeriod.second,
            totalSpentPoisha = totalPoisha,
            count = expenses.size,
            feedbackSummary = summary
        )
    }

    private fun isBudgetCommand(lower: String): Boolean {
        return lower.contains("budget") || lower.contains("limit")
    }

    private fun parseBudgetCommand(input: String): VoiceCommandResult {
        val amountPoisha = extractAmountPoisha(input)
            ?: return VoiceCommandResult.Error("Could not find budget amount in: \"$input\"")
        val amountTaka = amountPoisha / 100
        val summary = "Updated monthly budget to ৳$amountTaka"
        return VoiceCommandResult.SetBudget(
            categoryName = null,
            monthlyBudgetPoisha = amountPoisha,
            feedbackSummary = summary
        )
    }

    private fun isCreateAccountCommand(lower: String): Boolean {
        return lower.contains("create account") ||
                lower.contains("add account") ||
                lower.contains("new account") ||
                lower.contains("notun account")
    }

    private fun parseCreateAccountCommand(input: String): VoiceCommandResult {
        val amountPoisha = extractAmountPoisha(input) ?: 0L
        val lower = input.lowercase(Locale.ROOT)
        val type = when {
            BKASH_ALIASES.any { lower.contains(it) } -> AccountType.BKASH
            NAGAD_ALIASES.any { lower.contains(it) } -> AccountType.NAGAD
            ROCKET_ALIASES.any { lower.contains(it) } -> AccountType.ROCKET
            CASH_ALIASES.any { lower.contains(it) } -> AccountType.CASH
            else -> AccountType.BANK
        }

        var name = when (type) {
            AccountType.BKASH -> "bKash"
            AccountType.NAGAD -> "Nagad"
            AccountType.ROCKET -> "Rocket"
            AccountType.CASH -> "Cash"
            AccountType.BANK -> "Bank Account"
            else -> "New Account"
        }

        if (lower.contains("islami")) name = "Islami Bank"
        else if (lower.contains("city")) name = "City Bank"
        else if (lower.contains("brac")) name = "BRAC Bank"
        else if (lower.contains("ebl")) name = "EBL Bank"
        else if (lower.contains("sonali")) name = "Sonali Bank"

        val initialTaka = amountPoisha / 100
        val summary = "Created account '$name' with opening balance ৳$initialTaka"

        return VoiceCommandResult.CreateAccount(
            name = name,
            type = type,
            initialBalancePoisha = amountPoisha,
            feedbackSummary = summary
        )
    }

    private fun parseTransferCommand(
        input: String,
        accounts: List<Account>
    ): VoiceCommandResult {
        val amountPoisha = extractAmountPoisha(input)
        if (amountPoisha == null || amountPoisha <= 0) {
            return VoiceCommandResult.Error("Could not find transfer amount in: \"$input\"")
        }

        var fromAccount: Account? = null
        var toAccount: Account? = null

        val lower = input.lowercase(Locale.ROOT)
        for (acc in accounts) {
            val name = acc.name.lowercase(Locale.ROOT)
            if (lower.contains("from $name") || lower.contains("$name theke")) {
                fromAccount = acc
            } else if (lower.contains("to $name") || lower.contains("$name e") || lower.contains("$name te")) {
                toAccount = acc
            }
        }

        if (fromAccount == null || toAccount == null) {
            val matchedList = accounts.filter { acc ->
                matchesAccountAlias(lower, acc)
            }
            if (matchedList.size >= 2) {
                if (fromAccount == null) fromAccount = matchedList[0]
                if (toAccount == null) toAccount = matchedList[1]
            } else if (matchedList.size == 1) {
                if (fromAccount == null) fromAccount = matchedList[0]
                toAccount = accounts.firstOrNull { it.id != fromAccount?.id }
            }
        }

        val finalFrom = fromAccount ?: accounts.firstOrNull()
        val finalTo = toAccount ?: accounts.firstOrNull { it.id != finalFrom?.id }

        if (finalFrom == null || finalTo == null) {
            return VoiceCommandResult.Error("At least 2 accounts are required to record a transfer.")
        }

        val note = cleanTokens(input, listOf("transfer", finalFrom.name, finalTo.name, "from", "to", "fee", "tk", "taka"))

        val amountTaka = amountPoisha / 100
        val summary = "Transfer ৳$amountTaka from ${finalFrom.name} to ${finalTo.name}"

        return VoiceCommandResult.AddTransaction(
            type = TransactionType.TRANSFER,
            amountPoisha = amountPoisha,
            accountId = finalFrom.id,
            accountName = finalFrom.name,
            targetAccountId = finalTo.id,
            targetAccountName = finalTo.name,
            category = "Account Transfer",
            note = note.ifBlank { "Transfer via voice" },
            feedbackSummary = summary
        )
    }

    private fun isIncomeCommand(lower: String): Boolean {
        return lower.startsWith("income") ||
                lower.contains("income") ||
                lower.startsWith("salary") ||
                lower.contains("salary") ||
                lower.contains("paisi") ||
                lower.contains("veton") ||
                lower.contains("joma")
    }

    private fun parseIncomeCommand(
        input: String,
        accounts: List<Account>,
        categories: List<CategoryItem>
    ): VoiceCommandResult {
        val amountPoisha = extractAmountPoisha(input)
        if (amountPoisha == null || amountPoisha <= 0) {
            return VoiceCommandResult.Error("Could not find income amount in: \"$input\"")
        }

        val matchedAccount = findAccountInTokens(input, accounts) ?: accounts.firstOrNull()
        if (matchedAccount == null) {
            return VoiceCommandResult.Error("No active account available to deposit income.")
        }

        val incomeCategories = categories.filter { it.kind == CategoryKind.INCOME }
        val matchedCategory = findCategoryInTokens(input, incomeCategories)
            ?: categories.firstOrNull { it.kind == CategoryKind.INCOME }?.name
            ?: "Salary"

        val note = cleanTokens(
            input,
            listOf("income", "salary", matchedAccount.name, matchedCategory, "tk", "taka", "paisi", "joma")
        ).ifBlank { "Income recorded by voice" }

        val amountTaka = amountPoisha / 100
        val summary = "Added ৳$amountTaka Income to ${matchedAccount.name} ($matchedCategory)"

        return VoiceCommandResult.AddTransaction(
            type = TransactionType.INCOME,
            amountPoisha = amountPoisha,
            accountId = matchedAccount.id,
            accountName = matchedAccount.name,
            category = matchedCategory,
            note = note,
            feedbackSummary = summary
        )
    }

    private fun parseExpenseCommand(
        input: String,
        accounts: List<Account>,
        categories: List<CategoryItem>
    ): VoiceCommandResult {
        val amountPoisha = extractAmountPoisha(input)
        if (amountPoisha == null || amountPoisha <= 0) {
            return VoiceCommandResult.Error("Could not detect expense amount (e.g. 50tk, 500) in: \"$input\"")
        }

        // 1. Account with phonetic resolution (bikas/vikas -> bKash, etc.)
        val matchedAccount = findAccountInTokens(input, accounts)
            ?: accounts.firstOrNull { it.name.equals("cash", ignoreCase = true) }
            ?: accounts.firstOrNull()

        if (matchedAccount == null) {
            return VoiceCommandResult.Error("No account found to deduct expense.")
        }

        // 2. Category
        val expenseCategories = categories.filter { it.kind == CategoryKind.EXPENSE }
        val matchedCategory = findCategoryInTokens(input, expenseCategories) ?: "Other"

        // 3. Note
        val note = cleanTokens(
            input,
            listOf(
                matchedAccount.name,
                matchedCategory,
                "category",
                "name",
                "expense",
                "tk",
                "taka",
                "as note",
                "note",
                "khoroch"
            )
        ).ifBlank { "Random Expense" }

        val amountTaka = amountPoisha / 100
        val summary = "Added ৳$amountTaka Expense from ${matchedAccount.name} under $matchedCategory ($note)"

        return VoiceCommandResult.AddTransaction(
            type = TransactionType.EXPENSE,
            amountPoisha = amountPoisha,
            accountId = matchedAccount.id,
            accountName = matchedAccount.name,
            category = matchedCategory,
            note = note,
            feedbackSummary = summary
        )
    }

    // --- Helper Functions with Phonetic Matching ---

    fun extractAmountPoisha(text: String): Long? {
        val regex = Regex("""(?i)(?:tk|taka|৳)?\s*(\d+(?:\.\d{1,2})?)\s*(?:tk|taka)?""")
        val match = regex.find(text) ?: return null
        val numStr = match.groupValues[1]
        val num = numStr.toDoubleOrNull() ?: return null
        return (num * 100).toLong()
    }

    fun findAccountInTokens(text: String, accounts: List<Account>): Account? {
        val lower = text.lowercase(Locale.ROOT)

        // 1. Check exact names
        for (acc in accounts) {
            val accName = acc.name.lowercase(Locale.ROOT)
            if (lower.contains(accName) || (acc.accountNumber.isNotBlank() && lower.contains(acc.accountNumber.lowercase(Locale.ROOT)))) {
                return acc
            }
        }

        // 2. Check phonetic aliases
        // bKash phonetic aliases ("bikas", "vikas", "bikash", "bekash", etc.)
        if (BKASH_ALIASES.any { lower.contains(it) }) {
            val bkashAcc = accounts.firstOrNull { it.type == AccountType.BKASH }
                ?: accounts.firstOrNull { it.name.contains("bkash", ignoreCase = true) }
            if (bkashAcc != null) return bkashAcc
        }

        // Nagad phonetic aliases ("nogod", "nagot", "nokod", etc.)
        if (NAGAD_ALIASES.any { lower.contains(it) }) {
            val nagadAcc = accounts.firstOrNull { it.type == AccountType.NAGAD }
                ?: accounts.firstOrNull { it.name.contains("nagad", ignoreCase = true) }
            if (nagadAcc != null) return nagadAcc
        }

        // Rocket phonetic aliases ("roket", "rocat", etc.)
        if (ROCKET_ALIASES.any { lower.contains(it) }) {
            val rocketAcc = accounts.firstOrNull { it.type == AccountType.ROCKET }
                ?: accounts.firstOrNull { it.name.contains("rocket", ignoreCase = true) }
            if (rocketAcc != null) return rocketAcc
        }

        // Cash phonetic aliases ("cash", "kesh", "hathe", "pocket", etc.)
        if (CASH_ALIASES.any { lower.contains(it) }) {
            val cashAcc = accounts.firstOrNull { it.type == AccountType.CASH }
                ?: accounts.firstOrNull { it.name.contains("cash", ignoreCase = true) }
            if (cashAcc != null) return cashAcc
        }

        // Bank phonetic aliases ("benk", "bank", etc.)
        if (BANK_ALIASES.any { lower.contains(it) }) {
            val bankAcc = accounts.firstOrNull { it.type == AccountType.BANK }
                ?: accounts.firstOrNull { it.name.contains("bank", ignoreCase = true) }
            if (bankAcc != null) return bankAcc
        }

        return null
    }

    private fun matchesAccountAlias(textLower: String, acc: Account): Boolean {
        if (textLower.contains(acc.name.lowercase(Locale.ROOT))) return true
        return when (acc.type) {
            AccountType.BKASH -> BKASH_ALIASES.any { textLower.contains(it) }
            AccountType.NAGAD -> NAGAD_ALIASES.any { textLower.contains(it) }
            AccountType.ROCKET -> ROCKET_ALIASES.any { textLower.contains(it) }
            AccountType.CASH -> CASH_ALIASES.any { textLower.contains(it) }
            AccountType.BANK -> BANK_ALIASES.any { textLower.contains(it) }
            else -> false
        }
    }

    private fun findCategoryInTokens(text: String, categories: List<CategoryItem>): String? {
        val lower = text.lowercase(Locale.ROOT)
        for (cat in categories) {
            val catName = cat.name.lowercase(Locale.ROOT)
            if (lower.contains(catName)) {
                return cat.name
            }
            for (sub in cat.getSubcategories()) {
                if (lower.contains(sub.lowercase(Locale.ROOT))) {
                    return cat.name
                }
            }
        }

        if (lower.contains("food") || lower.contains("grocer") || lower.contains("egg") || lower.contains("dim") || lower.contains("lunch") || lower.contains("dinner") || lower.contains("bazaar") || lower.contains("cha")) {
            return categories.firstOrNull { it.name.contains("Food", ignoreCase = true) }?.name ?: "Food and Groceries"
        }
        if (lower.contains("salary") || lower.contains("allowance") || lower.contains("veton")) {
            return categories.firstOrNull { it.name.contains("Salary", ignoreCase = true) }?.name ?: "Salary"
        }
        if (lower.contains("shop") || lower.contains("cloth") || lower.contains("dress") || lower.contains("pant")) {
            return categories.firstOrNull { it.name.contains("Shopping", ignoreCase = true) }?.name ?: "Shopping"
        }
        if (lower.contains("transport") || lower.contains("rickshaw") || lower.contains("cng") || lower.contains("bus") || lower.contains("uber") || lower.contains("pathao")) {
            return categories.firstOrNull { it.name.contains("Transport", ignoreCase = true) }?.name ?: "Transportation and Travel"
        }
        if (lower.contains("bill") || lower.contains("electric") || lower.contains("gas") || lower.contains("wifi")) {
            return categories.firstOrNull { it.name.contains("Bills", ignoreCase = true) }?.name ?: "Bills and Utilities"
        }
        if (lower.contains("comm") || lower.contains("mobile") || lower.contains("recharge") || lower.contains("net") || lower.contains("data")) {
            return categories.firstOrNull { it.name.contains("Communication", ignoreCase = true) }?.name ?: "Communication"
        }

        return null
    }

    private fun cleanTokens(text: String, wordsToRemove: List<String>): String {
        var result = text
        result = result.replace(Regex("""(?i)\b\d+(?:\.\d{1,2})?\s*(?:tk|taka)?\b"""), " ")
        result = result.replace("-", " ")

        // Also clean up phonetic words
        val allToRemove = wordsToRemove + BKASH_ALIASES + NAGAD_ALIASES + ROCKET_ALIASES + CASH_ALIASES
        for (word in allToRemove) {
            if (word.isBlank() || word.length < 3) continue
            val escaped = Regex.escape(word)
            result = result.replace(Regex("(?i)\\b$escaped\\b"), " ")
        }

        return result.replace(Regex("""\s+"""), " ").trim()
    }
}
