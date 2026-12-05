package com.example.data.repository

import android.content.Context
import com.example.data.local.AccountDao
import com.example.data.local.AppSettingsDao
import com.example.data.local.CategoryDao
import com.example.data.local.TransactionDao
import com.example.data.model.Account
import com.example.data.model.AppSettings
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.data.model.TransactionItem
import com.example.data.remote.FirestoreSyncManager
import com.example.data.remote.SyncStatus
import com.example.util.FullBackupData
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FinanceRepository(
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val appSettingsDao: AppSettingsDao,
    private val repositoryScope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    var syncManager: FirestoreSyncManager? = null
        private set

    constructor(
        context: Context,
        accountDao: AccountDao,
        transactionDao: TransactionDao,
        categoryDao: CategoryDao,
        appSettingsDao: AppSettingsDao,
        scope: CoroutineScope
    ) : this(accountDao, transactionDao, categoryDao, appSettingsDao, scope) {
        val manager = FirestoreSyncManager(context, this)
        this.syncManager = manager
        manager.attachScope(scope)
    }

    fun attachSyncManager(manager: FirestoreSyncManager) {
        this.syncManager = manager
    }

    val allAccounts: Flow<List<Account>> = accountDao.getAllAccounts()
    val activeAccounts: Flow<List<Account>> = accountDao.getActiveAccounts()
    val allTransactions: Flow<List<TransactionItem>> = transactionDao.getAllTransactions()
    val allCategories: Flow<List<CategoryItem>> = categoryDao.getAllCategories()
    val settingsFlow: Flow<AppSettings?> = appSettingsDao.getSettingsFlow()

    val currentUser: StateFlow<FirebaseUser?>
        get() = syncManager?.currentUser ?: MutableStateFlow(null).asStateFlow()

    val syncStatus: StateFlow<SyncStatus>
        get() = syncManager?.syncStatus ?: MutableStateFlow(SyncStatus.Idle).asStateFlow()

    fun getCategoriesByKind(kind: CategoryKind): Flow<List<CategoryItem>> {
        return categoryDao.getCategoriesByKind(kind)
    }

    suspend fun getSettings(): AppSettings {
        return appSettingsDao.getSettings() ?: AppSettings().also {
            appSettingsDao.insertOrUpdate(it)
        }
    }

    suspend fun updateSettings(settings: AppSettings) {
        appSettingsDao.insertOrUpdate(settings)
    }

    // Account Operations
    suspend fun insertAccount(account: Account): Long {
        val idToUse = if (account.id == 0L) {
            generateUniqueId()
        } else {
            account.id
        }
        val target = account.copy(id = idToUse)
        val id = accountDao.insertAccount(target)
        repositoryScope.launch {
            syncManager?.pushAccount(target)
        }
        return id
    }

    suspend fun updateAccount(account: Account) {
        accountDao.updateAccount(account)
        repositoryScope.launch {
            syncManager?.pushAccount(account)
        }
    }

    suspend fun deleteAccount(account: Account) {
        transactionDao.deleteTransactionsByAccountId(account.id)
        accountDao.deleteAccount(account)
        repositoryScope.launch {
            syncManager?.deleteAccount(account.id)
        }
    }

    suspend fun getAccountById(id: Long): Account? = accountDao.getAccountById(id)
    suspend fun getAllAccountsList(): List<Account> = accountDao.getAllAccountsList()

    // Local-only Account mutators for sync listeners
    suspend fun insertAccountLocally(account: Account): Long = accountDao.insertAccount(account)
    suspend fun updateAccountLocally(account: Account) = accountDao.updateAccount(account)
    suspend fun deleteAccountLocally(id: Long) {
        transactionDao.deleteTransactionsByAccountId(id)
        accountDao.deleteAccountById(id)
    }

    // Transaction Operations
    suspend fun insertTransaction(transaction: TransactionItem): Long {
        val idToUse = if (transaction.id == 0L) {
            generateUniqueId()
        } else {
            transaction.id
        }
        val target = transaction.copy(id = idToUse)
        val id = transactionDao.insertTransaction(target)
        repositoryScope.launch {
            syncManager?.pushTransaction(target)
        }
        return id
    }

    suspend fun updateTransaction(transaction: TransactionItem) {
        transactionDao.updateTransaction(transaction)
        repositoryScope.launch {
            syncManager?.pushTransaction(transaction)
        }
    }

    suspend fun deleteTransaction(transaction: TransactionItem) {
        transactionDao.deleteTransaction(transaction)
        repositoryScope.launch {
            syncManager?.deleteTransaction(transaction.id)
        }
    }

    suspend fun getTransactionById(id: Long): TransactionItem? = transactionDao.getTransactionById(id)
    suspend fun getAllTransactionsList(): List<TransactionItem> = transactionDao.getAllTransactionsList()
    suspend fun getTransactionsInRangeList(start: Long, end: Long): List<TransactionItem> =
        transactionDao.getTransactionsInRangeList(start, end)

    // Local-only Transaction mutators for sync listeners
    suspend fun insertTransactionLocally(transaction: TransactionItem): Long =
        transactionDao.insertTransaction(transaction)

    suspend fun updateTransactionLocally(transaction: TransactionItem) =
        transactionDao.updateTransaction(transaction)

    suspend fun deleteTransactionLocally(id: Long) =
        transactionDao.deleteTransactionById(id)

    // Category Operations
    suspend fun insertCategory(category: CategoryItem): Long {
        val idToUse = if (category.id == 0L) {
            generateUniqueId()
        } else {
            category.id
        }
        val target = category.copy(id = idToUse)
        val id = categoryDao.insertCategory(target)
        repositoryScope.launch {
            syncManager?.pushCategory(target)
        }
        return id
    }

    suspend fun updateCategory(category: CategoryItem) {
        categoryDao.updateCategory(category)
        repositoryScope.launch {
            syncManager?.pushCategory(category)
        }
    }

    suspend fun deleteCategory(category: CategoryItem) {
        categoryDao.deleteCategory(category)
        repositoryScope.launch {
            syncManager?.deleteCategory(category.id)
        }
    }

    suspend fun getAllCategoriesList(): List<CategoryItem> = categoryDao.getAllCategoriesList()
    suspend fun deduplicateCategories() = categoryDao.deduplicateCategories()

    // Local-only Category mutators for sync listeners
    suspend fun insertCategoryLocally(category: CategoryItem): Long =
        categoryDao.insertCategory(category)

    suspend fun deleteCategoryLocally(id: Long) =
        categoryDao.deleteCategoryById(id)

    // Clear all & Reset demo data
    suspend fun clearAllData() {
        transactionDao.clearAllTransactions()
        accountDao.clearAllAccounts()
        repositoryScope.launch {
            syncManager?.clearRemoteData()
        }
    }

    // Full Restore from Backup
    suspend fun restoreFullBackup(backup: FullBackupData) {
        transactionDao.clearAllTransactions()
        accountDao.clearAllAccounts()

        val oldToNewAccountId = mutableMapOf<Long, Long>()
        for (acc in backup.accounts) {
            val oldId = acc.id
            val newId = insertAccount(acc.copy(id = 0))
            oldToNewAccountId[oldId] = newId
        }

        for (cat in backup.categories) {
            if (categoryDao.getCategoryByKindAndName(cat.kind, cat.name) == null) {
                insertCategory(cat.copy(id = 0))
            }
        }
        categoryDao.deduplicateCategories()

        for (tx in backup.transactions) {
            val remappedFrom = if (tx.fromAccountId != null) oldToNewAccountId[tx.fromAccountId] ?: tx.fromAccountId else null
            val remappedTo = if (tx.toAccountId != null) oldToNewAccountId[tx.toAccountId] ?: tx.toAccountId else null
            insertTransaction(
                tx.copy(
                    id = 0,
                    fromAccountId = remappedFrom,
                    toAccountId = remappedTo
                )
            )
        }
    }

    private fun generateUniqueId(): Long {
        return System.currentTimeMillis() * 1000 + (100..999).random()
    }
}
