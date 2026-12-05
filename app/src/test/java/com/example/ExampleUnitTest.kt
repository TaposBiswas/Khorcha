package com.example

import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.util.CurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testCurrencyFormattingAndParsing() {
        val parsed = CurrencyFormatter.parseTakaToPoisha("৳ 1,250.75")
        assertEquals(125075L, parsed)

        val formatted = CurrencyFormatter.formatTaka(125075L, showDecimals = true)
        assertEquals("৳ 1,250.75", formatted)

        val compact = CurrencyFormatter.formatTaka(125000L, showDecimals = false)
        assertEquals("৳ 1,250", compact)
    }

    @Test
    fun testAccountBalancesAndTransferNonInflation() {
        // Account 1: Bank (Initial 50,000 BDT)
        val bank = Account(id = 1L, name = "Bank Account 1", type = AccountType.BANK, initialBalancePoisha = 5000000L)
        // Account 2: bKash (Initial 2,000 BDT)
        val bkash = Account(id = 2L, name = "bKash", type = AccountType.BKASH, initialBalancePoisha = 200000L)

        val transactions = mutableListOf<TransactionItem>()

        // 1. Income of 15,000 BDT to Bank
        transactions.add(
            TransactionItem(
                id = 1L,
                type = TransactionType.INCOME,
                amountPoisha = 1500000L,
                toAccountId = 1L,
                category = "Salary"
            )
        )

        // 2. Transfer 5,000 BDT from Bank to bKash with 10 BDT fee
        transactions.add(
            TransactionItem(
                id = 2L,
                type = TransactionType.TRANSFER,
                amountPoisha = 500000L,
                feePoisha = 1000L,
                fromAccountId = 1L,
                toAccountId = 2L,
                category = "Account Transfer"
            )
        )

        // 3. Expense of 1,200 BDT from bKash
        transactions.add(
            TransactionItem(
                id = 3L,
                type = TransactionType.EXPENSE,
                amountPoisha = 120000L,
                fromAccountId = 2L,
                category = "Food and Groceries"
            )
        )

        // Calculate balances
        var bankBalance = bank.initialBalancePoisha
        var bkashBalance = bkash.initialBalancePoisha

        for (tx in transactions) {
            when (tx.type) {
                TransactionType.INCOME -> {
                    if (tx.toAccountId == 1L) bankBalance += tx.amountPoisha
                    if (tx.toAccountId == 2L) bkashBalance += tx.amountPoisha
                }
                TransactionType.EXPENSE -> {
                    if (tx.fromAccountId == 1L) bankBalance -= tx.amountPoisha
                    if (tx.fromAccountId == 2L) bkashBalance -= tx.amountPoisha
                }
                TransactionType.TRANSFER -> {
                    if (tx.fromAccountId == 1L) bankBalance -= (tx.amountPoisha + tx.feePoisha)
                    if (tx.fromAccountId == 2L) bkashBalance -= (tx.amountPoisha + tx.feePoisha)
                    if (tx.toAccountId == 1L) bankBalance += tx.amountPoisha
                    if (tx.toAccountId == 2L) bkashBalance += tx.amountPoisha
                }
            }
        }

        // Expected Bank Balance: 50,000 + 15,000 - 5,000 - 10 = 59,990 BDT = 5,999,000 poisha
        assertEquals(5999000L, bankBalance)

        // Expected bKash Balance: 2,000 + 5,000 - 1,200 = 5,800 BDT = 580,000 poisha
        assertEquals(580000L, bkashBalance)

        // Consolidated income & expenses:
        // Total Income: ONLY salary = 15,000 BDT (Transfer is NOT counted as income)
        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
        assertEquals(1500000L, totalIncome)

        // Total Expense: 1,200 BDT + 10 BDT transfer fee = 1,210 BDT
        val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                transactions.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
        assertEquals(121000L, totalExpense)

        // Net Cash Flow: 15,000 - 1,210 = 13,790 BDT = 1,379,000 poisha
        val netFlow = totalIncome - totalExpense
        assertEquals(1379000L, netFlow)

        // Total combined balance: 59,990 + 5,800 = 65,790 BDT
        val totalBalance = bankBalance + bkashBalance
        val initialTotal = bank.initialBalancePoisha + bkash.initialBalancePoisha
        assertEquals(6579000L, totalBalance)
        assertEquals(initialTotal + netFlow, totalBalance)
    }
}
