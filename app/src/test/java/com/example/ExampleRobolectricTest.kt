package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.util.CurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context verifies app name Khorcha`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Khorcha", appName)
    }

    @Test
    fun `test financial balance arithmetic with poisha`() {
        // Initial opening balance: 10,000 BDT = 1,000,000 poisha
        val openingPoisha = CurrencyFormatter.parseTakaToPoisha("10000.00")
        assertEquals(1000000L, openingPoisha)

        // Income of 500.50 BDT
        val incomePoisha = CurrencyFormatter.parseTakaToPoisha("500.50")
        assertEquals(50050L, incomePoisha)

        // Expense of 250.25 BDT
        val expensePoisha = CurrencyFormatter.parseTakaToPoisha("250.25")
        assertEquals(25025L, expensePoisha)

        val balance = openingPoisha + incomePoisha - expensePoisha
        assertEquals(1025025L, balance)
        assertEquals("৳ 10,250.25", CurrencyFormatter.formatTaka(balance))
    }
}
