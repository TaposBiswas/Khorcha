package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.KhorchaApplication
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.AppSettings
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.reminder.ReminderManager
import com.example.ui.theme.AppThemeMode
import com.example.util.BackupRestoreHelper
import com.example.util.DateUtils
import com.example.util.ParsedCsvRow
import com.example.util.TimePeriod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class AccountFinancialStats(
    val accountId: Long,
    val accountName: String,
    val accountType: String,
    val totalExpensePoisha: Long = 0L,
    val totalIncomePoisha: Long = 0L,
    val netFlowPoisha: Long = 0L,
    val expenseCount: Int = 0,
    val incomeCount: Int = 0
)

data class FinancialPeriodStats(
    val totalExpensePoisha: Long = 0L,
    val totalIncomePoisha: Long = 0L,
    val netFlowPoisha: Long = 0L,
    val expenseCount: Int = 0,
    val incomeCount: Int = 0,
    val transferCount: Int = 0,
    val averageDailySpendingPoisha: Long = 0L,
    val highestSpendingDayLabel: String = "—",
    val highestSpendingDayAmountPoisha: Long = 0L,
    val highestCategoryName: String = "—",
    val highestCategoryAmountPoisha: Long = 0L,
    val categoryBreakdown: List<Pair<String, Long>> = emptyList(),
    val accountSpendingBreakdown: List<Pair<String, Long>> = emptyList(),
    val accountIncomeBreakdown: List<Pair<String, Long>> = emptyList(),
    val accountStatsList: List<AccountFinancialStats> = emptyList(),
    val incomeSourceBreakdown: List<Pair<String, Long>> = emptyList(),
    val dailyTrend: List<Pair<String, Long>> = emptyList(), // Date label -> expense amount
    val dailyTrendWithIncome: List<Triple<String, Long, Long>> = emptyList() // Date label -> (expense, income)
)

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as KhorchaApplication
    private val repository = app.repository

    // Reactive streams
    val accounts: StateFlow<List<Account>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeAccounts: StateFlow<List<Account>> = repository.activeAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionItem>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryItem>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .combine(MutableStateFlow(AppSettings())) { setting, default ->
            setting ?: default
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val syncManager: com.example.data.remote.FirestoreSyncManager = app.syncManager
    val currentUser: StateFlow<com.google.firebase.auth.FirebaseUser?> = syncManager.currentUser
    val syncStatus: StateFlow<com.example.data.remote.SyncStatus> = syncManager.syncStatus

    // Calculated balances per account ID
    val accountBalances: StateFlow<Map<Long, Long>> = combine(
        accounts,
        transactions
    ) { accList, txList ->
        calculateBalances(accList, txList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Combined total balance
    val totalBalancePoisha: StateFlow<Long> = combine(
        activeAccounts,
        accountBalances
    ) { activeList, balances ->
        activeList.sumOf { balances[it.id] ?: it.initialBalancePoisha }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    // Transaction History Filters
    val searchQuery = MutableStateFlow("")
    val filterType = MutableStateFlow<TransactionType?>(null)
    val filterAccountId = MutableStateFlow<Long?>(null)
    val filterCategory = MutableStateFlow<String?>(null)
    val filterPeriod = MutableStateFlow(TimePeriod.ALL_TIME)
    val customFilterStart = MutableStateFlow(0L)
    val customFilterEnd = MutableStateFlow(Long.MAX_VALUE)

    // Statistics Period & Filters
    val statsPeriod = MutableStateFlow(TimePeriod.THIS_MONTH)
    val statsCustomStart = MutableStateFlow(0L)
    val statsCustomEnd = MutableStateFlow(Long.MAX_VALUE)
    val statsSelectedAccountId = MutableStateFlow<Long?>(null)

    // Dialog & UI Visibility states
    val isAddExpenseOpen = MutableStateFlow(false)
    val isAddIncomeOpen = MutableStateFlow(false)
    val isTransferOpen = MutableStateFlow(false)
    val editingTransaction = MutableStateFlow<TransactionItem?>(null)
    val editingAccount = MutableStateFlow<Account?>(null)
    val isAccountDialogOpen = MutableStateFlow(false)
    val editingCategory = MutableStateFlow<CategoryItem?>(null)
    val isCategoryDialogOpen = MutableStateFlow(false)
    val isVoiceCommandOpen = MutableStateFlow(false)
    val isVoiceCommandAutoListening = MutableStateFlow(false)
    val lastVoiceSavedItem = MutableStateFlow<TransactionItem?>(null)
    val transactionToDelete = MutableStateFlow<TransactionItem?>(null)
    val accountToDelete = MutableStateFlow<Account?>(null)

    init {
        // Clean up any duplicate categories and schedule reminder based on saved settings
        viewModelScope.launch {
            repository.deduplicateCategories()
            val s = repository.getSettings()
            ReminderManager.scheduleDailyReminder(
                app,
                s.reminderHour,
                s.reminderMinute,
                s.reminderEnabled
            )
        }
    }

    private fun calculateBalances(
        accList: List<Account>,
        txList: List<TransactionItem>
    ): Map<Long, Long> {
        val map = accList.associate { it.id to it.initialBalancePoisha }.toMutableMap()
        for (tx in txList) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    tx.fromAccountId?.let { fromId ->
                        val current = map[fromId] ?: 0L
                        map[fromId] = current - tx.amountPoisha
                    }
                }
                TransactionType.INCOME -> {
                    tx.toAccountId?.let { toId ->
                        val current = map[toId] ?: 0L
                        map[toId] = current + tx.amountPoisha
                    }
                }
                TransactionType.TRANSFER -> {
                    tx.fromAccountId?.let { fromId ->
                        val current = map[fromId] ?: 0L
                        map[fromId] = current - (tx.amountPoisha + tx.feePoisha)
                    }
                    tx.toAccountId?.let { toId ->
                        val current = map[toId] ?: 0L
                        map[toId] = current + tx.amountPoisha
                    }
                }
            }
        }
        return map
    }

    // Dashboard Metrics
    fun getTodaySummary(txList: List<TransactionItem>): Triple<Long, Long, Int> {
        val range = DateUtils.getDateRange(TimePeriod.TODAY)
        val todayTxs = txList.filter { it.date in range.startMillis..range.endMillis }
        val exp = todayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                todayTxs.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
        val inc = todayTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
        return Triple(exp, inc, todayTxs.size)
    }

    fun getThisMonthSummary(txList: List<TransactionItem>): Triple<Long, Long, Long> {
        val range = DateUtils.getDateRange(TimePeriod.THIS_MONTH)
        val monthTxs = txList.filter { it.date in range.startMillis..range.endMillis }
        val exp = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                monthTxs.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
        val inc = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
        val netSavings = inc - exp
        return Triple(exp, inc, netSavings)
    }

    fun getPreviousMonthComparison(txList: List<TransactionItem>): Pair<Long, Long> {
        val range = DateUtils.getDateRange(TimePeriod.LAST_MONTH)
        val prevTxs = txList.filter { it.date in range.startMillis..range.endMillis }
        val exp = prevTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                prevTxs.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
        val inc = prevTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
        return Pair(exp, inc)
    }

    fun computePeriodStats(
        period: TimePeriod,
        customStart: Long = 0,
        customEnd: Long = Long.MAX_VALUE,
        selectedAccountId: Long? = null,
        txList: List<TransactionItem>,
        accountMap: Map<Long, Account>
    ): FinancialPeriodStats {
        val range = DateUtils.getDateRange(period, customStart, customEnd)
        val periodTxs = txList.filter { it.date in range.startMillis..range.endMillis }

        // Filter for specific account if selected (e.g. all bKash expenses and incomes)
        val inRange = if (selectedAccountId != null) {
            periodTxs.filter { it.fromAccountId == selectedAccountId || it.toAccountId == selectedAccountId }
        } else {
            periodTxs
        }

        val expenses = inRange.filter {
            if (selectedAccountId != null) {
                it.type == TransactionType.EXPENSE && it.fromAccountId == selectedAccountId
            } else {
                it.type == TransactionType.EXPENSE
            }
        }
        val incomes = inRange.filter {
            if (selectedAccountId != null) {
                it.type == TransactionType.INCOME && it.toAccountId == selectedAccountId
            } else {
                it.type == TransactionType.INCOME
            }
        }
        val transfers = inRange.filter { it.type == TransactionType.TRANSFER }

        val transferFees = transfers.filter { selectedAccountId == null || it.fromAccountId == selectedAccountId }
            .sumOf { it.feePoisha }
        val totalExpense = expenses.sumOf { it.amountPoisha } + transferFees
        val totalIncome = incomes.sumOf { it.amountPoisha }
        val netFlow = totalIncome - totalExpense

        // Category breakdown
        val catMap = mutableMapOf<String, Long>()
        for (e in expenses) {
            val key = if (e.subcategory != null) "${e.category} (${e.subcategory})" else e.category
            catMap[key] = (catMap[key] ?: 0L) + e.amountPoisha
        }
        val categoryBreakdown = catMap.toList().sortedByDescending { it.second }

        // Comprehensive Account-wise stats (both Expense AND Income per account!)
        val accStatsMap = mutableMapOf<Long, AccountFinancialStats>()
        accountMap.values.forEach { acc ->
            val accExpenses = periodTxs.filter { it.type == TransactionType.EXPENSE && it.fromAccountId == acc.id }
            val accTransfersFrom = periodTxs.filter { it.type == TransactionType.TRANSFER && it.fromAccountId == acc.id }
            val accExpTotal = accExpenses.sumOf { it.amountPoisha } + accTransfersFrom.sumOf { it.feePoisha }

            val accIncomes = periodTxs.filter { it.type == TransactionType.INCOME && it.toAccountId == acc.id }
            val accIncTotal = accIncomes.sumOf { it.amountPoisha }

            accStatsMap[acc.id] = AccountFinancialStats(
                accountId = acc.id,
                accountName = acc.name,
                accountType = acc.type,
                totalExpensePoisha = accExpTotal,
                totalIncomePoisha = accIncTotal,
                netFlowPoisha = accIncTotal - accExpTotal,
                expenseCount = accExpenses.size + accTransfersFrom.size,
                incomeCount = accIncomes.size
            )
        }
        val accountStatsList = accStatsMap.values
            .sortedByDescending { it.totalExpensePoisha + it.totalIncomePoisha }

        val accountSpendingBreakdown = accountStatsList
            .filter { it.totalExpensePoisha > 0 }
            .map { Pair(it.accountName, it.totalExpensePoisha) }

        val accountIncomeBreakdown = accountStatsList
            .filter { it.totalIncomePoisha > 0 }
            .map { Pair(it.accountName, it.totalIncomePoisha) }

        // Income source breakdown
        val incMap = mutableMapOf<String, Long>()
        for (i in incomes) {
            incMap[i.category] = (incMap[i.category] ?: 0L) + i.amountPoisha
        }
        val incomeSourceBreakdown = incMap.toList().sortedByDescending { it.second }

        // Daily trend
        val dayExpenseMap = mutableMapOf<String, Long>()
        val dayIncomeMap = mutableMapOf<String, Long>()
        for (e in expenses) {
            val dayKey = DateUtils.formatDayKey(e.date)
            dayExpenseMap[dayKey] = (dayExpenseMap[dayKey] ?: 0L) + e.amountPoisha
        }
        for (i in incomes) {
            val dayKey = DateUtils.formatDayKey(i.date)
            dayIncomeMap[dayKey] = (dayIncomeMap[dayKey] ?: 0L) + i.amountPoisha
        }
        val dailyTrend = dayExpenseMap.toList().sortedBy { it.first }

        val allDays = (dayExpenseMap.keys + dayIncomeMap.keys).sorted()
        val dailyTrendWithIncome = allDays.map { day ->
            Triple(day, dayExpenseMap[day] ?: 0L, dayIncomeMap[day] ?: 0L)
        }

        val daysCount = Math.max(1, ((range.endMillis - range.startMillis) / (1000 * 60 * 60 * 24)).toInt())
        val avgDaily = totalExpense / daysCount

        val highestDay = dayExpenseMap.entries.maxByOrNull { it.value }
        val highestDayLabel = highestDay?.key ?: "—"
        val highestDayAmount = highestDay?.value ?: 0L

        val topCategory = catMap.entries.maxByOrNull { it.value }

        return FinancialPeriodStats(
            totalExpensePoisha = totalExpense,
            totalIncomePoisha = totalIncome,
            netFlowPoisha = netFlow,
            expenseCount = expenses.size,
            incomeCount = incomes.size,
            transferCount = transfers.size,
            averageDailySpendingPoisha = avgDaily,
            highestSpendingDayLabel = highestDayLabel,
            highestSpendingDayAmountPoisha = highestDayAmount,
            highestCategoryName = topCategory?.key ?: "—",
            highestCategoryAmountPoisha = topCategory?.value ?: 0L,
            categoryBreakdown = categoryBreakdown,
            accountSpendingBreakdown = accountSpendingBreakdown,
            accountIncomeBreakdown = accountIncomeBreakdown,
            accountStatsList = accountStatsList,
            incomeSourceBreakdown = incomeSourceBreakdown,
            dailyTrend = dailyTrend,
            dailyTrendWithIncome = dailyTrendWithIncome
        )
    }

    // CRUD Actions
    fun autoSaveVoiceTransaction(cmd: com.example.util.VoiceCommandResult.AddTransaction) {
        val now = System.currentTimeMillis()
        val item = when (cmd.type) {
            TransactionType.EXPENSE -> TransactionItem(
                type = TransactionType.EXPENSE,
                amountPoisha = cmd.amountPoisha,
                category = cmd.category,
                subcategory = null,
                fromAccountId = cmd.accountId,
                date = now,
                description = cmd.note,
                merchantOrRecipient = ""
            )
            TransactionType.INCOME -> TransactionItem(
                type = TransactionType.INCOME,
                amountPoisha = cmd.amountPoisha,
                category = cmd.category,
                toAccountId = cmd.accountId,
                date = now,
                description = cmd.note,
                merchantOrRecipient = cmd.accountName
            )
            TransactionType.TRANSFER -> {
                val targetId = cmd.targetAccountId ?: accounts.value.firstOrNull { it.id != cmd.accountId }?.id ?: cmd.accountId
                TransactionItem(
                    type = TransactionType.TRANSFER,
                    amountPoisha = cmd.amountPoisha,
                    feePoisha = 0L,
                    fromAccountId = cmd.accountId,
                    toAccountId = targetId,
                    category = "Account Transfer",
                    date = now,
                    description = cmd.note
                )
            }
        }
        viewModelScope.launch {
            val newId = repository.insertTransaction(item)
            val savedItem = item.copy(id = newId)
            lastVoiceSavedItem.value = savedItem
            com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
        }
    }

    fun undoLastVoiceTransaction(onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val lastSaved = lastVoiceSavedItem.value
            if (lastSaved != null) {
                repository.deleteTransaction(lastSaved)
                lastVoiceSavedItem.value = null
                com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
                val taka = lastSaved.amountPoisha / 100
                onComplete("Reverted: Deleted ৳$taka ${lastSaved.type.name.lowercase()} (${lastSaved.category})")
            } else {
                val all = repository.getAllTransactionsList()
                val latest = all.maxByOrNull { it.date }
                if (latest != null) {
                    repository.deleteTransaction(latest)
                    com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
                    val taka = latest.amountPoisha / 100
                    onComplete("Reverted: Deleted ৳$taka ${latest.type.name.lowercase()} (${latest.category})")
                } else {
                    onComplete("No transactions to undo.")
                }
            }
        }
    }

    fun recordVoiceDebt(cmd: com.example.util.VoiceCommandResult.RecordDebt) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val type = if (cmd.isLend) TransactionType.EXPENSE else TransactionType.INCOME
            val desc = if (cmd.isLend) "Lent to ${cmd.personName} (${cmd.note})" else "Borrowed from ${cmd.personName} (${cmd.note})"
            val item = TransactionItem(
                type = type,
                amountPoisha = cmd.amountPoisha,
                category = "Debts & Loans",
                subcategory = if (cmd.isLend) "Lent" else "Borrowed",
                fromAccountId = if (cmd.isLend) cmd.accountId else null,
                toAccountId = if (!cmd.isLend) cmd.accountId else null,
                date = now,
                description = desc,
                merchantOrRecipient = cmd.personName
            )
            val newId = repository.insertTransaction(item)
            lastVoiceSavedItem.value = item.copy(id = newId)
            com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
        }
    }

    fun createVoiceAccount(cmd: com.example.util.VoiceCommandResult.CreateAccount) {
        viewModelScope.launch {
            val acc = Account(
                name = cmd.name,
                type = cmd.type,
                initialBalancePoisha = cmd.initialBalancePoisha,
                iconKey = when (cmd.type) {
                    AccountType.BKASH -> "bkash"
                    AccountType.NAGAD -> "nagad"
                    AccountType.ROCKET -> "rocket"
                    AccountType.CASH -> "cash"
                    else -> "bank"
                },
                colorHex = when (cmd.type) {
                    AccountType.BKASH -> "#E11D48"
                    AccountType.NAGAD -> "#EA580C"
                    AccountType.ROCKET -> "#9333EA"
                    AccountType.CASH -> "#10B981"
                    else -> "#2563EB"
                }
            )
            repository.insertAccount(acc)
            com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
        }
    }

    fun saveExpense(
        id: Long = 0,
        amountPoisha: Long,
        category: String,
        subcategory: String?,
        accountId: Long,
        date: Long,
        description: String,
        merchant: String
    ) {
        viewModelScope.launch {
            val item = TransactionItem(
                id = id,
                type = TransactionType.EXPENSE,
                amountPoisha = amountPoisha,
                fromAccountId = accountId,
                category = category,
                subcategory = subcategory,
                description = description,
                merchantOrRecipient = merchant,
                date = date
            )
            if (id == 0L) {
                repository.insertTransaction(item)
            } else {
                repository.updateTransaction(item)
            }
            com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
            isAddExpenseOpen.value = false
            editingTransaction.value = null
        }
    }

    fun saveIncome(
        id: Long = 0,
        amountPoisha: Long,
        category: String,
        accountId: Long,
        date: Long,
        description: String,
        source: String
    ) {
        viewModelScope.launch {
            val item = TransactionItem(
                id = id,
                type = TransactionType.INCOME,
                amountPoisha = amountPoisha,
                toAccountId = accountId,
                category = category,
                description = description,
                merchantOrRecipient = source,
                date = date
            )
            if (id == 0L) {
                repository.insertTransaction(item)
            } else {
                repository.updateTransaction(item)
            }
            com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
            isAddIncomeOpen.value = false
            editingTransaction.value = null
        }
    }

    fun saveTransfer(
        id: Long = 0,
        amountPoisha: Long,
        feePoisha: Long,
        fromAccountId: Long,
        toAccountId: Long,
        date: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val item = TransactionItem(
                id = id,
                type = TransactionType.TRANSFER,
                amountPoisha = amountPoisha,
                feePoisha = feePoisha,
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                category = "Account Transfer",
                description = notes,
                date = date
            )
            if (id == 0L) {
                repository.insertTransaction(item)
            } else {
                repository.updateTransaction(item)
            }
            com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
            isTransferOpen.value = false
            editingTransaction.value = null
        }
    }

    fun deleteTransaction(item: TransactionItem) {
        viewModelScope.launch {
            repository.deleteTransaction(item)
            com.example.widget.KhorchaLedgerWidgetProvider.updateAllWidgets(app)
            transactionToDelete.value = null
        }
    }

    fun saveAccount(account: Account) {
        viewModelScope.launch {
            if (account.id == 0L) {
                repository.insertAccount(account)
            } else {
                repository.updateAccount(account)
            }
            isAccountDialogOpen.value = false
            editingAccount.value = null
        }
    }

    fun deleteAccount(account: Account) {
        viewModelScope.launch {
            repository.deleteAccount(account)
            accountToDelete.value = null
        }
    }

    fun toggleAccountActive(account: Account) {
        viewModelScope.launch {
            val updated = account.copy(isActive = !account.isActive)
            repository.updateAccount(updated)
        }
    }

    fun saveCategory(category: CategoryItem) {
        viewModelScope.launch {
            if (category.id == 0L) {
                repository.insertCategory(category)
            } else {
                repository.updateCategory(category)
            }
            isCategoryDialogOpen.value = false
            editingCategory.value = null
        }
    }

    fun deleteCategory(category: CategoryItem) {
        viewModelScope.launch {
            repository.deleteCategory(category)
        }
    }

    // Settings
    fun toggleHideBalance() {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(hideBalance = !current.hideBalance))
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(themeMode = mode.name))
        }
    }

    fun updateReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(
                current.copy(
                    reminderEnabled = enabled,
                    reminderHour = hour,
                    reminderMinute = minute
                )
            )
            ReminderManager.scheduleDailyReminder(app, hour, minute, enabled)
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(isPinEnabled = true, pinCode = pin))
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(isPinEnabled = false, pinCode = ""))
        }
    }

    fun restoreFullBackup(backup: com.example.util.FullBackupData) {
        viewModelScope.launch {
            repository.restoreFullBackup(backup)
        }
    }

    fun completeOnboarding(
        initialAccounts: List<Account>,
        reminderEnabled: Boolean
    ) {
        viewModelScope.launch {
            for (acc in initialAccounts) {
                repository.insertAccount(acc)
            }
            val current = settings.value
            repository.updateSettings(
                current.copy(
                    isOnboarded = true,
                    reminderEnabled = reminderEnabled
                )
            )
            ReminderManager.scheduleDailyReminder(app, current.reminderHour, current.reminderMinute, reminderEnabled)
        }
    }

    fun importTransactions(rows: List<ParsedCsvRow>, accountMapByName: Map<String, Account>) {
        viewModelScope.launch {
            for (r in rows) {
                if (r.error != null) continue
                val fromAcc = accountMapByName[r.accountName]?.id
                val toAcc = if (r.type == TransactionType.INCOME) {
                    accountMapByName[r.accountName]?.id
                } else if (r.type == TransactionType.TRANSFER) {
                    accountMapByName[r.destinationAccountName]?.id
                } else null

                val item = TransactionItem(
                    type = r.type,
                    amountPoisha = r.amountPoisha,
                    feePoisha = r.feePoisha,
                    fromAccountId = fromAcc,
                    toAccountId = toAcc,
                    category = r.category,
                    subcategory = r.subcategory,
                    description = r.description,
                    merchantOrRecipient = r.recipientOrSource,
                    date = r.dateMillis
                )
                repository.insertTransaction(item)
            }
        }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            // Add suggested default accounts if empty
            val accs = repository.getAllAccountsList()
            val createdAccs = if (accs.isEmpty()) {
                val list = listOf(
                    Account(name = "Bank Account 1", type = AccountType.BANK, initialBalancePoisha = 4500000L, iconKey = "bank", colorHex = "#059669"),
                    Account(name = "Bank Account 2", type = AccountType.BANK, initialBalancePoisha = 1200000L, iconKey = "bank", colorHex = "#2563EB"),
                    Account(name = "bKash", type = AccountType.BKASH, initialBalancePoisha = 850000L, iconKey = "bkash", colorHex = "#E11D48"),
                    Account(name = "Rocket", type = AccountType.ROCKET, initialBalancePoisha = 200000L, iconKey = "rocket", colorHex = "#9333EA"),
                    Account(name = "Nagad", type = AccountType.NAGAD, initialBalancePoisha = 350000L, iconKey = "nagad", colorHex = "#EA580C"),
                    Account(name = "Cash / Wallet", type = AccountType.CASH, initialBalancePoisha = 500000L, iconKey = "cash", colorHex = "#10B981")
                )
                list.map { it.copy(id = repository.insertAccount(it)) }
            } else {
                accs
            }

            val bkashId = createdAccs.firstOrNull { it.name == "bKash" }?.id ?: createdAccs.first().id
            val bankId = createdAccs.firstOrNull { it.name == "Bank Account 1" }?.id ?: createdAccs.first().id
            val cashId = createdAccs.firstOrNull { it.name == "Cash / Wallet" }?.id ?: createdAccs.last().id

            val now = System.currentTimeMillis()
            val day = 86_400_000L

            // Sample transactions for realistic preview
            val samples = listOf(
                TransactionItem(
                    type = TransactionType.INCOME,
                    amountPoisha = 6500000L,
                    toAccountId = bankId,
                    category = "Salary",
                    description = "Monthly Office Salary",
                    merchantOrRecipient = "Apex Infotech Ltd",
                    date = now - day * 10
                ),
                TransactionItem(
                    type = TransactionType.TRANSFER,
                    amountPoisha = 1000000L,
                    feePoisha = 1000L,
                    fromAccountId = bankId,
                    toAccountId = bkashId,
                    category = "Account Transfer",
                    description = "Bank to bKash add money",
                    date = now - day * 9
                ),
                TransactionItem(
                    type = TransactionType.EXPENSE,
                    amountPoisha = 125000L,
                    fromAccountId = bkashId,
                    category = "Food and Groceries",
                    subcategory = "Vegetables",
                    description = "Local bazaar vegetables and fish",
                    merchantOrRecipient = "Karwan Bazar",
                    date = now - day * 5
                ),
                TransactionItem(
                    type = TransactionType.EXPENSE,
                    amountPoisha = 45000L,
                    fromAccountId = cashId,
                    category = "Transportation and Travel",
                    subcategory = "Rickshaw and CNG",
                    description = "Office commute rickshaw",
                    merchantOrRecipient = "Rickshaw Mama",
                    date = now - day * 2
                ),
                TransactionItem(
                    type = TransactionType.EXPENSE,
                    amountPoisha = 32000L,
                    fromAccountId = bkashId,
                    category = "Communication",
                    subcategory = "Mobile Recharge",
                    description = "Monthly internet data pack",
                    merchantOrRecipient = "Grameenphone",
                    date = now - day * 1
                ),
                TransactionItem(
                    type = TransactionType.EXPENSE,
                    amountPoisha = 18000L,
                    fromAccountId = cashId,
                    category = "Food and Groceries",
                    subcategory = "Tea, Coffee and Drinks",
                    description = "Evening tea and snacks with friends",
                    merchantOrRecipient = "Tong Tong Cha",
                    date = now
                )
            )

            for (s in samples) {
                repository.insertTransaction(s)
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
        }
    }
}
