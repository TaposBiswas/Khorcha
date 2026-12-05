package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class SyncStatus {
    object Idle : SyncStatus()
    object Syncing : SyncStatus()
    object Live : SyncStatus()
    data class Error(val message: String) : SyncStatus()
}

class FirestoreSyncManager(
    private val context: Context,
    private val repository: FinanceRepository,
    firestoreInstance: FirebaseFirestore? = null,
    authInstance: FirebaseAuth? = null
) {
    private val db: FirebaseFirestore by lazy {
        firestoreInstance ?: FirebaseFirestore.getInstance(
            context.getString(R.string.firestore_database_id)
        )
    }

    private val auth: FirebaseAuth by lazy {
        authInstance ?: FirebaseAuth.getInstance()
    }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private var accountsListener: ListenerRegistration? = null
    private var transactionsListener: ListenerRegistration? = null
    private var categoriesListener: ListenerRegistration? = null

    private var activeScope: CoroutineScope? = null

    init {
        try {
            _currentUser.value = auth.currentUser
            auth.addAuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                _currentUser.value = user
                if (user != null) {
                    activeScope?.let { startSync(user.uid, it) }
                } else {
                    stopSync()
                }
            }
        } catch (e: Exception) {
            Log.w("Sync", "Auth listener init error: ${e.message}")
        }
    }

    fun attachScope(scope: CoroutineScope) {
        activeScope = scope
        auth.currentUser?.let { user ->
            startSync(user.uid, scope)
        }
    }

    fun startSync(userId: String, scope: CoroutineScope) {
        stopSync()
        _syncStatus.value = SyncStatus.Syncing

        scope.launch(Dispatchers.IO) {
            try {
                val accountsSnapshot = db.collection("users").document(userId)
                    .collection("accounts").limit(1).get().await()

                if (accountsSnapshot.isEmpty) {
                    seedLocalDataToFirestore(userId)
                }

                listenToAccounts(userId, scope)
                listenToTransactions(userId, scope)
                listenToCategories(userId, scope)

                _syncStatus.value = SyncStatus.Live
            } catch (e: Exception) {
                val path = "users/$userId"
                handleFirestoreError(e, OperationType.LIST, path)
                _syncStatus.value = SyncStatus.Error(e.localizedMessage ?: "Sync error")
            }
        }
    }

    fun stopSync() {
        accountsListener?.remove()
        accountsListener = null
        transactionsListener?.remove()
        transactionsListener = null
        categoriesListener?.remove()
        categoriesListener = null
        _syncStatus.value = SyncStatus.Idle
    }

    private fun listenToAccounts(userId: String, scope: CoroutineScope) {
        val path = "users/$userId/accounts"
        accountsListener = db.collection(path).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                _syncStatus.value = SyncStatus.Error("Failed to observe accounts")
                return@addSnapshotListener
            }
            if (snapshot != null) {
                scope.launch(Dispatchers.IO) {
                    for (change in snapshot.documentChanges) {
                        try {
                            val doc = change.document
                            val id = doc.id.toLongOrNull() ?: continue
                            when (change.type) {
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val name = doc.getString("name") ?: continue
                                    val type = doc.getString("type") ?: AccountType.BANK
                                    val initBal = doc.getLong("initialBalancePoisha") ?: 0L
                                    val isActive = doc.getBoolean("isActive") ?: true
                                    val num = doc.getString("accountNumber")
                                        ?: doc.getString("accountNumberOrNickname") ?: ""
                                    val color = doc.getString("colorHex") ?: "#10B981"
                                    val iconKey = doc.getString("iconKey")
                                        ?: doc.getString("iconName") ?: "bank"

                                    val existing = repository.getAccountById(id)
                                    val account = Account(
                                        id = id,
                                        name = name,
                                        type = type,
                                        initialBalancePoisha = initBal,
                                        accountNumber = num,
                                        colorHex = color,
                                        iconKey = iconKey,
                                        isActive = isActive
                                    )
                                    if (existing == null) {
                                        repository.insertAccountLocally(account)
                                    } else if (existing != account) {
                                        repository.updateAccountLocally(account)
                                    }
                                }
                                DocumentChange.Type.REMOVED -> {
                                    repository.deleteAccountLocally(id)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("Sync", "Account sync item error", e)
                        }
                    }
                }
            }
        }
    }

    private fun listenToTransactions(userId: String, scope: CoroutineScope) {
        val path = "users/$userId/transactions"
        transactionsListener = db.collection(path).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                scope.launch(Dispatchers.IO) {
                    for (change in snapshot.documentChanges) {
                        try {
                            val doc = change.document
                            val id = doc.id.toLongOrNull() ?: continue
                            when (change.type) {
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val amount = doc.getLong("amountPoisha") ?: 0L
                                    val typeStr = doc.getString("type") ?: TransactionType.EXPENSE.name
                                    val type = try { TransactionType.valueOf(typeStr) } catch (_: Exception) { TransactionType.EXPENSE }
                                    val category = doc.getString("category") ?: "Other"
                                    val subcategory = doc.getString("subcategory")
                                    val fromId = doc.getString("fromAccountId")?.toLongOrNull()
                                    val toId = doc.getString("toAccountId")?.toLongOrNull()
                                    val date = doc.getLong("date") ?: System.currentTimeMillis()
                                    val desc = doc.getString("description") ?: ""
                                    val merchant = doc.getString("merchantOrRecipient") ?: ""
                                    val fee = doc.getLong("feePoisha") ?: 0L

                                    val tx = TransactionItem(
                                        id = id,
                                        amountPoisha = amount,
                                        type = type,
                                        category = category,
                                        subcategory = subcategory,
                                        fromAccountId = fromId,
                                        toAccountId = toId,
                                        date = date,
                                        description = desc,
                                        merchantOrRecipient = merchant,
                                        feePoisha = fee
                                    )
                                    val existing = repository.getTransactionById(id)
                                    if (existing == null) {
                                        repository.insertTransactionLocally(tx)
                                    } else if (existing != tx) {
                                        repository.updateTransactionLocally(tx)
                                    }
                                }
                                DocumentChange.Type.REMOVED -> {
                                    repository.deleteTransactionLocally(id)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("Sync", "Transaction sync item error", e)
                        }
                    }
                }
            }
        }
    }

    private fun listenToCategories(userId: String, scope: CoroutineScope) {
        val path = "users/$userId/categories"
        categoriesListener = db.collection(path).addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                scope.launch(Dispatchers.IO) {
                    for (change in snapshot.documentChanges) {
                        try {
                            val doc = change.document
                            val id = doc.id.toLongOrNull() ?: continue
                            when (change.type) {
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val name = doc.getString("name") ?: continue
                                    val kindStr = doc.getString("kind") ?: CategoryKind.EXPENSE.name
                                    val kind = try { CategoryKind.valueOf(kindStr) } catch (_: Exception) { CategoryKind.EXPENSE }
                                    val iconKey = doc.getString("iconKey") ?: doc.getString("iconName") ?: "category"
                                    val colorHex = doc.getString("colorHex") ?: "#10B981"
                                    val isCustom = doc.getBoolean("isCustom") ?: false
                                    val subcatsRaw = doc.getString("subcategoriesRaw") ?: ""

                                    val cat = CategoryItem(
                                        id = id,
                                        name = name,
                                        kind = kind,
                                        iconKey = iconKey,
                                        colorHex = colorHex,
                                        isCustom = isCustom,
                                        subcategoriesRaw = subcatsRaw
                                    )
                                    repository.insertCategoryLocally(cat)
                                }
                                DocumentChange.Type.REMOVED -> {
                                    repository.deleteCategoryLocally(id)
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("Sync", "Category sync item error", e)
                        }
                    }
                }
            }
        }
    }

    suspend fun pushAccount(account: Account) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/accounts/${account.id}"
        val docRef = db.document(path)
        try {
            val existing = docRef.get().await()
            val data = mutableMapOf<String, Any>(
                "name" to account.name,
                "type" to account.type,
                "initialBalancePoisha" to account.initialBalancePoisha,
                "accountNumber" to account.accountNumber,
                "accountNumberOrNickname" to account.accountNumber,
                "colorHex" to account.colorHex,
                "iconKey" to account.iconKey,
                "iconName" to account.iconKey,
                "isActive" to account.isActive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                val existingCreatedAt = existing.getTimestamp("createdAt")
                if (existingCreatedAt != null) {
                    data["createdAt"] = existingCreatedAt
                }
            } else {
                data["createdAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(data).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun deleteAccount(accountId: Long) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/accounts/$accountId"
        try {
            db.document(path).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun pushTransaction(tx: TransactionItem) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/transactions/${tx.id}"
        val docRef = db.document(path)
        try {
            val existing = docRef.get().await()
            val data = mutableMapOf<String, Any>(
                "amountPoisha" to tx.amountPoisha,
                "type" to tx.type.name,
                "category" to tx.category,
                "date" to tx.date,
                "description" to tx.description,
                "merchantOrRecipient" to tx.merchantOrRecipient,
                "feePoisha" to tx.feePoisha,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tx.subcategory?.let { data["subcategory"] = it }
            tx.fromAccountId?.let { data["fromAccountId"] = it.toString() }
            tx.toAccountId?.let { data["toAccountId"] = it.toString() }

            if (existing.exists()) {
                val existingCreatedAt = existing.getTimestamp("createdAt")
                if (existingCreatedAt != null) {
                    data["createdAt"] = existingCreatedAt
                }
            } else {
                data["createdAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(data).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun deleteTransaction(txId: Long) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/transactions/$txId"
        try {
            db.document(path).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun pushCategory(category: CategoryItem) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/categories/${category.id}"
        val docRef = db.document(path)
        try {
            val existing = docRef.get().await()
            val data = mutableMapOf<String, Any>(
                "name" to category.name,
                "kind" to category.kind.name,
                "iconKey" to category.iconKey,
                "iconName" to category.iconKey,
                "colorHex" to category.colorHex,
                "isCustom" to category.isCustom,
                "subcategoriesRaw" to category.subcategoriesRaw,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                val existingCreatedAt = existing.getTimestamp("createdAt")
                if (existingCreatedAt != null) {
                    data["createdAt"] = existingCreatedAt
                }
            } else {
                data["createdAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(data).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun deleteCategory(categoryId: Long) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/categories/$categoryId"
        try {
            db.document(path).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun clearRemoteData() {
        val uid = auth.currentUser?.uid ?: return
        val userDoc = db.collection("users").document(uid)
        try {
            val accounts = userDoc.collection("accounts").get().await()
            for (doc in accounts.documents) {
                doc.reference.delete().await()
            }
            val txs = userDoc.collection("transactions").get().await()
            for (doc in txs.documents) {
                doc.reference.delete().await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
        }
    }

    suspend fun seedLocalDataToFirestore(userId: String) {
        val localAccounts = repository.getAllAccountsList()
        for (acc in localAccounts) {
            pushAccount(acc)
        }

        val localCats = repository.getAllCategoriesList()
        for (cat in localCats) {
            pushCategory(cat)
        }

        val localTxs = repository.getAllTransactionsList()
        for (tx in localTxs) {
            pushTransaction(tx)
        }
    }
}
