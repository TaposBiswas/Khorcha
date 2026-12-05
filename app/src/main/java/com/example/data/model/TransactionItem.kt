package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER
}

@Entity(
    tableName = "transactions",
    indices = [
        Index("date"),
        Index("fromAccountId"),
        Index("toAccountId"),
        Index("category")
    ]
)
data class TransactionItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: TransactionType,
    val amountPoisha: Long, // 1 BDT = 100 poisha
    val feePoisha: Long = 0L, // Transfer fee in poisha
    val fromAccountId: Long? = null, // Used for EXPENSE and TRANSFER
    val toAccountId: Long? = null, // Used for INCOME and TRANSFER
    val category: String, // e.g. "Food and Groceries" or "Salary"
    val subcategory: String? = null, // e.g. "Vegetables"
    val description: String = "",
    val merchantOrRecipient: String = "",
    val date: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)
