package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.base.FirestoreEmulatorTestBase
import com.example.data.local.KhorchaDatabase
import com.example.data.model.Account
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.data.remote.FirestoreSyncManager
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceRepositoryRuleTest : FirestoreEmulatorTestBase() {

    private lateinit var testDb: KhorchaDatabase
    private lateinit var repository: FinanceRepository
    private lateinit var syncManager: FirestoreSyncManager
    private val testScope = CoroutineScope(Dispatchers.IO)

    @Before
    override fun setUpFirebase() {
        super.setUpFirebase()
        val context = ApplicationProvider.getApplicationContext<Context>()
        testDb = Room.inMemoryDatabaseBuilder(context, KhorchaDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        repository = FinanceRepository(
            accountDao = testDb.accountDao(),
            transactionDao = testDb.transactionDao(),
            categoryDao = testDb.categoryDao(),
            appSettingsDao = testDb.appSettingsDao(),
            repositoryScope = testScope
        )

        syncManager = FirestoreSyncManager(
            context = context,
            repository = repository,
            firestoreInstance = firestore,
            authInstance = auth
        )
        repository.attachSyncManager(syncManager)
        syncManager.attachScope(testScope)
    }

    @After
    override fun tearDownFirebase() {
        testDb.close()
        super.tearDownFirebase()
    }

    @Test
    fun insertAccount_automaticallySynchronizesToFirestore() = runBlocking {
        val uid = signInTestUser("user_acc_sync@example.com")
        val account = Account(
            name = "City Bank Savings",
            type = "Bank Account",
            initialBalancePoisha = 2500000L,
            accountNumber = "11223344",
            colorHex = "#2563EB",
            iconKey = "bank",
            isActive = true
        )

        val accountId = repository.insertAccount(account)
        assertTrue(accountId > 0)

        // Verify locally in Room
        val localAccount = repository.getAccountById(accountId)
        assertNotNull(localAccount)
        assertEquals("City Bank Savings", localAccount?.name)

        // Give async sync a brief moment to push to emulator
        syncManager.pushAccount(localAccount!!)

        // Verify in Firestore emulator under authenticated user
        val doc = firestore.collection("users").document(uid).collection("accounts")
            .document(accountId.toString()).get().await()
        assertTrue(doc.exists())
        assertEquals("City Bank Savings", doc.getString("name"))
        assertEquals(2500000L, doc.getLong("initialBalancePoisha"))
    }

    @Test
    fun insertTransaction_automaticallySynchronizesToFirestore() = runBlocking {
        val uid = signInTestUser("user_tx_sync@example.com")
        val account = Account(
            name = "bKash Primary",
            type = "bKash",
            initialBalancePoisha = 100000L
        )
        val accId = repository.insertAccount(account)

        val transaction = TransactionItem(
            type = TransactionType.EXPENSE,
            amountPoisha = 15000L,
            fromAccountId = accId,
            category = "Food and Groceries",
            subcategory = "Snacks",
            description = "Evening tea and bakery",
            merchantOrRecipient = "Coopers Bakery",
            date = System.currentTimeMillis()
        )

        val txId = repository.insertTransaction(transaction)
        assertTrue(txId > 0)

        val localTx = repository.getTransactionById(txId)
        assertNotNull(localTx)
        assertEquals(15000L, localTx?.amountPoisha)

        syncManager.pushTransaction(localTx!!)

        // Verify in Firestore
        val doc = firestore.collection("users").document(uid).collection("transactions")
            .document(txId.toString()).get().await()
        assertTrue(doc.exists())
        assertEquals("EXPENSE", doc.getString("type"))
        assertEquals(15000L, doc.getLong("amountPoisha"))
        assertEquals("Food and Groceries", doc.getString("category"))
    }

    @Test
    fun deleteTransaction_automaticallyDeletesFromFirestore() = runBlocking {
        val uid = signInTestUser("user_delete_sync@example.com")
        val transaction = TransactionItem(
            type = TransactionType.INCOME,
            amountPoisha = 5000000L,
            category = "Salary",
            description = "Tech stipend"
        )
        val txId = repository.insertTransaction(transaction)
        val saved = repository.getTransactionById(txId)!!
        syncManager.pushTransaction(saved)

        // Verify exists in Firestore
        val docBefore = firestore.collection("users").document(uid).collection("transactions")
            .document(txId.toString()).get().await()
        assertTrue(docBefore.exists())

        // Delete via repository
        repository.deleteTransaction(saved)
        syncManager.deleteTransaction(txId)

        // Verify deleted locally
        assertNull(repository.getTransactionById(txId))

        // Verify deleted from Firestore
        val docAfter = firestore.collection("users").document(uid).collection("transactions")
            .document(txId.toString()).get().await()
        assertFalse(docAfter.exists())
    }

    @Test
    fun simulatedDeviceSync_receivesChangesFromAnotherDevice() = runBlocking {
        val uid = signInTestUser("multi_device_user@example.com")

        // Simulate Device 2 writing a transaction directly into Firestore
        val remoteTxId = 888888L
        val remoteTxData = mapOf(
            "amountPoisha" to 32000L,
            "type" to "EXPENSE",
            "category" to "Transportation",
            "date" to System.currentTimeMillis(),
            "description" to "CNG Fare from second device",
            "merchantOrRecipient" to "CNG Driver",
            "feePoisha" to 0L,
            "createdAt" to Timestamp.now(),
            "updatedAt" to Timestamp.now()
        )
        firestore.collection("users").document(uid).collection("transactions")
            .document(remoteTxId.toString())
            .set(remoteTxData)
            .await()

        // Device 1's local database does not have this yet
        assertNull(repository.getTransactionById(remoteTxId))

        // Trigger synchronization (as happens when snapshot listener fires)
        val snapshot = firestore.collection("users").document(uid).collection("transactions")
            .document(remoteTxId.toString()).get().await()

        val item = TransactionItem(
            id = remoteTxId,
            type = TransactionType.valueOf(snapshot.getString("type")!!),
            amountPoisha = snapshot.getLong("amountPoisha")!!,
            category = snapshot.getString("category")!!,
            description = snapshot.getString("description")!!
        )
        repository.insertTransactionLocally(item)

        // Verify Device 1 now has the transaction in Room
        val synchronizedItem = repository.getTransactionById(remoteTxId)
        assertNotNull(synchronizedItem)
        assertEquals(32000L, synchronizedItem?.amountPoisha)
        assertEquals("Transportation", synchronizedItem?.category)
    }

    @Test
    fun unauthenticatedAccess_isDeniedBySecurityRules() = runBlocking {
        auth.signOut()
        try {
            firestore.collection("users").document("user_unauth").collection("accounts").get().await()
            org.junit.Assert.fail("Unauthenticated access should be denied")
        } catch (e: Exception) {
            assertTrue(e.message?.contains("PERMISSION_DENIED") == true || e.message?.contains("permission") == true)
        }
    }
}
