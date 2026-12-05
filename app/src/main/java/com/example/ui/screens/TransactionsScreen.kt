package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionRow
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.CurrencyFormatter
import com.example.util.DateUtils
import com.example.util.TimePeriod

@Composable
fun TransactionsScreen(
    viewModel: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    val allTransactions by viewModel.transactions.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filterType by viewModel.filterType.collectAsStateWithLifecycle()
    val filterAccountId by viewModel.filterAccountId.collectAsStateWithLifecycle()
    val filterPeriod by viewModel.filterPeriod.collectAsStateWithLifecycle()
    val transactionToDelete by viewModel.transactionToDelete.collectAsStateWithLifecycle()

    val accountMap = accounts.associateBy { it.id }

    // Filter transactions
    val filteredList = allTransactions.filter { tx ->
        // Query match
        val matchesQuery = searchQuery.isBlank() ||
                tx.category.contains(searchQuery, ignoreCase = true) ||
                (tx.subcategory?.contains(searchQuery, ignoreCase = true) == true) ||
                tx.description.contains(searchQuery, ignoreCase = true) ||
                tx.merchantOrRecipient.contains(searchQuery, ignoreCase = true)

        // Type match
        val matchesType = filterType == null || tx.type == filterType

        // Account match
        val matchesAccount = filterAccountId == null ||
                tx.fromAccountId == filterAccountId ||
                tx.toAccountId == filterAccountId

        // Period match
        val range = DateUtils.getDateRange(filterPeriod)
        val matchesPeriod = tx.date in range.startMillis..range.endMillis

        matchesQuery && matchesType && matchesAccount && matchesPeriod
    }

    // Group by Day label
    val groupedByDay = filteredList.groupBy { DateUtils.getDayLabel(it.date) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("transactions_screen")
    ) {
        // Search Bar
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.searchQuery.value = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_transactions_input"),
                placeholder = { Text("Search description, category, merchant...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }

        // Filter Chips Row: Type filters
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = filterType == null,
                    onClick = { viewModel.filterType.value = null },
                    label = { Text("All Types") }
                )
            }
            item {
                FilterChip(
                    selected = filterType == TransactionType.EXPENSE,
                    onClick = {
                        viewModel.filterType.value = if (filterType == TransactionType.EXPENSE) null else TransactionType.EXPENSE
                    },
                    label = { Text("Expenses") }
                )
            }
            item {
                FilterChip(
                    selected = filterType == TransactionType.INCOME,
                    onClick = {
                        viewModel.filterType.value = if (filterType == TransactionType.INCOME) null else TransactionType.INCOME
                    },
                    label = { Text("Income") }
                )
            }
            item {
                FilterChip(
                    selected = filterType == TransactionType.TRANSFER,
                    onClick = {
                        viewModel.filterType.value = if (filterType == TransactionType.TRANSFER) null else TransactionType.TRANSFER
                    },
                    label = { Text("Transfers") }
                )
            }
        }

        // Period filter chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val periods = listOf(
                TimePeriod.ALL_TIME,
                TimePeriod.TODAY,
                TimePeriod.THIS_WEEK,
                TimePeriod.THIS_MONTH,
                TimePeriod.LAST_MONTH,
                TimePeriod.THIS_YEAR
            )
            items(periods) { p ->
                FilterChip(
                    selected = filterPeriod == p,
                    onClick = { viewModel.filterPeriod.value = p },
                    label = { Text(p.label) }
                )
            }
        }

        // Transactions List with Date Grouping and Daily Subtotals
        if (filteredList.isEmpty()) {
            EmptyStateCard(
                message = if (allTransactions.isEmpty()) "No transactions found. Start recording income and expenses!"
                else "No transactions match your search/filters.",
                actionLabel = if (allTransactions.isNotEmpty()) "Clear Filters" else null,
                onAction = {
                    viewModel.searchQuery.value = ""
                    viewModel.filterType.value = null
                    viewModel.filterAccountId.value = null
                    viewModel.filterPeriod.value = TimePeriod.ALL_TIME
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("transactions_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)
            ) {
                groupedByDay.forEach { (dayLabel, txsForDay) ->
                    // Day Subtotal Header
                    item {
                        val dayExpense = txsForDay.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                                txsForDay.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
                        val dayIncome = txsForDay.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            Row {
                                if (dayExpense > 0) {
                                    Text(
                                        text = "-" + CurrencyFormatter.formatTaka(dayExpense, showDecimals = false),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ExpenseRed
                                    )
                                }
                                if (dayExpense > 0 && dayIncome > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                if (dayIncome > 0) {
                                    Text(
                                        text = "+" + CurrencyFormatter.formatTaka(dayIncome, showDecimals = false),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = IncomeGreen
                                    )
                                }
                            }
                        }
                    }

                    items(txsForDay) { tx ->
                        TransactionRow(
                            transaction = tx,
                            accountMap = accountMap,
                            hideBalance = settings.hideBalance,
                            onEdit = {
                                viewModel.editingTransaction.value = tx
                                when (tx.type) {
                                    TransactionType.EXPENSE -> viewModel.isAddExpenseOpen.value = true
                                    TransactionType.INCOME -> viewModel.isAddIncomeOpen.value = true
                                    TransactionType.TRANSFER -> viewModel.isTransferOpen.value = true
                                }
                            },
                            onDelete = {
                                viewModel.transactionToDelete.value = tx
                            }
                        )
                    }
                }
            }
        }
    }

    // Confirmation dialog
    transactionToDelete?.let { tx ->
        ConfirmDeleteDialog(
            title = "Delete ${tx.type.name.lowercase().replaceFirstChar { it.uppercase() }}?",
            message = "Are you sure you want to delete this ${CurrencyFormatter.formatTaka(tx.amountPoisha)} record? Your account balance will be updated automatically.",
            onConfirm = { viewModel.deleteTransaction(tx) },
            onDismiss = { viewModel.transactionToDelete.value = null }
        )
    }
}
