package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Account
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.ui.components.AccountIconBadge
import com.example.ui.components.CategoryIconBadge
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferCyan
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.CurrencyFormatter
import com.example.util.DateUtils
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionDialog(
    initialType: TransactionType = TransactionType.EXPENSE,
    editingItem: TransactionItem? = null,
    accounts: List<Account>,
    categories: List<CategoryItem>,
    onDismiss: () -> Unit,
    onSaveExpense: (id: Long, amount: Long, category: String, subcategory: String?, accountId: Long, date: Long, desc: String, merchant: String) -> Unit,
    onSaveIncome: (id: Long, amount: Long, category: String, accountId: Long, date: Long, desc: String, source: String) -> Unit,
    onSaveTransfer: (id: Long, amount: Long, fee: Long, fromId: Long, toId: Long, date: Long, notes: String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var currentType by remember { mutableStateOf(editingItem?.type ?: initialType) }
    var amountInput by remember {
        mutableStateOf(if (editingItem != null) CurrencyFormatter.poishaToTakaString(editingItem.amountPoisha) else "")
    }
    var feeInput by remember {
        mutableStateOf(if (editingItem != null && editingItem.feePoisha > 0) CurrencyFormatter.poishaToTakaString(editingItem.feePoisha) else "")
    }

    val defaultExpenseCategory = categories.firstOrNull { it.kind == CategoryKind.EXPENSE }?.name ?: "Food and Groceries"
    val defaultIncomeCategory = categories.firstOrNull { it.kind == CategoryKind.INCOME }?.name ?: "Salary"

    var selectedCategory by remember {
        mutableStateOf(editingItem?.category ?: if (currentType == TransactionType.INCOME) defaultIncomeCategory else defaultExpenseCategory)
    }
    var selectedSubcategory by remember { mutableStateOf(editingItem?.subcategory) }
    var customCategoryText by remember { mutableStateOf("") }
    var isCustomCategoryMode by remember { mutableStateOf(false) }

    val defaultFromAcc = editingItem?.fromAccountId ?: accounts.firstOrNull()?.id ?: 0L
    val defaultToAcc = editingItem?.toAccountId ?: accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id ?: 0L

    var selectedFromAccountId by remember { mutableStateOf(defaultFromAcc) }
    var selectedToAccountId by remember { mutableStateOf(defaultToAcc) }

    var descriptionText by remember { mutableStateOf(editingItem?.description ?: "") }
    var merchantOrSourceText by remember { mutableStateOf(editingItem?.merchantOrRecipient ?: "") }

    var selectedDateMillis by remember { mutableStateOf(editingItem?.date ?: System.currentTimeMillis()) }

    var isSubcategoryExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
                .testTag("add_transaction_bottom_sheet")
        ) {
            // Header with Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingItem != null) "Edit Transaction" else "Record Entry",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Type Selector Segmented Row (only if not editing)
            if (editingItem == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(4.dp)
                ) {
                    TransactionType.entries.forEach { type ->
                        val isSelected = currentType == type
                        val (bgColor, textColor) = when (type) {
                            TransactionType.EXPENSE -> Pair(ExpenseRed, Color.White)
                            TransactionType.INCOME -> Pair(IncomeGreen, Color.White)
                            TransactionType.TRANSFER -> Pair(TransferCyan, Color.White)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) bgColor else Color.Transparent)
                                .clickable {
                                    currentType = type
                                    if (type == TransactionType.INCOME) {
                                        selectedCategory = defaultIncomeCategory
                                    } else if (type == TransactionType.EXPENSE) {
                                        selectedCategory = defaultExpenseCategory
                                    }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = type.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) textColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Big Amount Input
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "৳",
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = when (currentType) {
                            TransactionType.EXPENSE -> ExpenseRed
                            TransactionType.INCOME -> IncomeGreen
                            TransactionType.TRANSFER -> TransferCyan
                        }
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("amount_input_field"),
                        placeholder = { Text("0.00", style = MaterialTheme.typography.headlineMedium) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Optional Transfer Fee if type is TRANSFER
            if (currentType == TransactionType.TRANSFER) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = feeInput,
                    onValueChange = { feeInput = it },
                    modifier = Modifier.fillMaxWidth().testTag("transfer_fee_input"),
                    label = { Text("Transfer Fee (Optional ৳)") },
                    placeholder = { Text("e.g. 10.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Account Selectors
            if (currentType == TransactionType.EXPENSE) {
                Text(
                    text = "Payment Account",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                AccountDropdownSelector(
                    accounts = accounts,
                    selectedId = selectedFromAccountId,
                    onSelect = { selectedFromAccountId = it }
                )
            } else if (currentType == TransactionType.INCOME) {
                Text(
                    text = "Destination Account",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                AccountDropdownSelector(
                    accounts = accounts,
                    selectedId = selectedToAccountId,
                    onSelect = { selectedToAccountId = it }
                )
            } else {
                // Transfer: Source and Destination
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "From Account", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AccountDropdownSelector(
                            accounts = accounts,
                            selectedId = selectedFromAccountId,
                            onSelect = { selectedFromAccountId = it }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "To Account", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AccountDropdownSelector(
                            accounts = accounts,
                            selectedId = selectedToAccountId,
                            onSelect = { selectedToAccountId = it }
                        )
                    }
                }
            }

            // Categories (for Expense and Income)
            if (currentType != TransactionType.TRANSFER) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { isCustomCategoryMode = !isCustomCategoryMode }) {
                        Text(
                            text = if (isCustomCategoryMode) "Choose standard" else "+ Other / Custom",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (isCustomCategoryMode) {
                    OutlinedTextField(
                        value = customCategoryText,
                        onValueChange = {
                            customCategoryText = it
                            selectedCategory = it
                        },
                        modifier = Modifier.fillMaxWidth().testTag("custom_category_input"),
                        placeholder = { Text("Enter custom category name") },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                } else {
                    val relevantCategories = categories.filter {
                        if (currentType == TransactionType.EXPENSE) it.kind == CategoryKind.EXPENSE else it.kind == CategoryKind.INCOME
                    }

                    CategoryDropdownSelector(
                        categories = relevantCategories,
                        selectedName = selectedCategory,
                        onSelect = { cat ->
                            selectedCategory = cat.name
                            selectedSubcategory = null
                            isSubcategoryExpanded = false
                        }
                    )

                    // Subcategories for Expense
                    if (currentType == TransactionType.EXPENSE) {
                        val activeCategoryItem = categories.firstOrNull { it.name == selectedCategory }
                        val subs = activeCategoryItem?.getSubcategories() ?: emptyList()
                        if (subs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isSubcategoryExpanded = !isSubcategoryExpanded }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Subcategory: ${selectedSubcategory ?: "(Optional)"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = if (isSubcategoryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }

                            AnimatedVisibility(visible = isSubcategoryExpanded) {
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    subs.chunked(3).forEach { chunk ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            chunk.forEach { sub ->
                                                FilterChip(
                                                    selected = selectedSubcategory == sub,
                                                    onClick = {
                                                        selectedSubcategory = if (selectedSubcategory == sub) null else sub
                                                    },
                                                    label = { Text(sub, style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Merchant or Recipient / Source
            if (currentType != TransactionType.TRANSFER) {
                OutlinedTextField(
                    value = merchantOrSourceText,
                    onValueChange = { merchantOrSourceText = it },
                    modifier = Modifier.fillMaxWidth().testTag("merchant_source_input"),
                    label = {
                        Text(if (currentType == TransactionType.EXPENSE) "Merchant / Recipient (Optional)" else "Source / Sender (Optional)")
                    },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Description / Notes
            OutlinedTextField(
                value = descriptionText,
                onValueChange = { descriptionText = it },
                modifier = Modifier.fillMaxWidth().testTag("description_notes_input"),
                label = { Text("Description / Notes (Optional)") },
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Date & Time Picker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .clickable {
                        val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                cal.set(Calendar.YEAR, year)
                                cal.set(Calendar.MONTH, month)
                                cal.set(Calendar.DAY_OF_MONTH, day)
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        cal.set(Calendar.HOUR_OF_DAY, hour)
                                        cal.set(Calendar.MINUTE, minute)
                                        selectedDateMillis = cal.timeInMillis
                                    },
                                    cal.get(Calendar.HOUR_OF_DAY),
                                    cal.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, contentDescription = "Date", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Date & Time", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = DateUtils.formatDateTime(selectedDateMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ExpenseRed
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Submit Button
            Button(
                onClick = {
                    val amountPoisha = CurrencyFormatter.parseTakaToPoisha(amountInput)
                    if (amountPoisha <= 0) {
                        errorMessage = "Please enter an amount greater than 0"
                        return@Button
                    }
                    if (currentType == TransactionType.TRANSFER && selectedFromAccountId == selectedToAccountId) {
                        errorMessage = "Source and destination accounts must be different"
                        return@Button
                    }

                    val finalCategory = if (isCustomCategoryMode && customCategoryText.isNotBlank()) {
                        customCategoryText.trim()
                    } else {
                        selectedCategory
                    }

                    val id = editingItem?.id ?: 0L

                    when (currentType) {
                        TransactionType.EXPENSE -> {
                            onSaveExpense(
                                id,
                                amountPoisha,
                                finalCategory,
                                selectedSubcategory,
                                selectedFromAccountId,
                                selectedDateMillis,
                                descriptionText.trim(),
                                merchantOrSourceText.trim()
                            )
                        }
                        TransactionType.INCOME -> {
                            onSaveIncome(
                                id,
                                amountPoisha,
                                finalCategory,
                                selectedToAccountId,
                                selectedDateMillis,
                                descriptionText.trim(),
                                merchantOrSourceText.trim()
                            )
                        }
                        TransactionType.TRANSFER -> {
                            val feePoisha = CurrencyFormatter.parseTakaToPoisha(feeInput)
                            onSaveTransfer(
                                id,
                                amountPoisha,
                                feePoisha,
                                selectedFromAccountId,
                                selectedToAccountId,
                                selectedDateMillis,
                                descriptionText.trim()
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_transaction_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when (currentType) {
                        TransactionType.EXPENSE -> ExpenseRed
                        TransactionType.INCOME -> IncomeGreen
                        TransactionType.TRANSFER -> TransferCyan
                    }
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (editingItem != null) "Update Record" else "Save Entry",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountDropdownSelector(
    accounts: List<Account>,
    selectedId: Long,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedAcc = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedAcc?.name ?: "Select Account",
            onValueChange = {},
            readOnly = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            leadingIcon = {
                selectedAcc?.let {
                    AccountIconBadge(accountType = it.type, iconKey = it.iconKey, sizeDp = 28)
                }
            },
            shape = RoundedCornerShape(12.dp)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            accounts.forEach { acc ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AccountIconBadge(accountType = acc.type, iconKey = acc.iconKey, sizeDp = 24)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(acc.name)
                        }
                    },
                    onClick = {
                        onSelect(acc.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdownSelector(
    categories: List<CategoryItem>,
    selectedName: String,
    onSelect: (CategoryItem) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            leadingIcon = {
                CategoryIconBadge(category = selectedName, sizeDp = 28)
            },
            shape = RoundedCornerShape(12.dp)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            categories.forEach { cat ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryIconBadge(category = cat.name, sizeDp = 24)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(cat.name)
                        }
                    },
                    onClick = {
                        onSelect(cat)
                        expanded = false
                    }
                )
            }
        }
    }
}
