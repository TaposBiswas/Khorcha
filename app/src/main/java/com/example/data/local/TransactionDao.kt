package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    fun getAllTransactions(): Flow<List<TransactionItem>>

    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    suspend fun getAllTransactionsList(): List<TransactionItem>

    @Query("SELECT * FROM transactions WHERE date BETWEEN :startMillis AND :endMillis ORDER BY date DESC, id DESC")
    fun getTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<TransactionItem>>

    @Query("SELECT * FROM transactions WHERE date BETWEEN :startMillis AND :endMillis ORDER BY date DESC, id DESC")
    suspend fun getTransactionsInRangeList(startMillis: Long, endMillis: Long): List<TransactionItem>

    @Query("SELECT * FROM transactions WHERE (fromAccountId = :accountId OR toAccountId = :accountId) ORDER BY date DESC, id DESC")
    fun getTransactionsByAccount(accountId: Long): Flow<List<TransactionItem>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionItem?

    @Query("SELECT * FROM transactions WHERE date >= :startOfDayMillis AND date < :endOfDayMillis")
    suspend fun getTodayTransactions(startOfDayMillis: Long, endOfDayMillis: Long): List<TransactionItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionItem>)

    @Update
    suspend fun updateTransaction(transaction: TransactionItem)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionItem)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM transactions WHERE fromAccountId = :accountId OR toAccountId = :accountId")
    suspend fun deleteTransactionsByAccountId(accountId: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()
}
