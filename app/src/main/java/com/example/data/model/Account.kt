package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object AccountType {
    const val BANK = "Bank Account"
    const val BKASH = "bKash"
    const val ROCKET = "Rocket"
    const val NAGAD = "Nagad"
    const val CASH = "Cash / Wallet"
    const val SAVINGS = "Savings Account"
    const val CARD = "Credit/Debit Card"
    const val OTHER = "Other Account"

    val allTypes = listOf(
        BANK,
        BKASH,
        ROCKET,
        NAGAD,
        CASH,
        SAVINGS,
        CARD,
        OTHER
    )
}

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val type: String,
    val accountNumber: String = "", // e.g. "01712345678" or "123456789"
    val initialBalancePoisha: Long = 0L, // 1 BDT = 100 poisha
    val openingDate: Long = System.currentTimeMillis(),
    val iconKey: String = "bank", // bkash, rocket, nagad, cash, bank, card, savings, wallet
    val colorHex: String = "#059669",
    val isActive: Boolean = true,
    val orderIndex: Int = 0
) {
    fun getMaskedNumber(): String {
        if (accountNumber.isBlank()) return ""
        val clean = accountNumber.trim()
        return if (clean.length > 4) {
            "•••• " + clean.takeLast(4)
        } else {
            "•••• $clean"
        }
    }
}
