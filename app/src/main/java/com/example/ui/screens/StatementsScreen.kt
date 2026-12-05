package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Account
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.ui.components.AccountIconBadge
import com.example.ui.components.CategoryIconBadge
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferCyan
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.CsvExporter
import com.example.util.CurrencyFormatter
import com.example.util.DateUtils
import com.example.util.ExcelExporter
import com.example.util.PdfExporter
import com.example.util.TimePeriod
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun StatementsScreen(
    viewModel: FinanceViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val accountBalances by viewModel.accountBalances.collectAsStateWithLifecycle()

    // Period & Custom Date Range States
    var selectedPeriod by remember { mutableStateOf(TimePeriod.THIS_MONTH) }
    var customStartDate by remember {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf(cal.timeInMillis)
    }
    var customEndDate by remember {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        mutableStateOf(cal.timeInMillis)
    }

    // Customized Filter States: Account, Transaction Type
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var selectedType by remember { mutableStateOf<TransactionType?>(null) }

    val accountMap = remember(accounts) { accounts.associateBy { it.id } }

    // Date Range calculation
    val range = remember(selectedPeriod, customStartDate, customEndDate) {
        if (selectedPeriod == TimePeriod.CUSTOM) {
            DateUtils.getDateRange(selectedPeriod, customStartDate, customEndDate)
        } else {
            DateUtils.getDateRange(selectedPeriod)
        }
    }

    // Filter transactions based on date, account, and type
    val filteredTransactions = remember(
        transactions,
        range,
        selectedAccountId,
        selectedType
    ) {
        transactions.filter { tx ->
            // Date filter
            val inDate = tx.date in range.startMillis..range.endMillis
            if (!inDate) return@filter false

            // Account filter
            if (selectedAccountId != null) {
                val matchesAcc = when (tx.type) {
                    TransactionType.EXPENSE -> tx.fromAccountId == selectedAccountId
                    TransactionType.INCOME -> tx.toAccountId == selectedAccountId
                    TransactionType.TRANSFER -> tx.fromAccountId == selectedAccountId || tx.toAccountId == selectedAccountId
                }
                if (!matchesAcc) return@filter false
            }

            // Type filter
            if (selectedType != null && tx.type != selectedType) {
                return@filter false
            }

            true
        }.sortedByDescending { it.date }
    }

    // Summary calculations
    val periodExpenses = filteredTransactions.filter { it.type == TransactionType.EXPENSE }
    val periodIncomes = filteredTransactions.filter { it.type == TransactionType.INCOME }
    val periodTransfers = filteredTransactions.filter { it.type == TransactionType.TRANSFER }

    val totalIncome = periodIncomes.sumOf { it.amountPoisha }
    val totalExpense = periodExpenses.sumOf { it.amountPoisha } + periodTransfers.sumOf { it.feePoisha }
    val netFlow = totalIncome - totalExpense

    // Calculate approximate opening balance
    val priorTransactions = transactions.filter { it.date < range.startMillis }
    val relevantAccounts = if (selectedAccountId != null) {
        accounts.filter { it.id == selectedAccountId }
    } else {
        accounts.filter { it.isActive }
    }
    val initialBalanceSum = relevantAccounts.sumOf { it.initialBalancePoisha }
    var openingBal = initialBalanceSum
    for (ptx in priorTransactions) {
        if (selectedAccountId == null || ptx.fromAccountId == selectedAccountId || ptx.toAccountId == selectedAccountId) {
            when (ptx.type) {
                TransactionType.EXPENSE -> {
                    if (selectedAccountId == null || ptx.fromAccountId == selectedAccountId) {
                        openingBal -= ptx.amountPoisha
                    }
                }
                TransactionType.INCOME -> {
                    if (selectedAccountId == null || ptx.toAccountId == selectedAccountId) {
                        openingBal += ptx.amountPoisha
                    }
                }
                TransactionType.TRANSFER -> {
                    if (selectedAccountId == null) {
                        openingBal -= ptx.feePoisha
                    } else if (ptx.fromAccountId == selectedAccountId) {
                        openingBal -= (ptx.amountPoisha + ptx.feePoisha)
                    } else if (ptx.toAccountId == selectedAccountId) {
                        openingBal += ptx.amountPoisha
                    }
                }
            }
        }
    }
    val closingBal = openingBal + netFlow

    // Custom Report Title
    val reportTitleLabel = remember(selectedPeriod, range, selectedAccountId, selectedType) {
        val datePart = if (selectedPeriod == TimePeriod.CUSTOM) {
            "${DateUtils.formatStandardDate(range.startMillis)} - ${DateUtils.formatStandardDate(range.endMillis)}"
        } else {
            selectedPeriod.label
        }
        val accPart = if (selectedAccountId != null) " • ${accountMap[selectedAccountId]?.name ?: "Account"}" else ""
        val typePart = when (selectedType) {
            TransactionType.EXPENSE -> " (Expenses)"
            TransactionType.INCOME -> " (Income)"
            TransactionType.TRANSFER -> " (Transfers)"
            null -> ""
        }
        "$datePart$accPart$typePart"
    }

    // Group transactions by day
    // Day format includes day of week name: "Sunday, 25 October 2026"
    val dayFormat = remember { SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US) }
    val dayKeyFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    data class DayGroup(
        val dayKey: String,
        val formattedTitle: String,
        val dayMillis: Long,
        val items: List<TransactionItem>,
        val dayExpensePoisha: Long,
        val dayIncomePoisha: Long
    )

    val groupedByDay = remember(filteredTransactions) {
        val map = linkedMapOf<String, MutableList<TransactionItem>>()
        for (tx in filteredTransactions) {
            val key = dayKeyFormat.format(tx.date)
            map.getOrPut(key) { mutableListOf() }.add(tx)
        }
        map.map { (key, txs) ->
            val firstDate = txs.first().date
            val dayTitle = dayFormat.format(firstDate)
            val dayExp = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                    txs.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
            val dayInc = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
            DayGroup(
                dayKey = key,
                formattedTitle = dayTitle,
                dayMillis = firstDate,
                items = txs,
                dayExpensePoisha = dayExp,
                dayIncomePoisha = dayInc
            )
        }
    }

    fun shareExportedFile(file: File, mimeType: String, subject: String) {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Save or Share Statement"))
        } catch (e: Exception) {
            Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("statements_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Title & Description
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = "Financial Statements & Reports",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Custom date range, account-wise breakdown & exportable statements",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section: Period Filter Options
        item {
            val periodOptions = listOf(
                TimePeriod.THIS_MONTH,
                TimePeriod.LAST_MONTH,
                TimePeriod.THIS_WEEK,
                TimePeriod.LAST_WEEK,
                TimePeriod.THIS_YEAR,
                TimePeriod.LAST_YEAR,
                TimePeriod.ALL_TIME,
                TimePeriod.CUSTOM
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(periodOptions) { p ->
                    FilterChip(
                        selected = selectedPeriod == p,
                        onClick = { selectedPeriod = p },
                        label = { Text(p.label) },
                        leadingIcon = if (p == TimePeriod.CUSTOM) {
                            { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }
        }

        // Custom Date Range Picker (From Date & To Date)
        if (selectedPeriod == TimePeriod.CUSTOM) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "CUSTOM REPORT DATE RANGE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // From Date Button
                            OutlinedButton(
                                onClick = {
                                    val cal = Calendar.getInstance().apply { timeInMillis = customStartDate }
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            val c = Calendar.getInstance().apply {
                                                set(y, m, d, 0, 0, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            customStartDate = c.timeInMillis
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text("From Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = DateUtils.formatStandardDate(customStartDate),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // To Date Button
                            OutlinedButton(
                                onClick = {
                                    val cal = Calendar.getInstance().apply { timeInMillis = customEndDate }
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            val c = Calendar.getInstance().apply {
                                                set(y, m, d, 23, 59, 59)
                                                set(Calendar.MILLISECOND, 999)
                                            }
                                            customEndDate = c.timeInMillis
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text("To Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = DateUtils.formatStandardDate(customEndDate),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Customized Filters (Account & Flow Type)
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                // Account Filters
                Text(
                    text = "FILTER BY ACCOUNT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 4.dp)
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = { selectedAccountId = null },
                            label = { Text("All Accounts") }
                        )
                    }
                    items(accounts.filter { it.isActive }) { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = {
                                selectedAccountId = if (selectedAccountId == acc.id) null else acc.id
                            },
                            label = { Text(acc.name) },
                            leadingIcon = {
                                AccountIconBadge(accountType = acc.type, iconKey = acc.iconKey, sizeDp = 18)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Transaction Type Filters (All, Expense Only, Income Only, Transfers)
                Text(
                    text = "FILTER BY TYPE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedType == null,
                            onClick = { selectedType = null },
                            label = { Text("All Types") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedType == TransactionType.EXPENSE,
                            onClick = { selectedType = if (selectedType == TransactionType.EXPENSE) null else TransactionType.EXPENSE },
                            label = { Text("Expenses Only") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ExpenseRed.copy(alpha = 0.2f),
                                selectedLabelColor = ExpenseRed
                            )
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedType == TransactionType.INCOME,
                            onClick = { selectedType = if (selectedType == TransactionType.INCOME) null else TransactionType.INCOME },
                            label = { Text("Income Only") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IncomeGreen.copy(alpha = 0.2f),
                                selectedLabelColor = IncomeGreen
                            )
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedType == TransactionType.TRANSFER,
                            onClick = { selectedType = if (selectedType == TransactionType.TRANSFER) null else TransactionType.TRANSFER },
                            label = { Text("Transfers Only") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TransferCyan.copy(alpha = 0.2f),
                                selectedLabelColor = TransferCyan
                            )
                        )
                    }
                }
            }
        }

        // Export Actions Panel
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "EXPORT STATEMENT (${filteredTransactions.size} ENTRIES)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Primary Action: A4 Bank Statement PDF
                    Button(
                        onClick = {
                            val pdfFile = PdfExporter.exportToPdf(
                                context = context,
                                periodLabel = reportTitleLabel,
                                openingBalancePoisha = openingBal,
                                totalIncomePoisha = totalIncome,
                                totalExpensePoisha = totalExpense,
                                netFlowPoisha = netFlow,
                                closingBalancePoisha = closingBal,
                                accounts = relevantAccounts,
                                accountBalances = accountBalances,
                                transactions = filteredTransactions,
                                accountMap = accountMap
                            )
                            shareExportedFile(
                                file = pdfFile,
                                mimeType = "application/pdf",
                                subject = "Khorcha Statement - $reportTitleLabel"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_pdf_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Download PDF Statement", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val xlsxFile = ExcelExporter.exportToExcel(
                                    context = context,
                                    periodLabel = reportTitleLabel,
                                    openingBalancePoisha = openingBal,
                                    totalIncomePoisha = totalIncome,
                                    totalExpensePoisha = totalExpense,
                                    netFlowPoisha = netFlow,
                                    closingBalancePoisha = closingBal,
                                    accounts = relevantAccounts,
                                    accountBalances = accountBalances,
                                    transactions = filteredTransactions,
                                    accountMap = accountMap
                                )
                                shareExportedFile(
                                    file = xlsxFile,
                                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    subject = "Khorcha Statement - $reportTitleLabel"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_excel_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Excel (.xlsx)", fontSize = 13.sp)
                        }

                        FilledTonalButton(
                            onClick = {
                                val csvFile = CsvExporter.exportTransactionsToCsv(
                                    context = context,
                                    transactions = filteredTransactions,
                                    accountMap = accountMap
                                )
                                shareExportedFile(
                                    file = csvFile,
                                    mimeType = "text/csv",
                                    subject = "Khorcha Transactions - $reportTitleLabel"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV File", fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            val templateFile = CsvExporter.generateBlankTemplateCsv(context)
                            shareExportedFile(
                                file = templateFile,
                                mimeType = "text/csv",
                                subject = "Khorcha Import Template"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_template_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Blank Import Template (.csv)")
                    }
                }
            }
        }

        // Summary Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STATEMENT SUMMARY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = reportTitleLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    StatementRowItem("Opening Balance", CurrencyFormatter.formatTaka(openingBal), isBold = false)
                    StatementRowItem("Total Income", CurrencyFormatter.formatTaka(totalIncome), color = IncomeGreen)
                    StatementRowItem("Total Expenses", CurrencyFormatter.formatTaka(totalExpense), color = ExpenseRed)
                    StatementRowItem(
                        "Net Cash Flow",
                        CurrencyFormatter.formatTaka(netFlow, showSign = true),
                        color = if (netFlow >= 0) IncomeGreen else ExpenseRed,
                        isBold = true
                    )
                    StatementRowItem("Closing Balance", CurrencyFormatter.formatTaka(closingBal), isBold = true)
                }
            }
        }

        // Legend: Highlighting Explanation
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF38433C))
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Expense > ৳500",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E3827))
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Income Entry",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // If no transactions in filtered period
        if (groupedByDay.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No Transactions Found",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No records match the selected date range and filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Grouped by Day List
            groupedByDay.forEach { dayGroup ->
                // Day Title Header:
                // User requirement: "in report day title in 2 size bigger and bold, and bg a bit more grayish color, annd and date name ( sunday or monday) in title"
                item(key = "day_header_${dayGroup.dayKey}") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF2B332E)) // Noticeable grayish container background
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dayGroup.formattedTitle, // e.g. "Sunday, 25 October 2026"
                                style = MaterialTheme.typography.titleLarge, // 2 sizes bigger
                                fontWeight = FontWeight.Bold, // Bold
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (dayGroup.dayExpensePoisha > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF3B2325))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "-${CurrencyFormatter.formatTaka(dayGroup.dayExpensePoisha)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ExpenseRed
                                    )
                                }
                            }
                        }
                    }
                }

                // Transactions for this day:
                // User requirement:
                // "any expense more than 500 in different sahdes of gray in report and income entry should be another sahde too"
                items(dayGroup.items, key = { "tx_${it.id}" }) { tx ->
                    val isHighExpense = tx.type == TransactionType.EXPENSE && tx.amountPoisha > 50000L // > 500 BDT
                    val isIncome = tx.type == TransactionType.INCOME
                    val isTransfer = tx.type == TransactionType.TRANSFER

                    // Background shade:
                    // High expense (> 500): prominent distinct gray shade (0xFF38433C)
                    // Normal expense: subtle dark gray (0xFF1E2420)
                    // Income: distinct tinted greenish-gray shade (0xFF1E3827)
                    // Transfer: subtle blue-gray shade (0xFF182933)
                    val rowBackgroundColor = when {
                        isHighExpense -> Color(0xFF38433C)
                        isIncome -> Color(0xFF1E3827)
                        isTransfer -> Color(0xFF182933)
                        else -> Color(0xFF1E2420)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 3.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = rowBackgroundColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Category Icon Badge
                            CategoryIconBadge(category = tx.category, sizeDp = 34)

                            Spacer(modifier = Modifier.width(12.dp))

                            // Details
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = tx.category,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!tx.subcategory.isNullOrBlank()) {
                                        Text(
                                            text = " • ${tx.subcategory}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.padding(top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Account tag
                                    val accName = when (tx.type) {
                                        TransactionType.EXPENSE -> accountMap[tx.fromAccountId]?.name ?: "Account"
                                        TransactionType.INCOME -> accountMap[tx.toAccountId]?.name ?: "Account"
                                        TransactionType.TRANSFER -> {
                                            val from = accountMap[tx.fromAccountId]?.name ?: "Acc"
                                            val to = accountMap[tx.toAccountId]?.name ?: "Acc"
                                            "$from → $to"
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = accName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (isHighExpense) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xFF4A554E))
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "> ৳500",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFFD54F)
                                            )
                                        }
                                    }

                                    if (tx.merchantOrRecipient.isNotBlank()) {
                                        Text(
                                            text = tx.merchantOrRecipient,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    } else if (tx.description.isNotBlank()) {
                                        Text(
                                            text = tx.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // Amount Column
                            val (amtColor, prefix) = when (tx.type) {
                                TransactionType.EXPENSE -> Pair(ExpenseRed, "-")
                                TransactionType.INCOME -> Pair(IncomeGreen, "+")
                                TransactionType.TRANSFER -> Pair(TransferCyan, "⇄")
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "$prefix${CurrencyFormatter.formatTaka(tx.amountPoisha)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = amtColor
                                )
                                val timeFormat = SimpleDateFormat("hh:mm a", Locale.US)
                                Text(
                                    text = timeFormat.format(tx.date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementRowItem(
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    isBold: Boolean = false,
    isSecondary: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (isSecondary) 2.dp else 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (isSecondary) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
            color = if (isSecondary) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (isSecondary) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = color
        )
    }
}
