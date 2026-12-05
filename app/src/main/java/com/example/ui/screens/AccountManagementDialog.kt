package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.ui.components.AccountIconBadge
import com.example.ui.theme.ExpenseRed
import com.example.util.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManagementDialog(
    account: Account? = null,
    onDismiss: () -> Unit,
    onSave: (Account) -> Unit,
    onDelete: ((Account) -> Unit)? = null
) {
    var name by remember { mutableStateOf(account?.name ?: "") }
    var selectedType by remember { mutableStateOf(account?.type ?: AccountType.BANK) }
    var accountNumber by remember { mutableStateOf(account?.accountNumber ?: "") }
    var openingBalanceInput by remember {
        mutableStateOf(if (account != null) CurrencyFormatter.poishaToTakaString(account.initialBalancePoisha) else "0")
    }

    var typeDropdownExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (account != null) "Edit Account" else "Add New Account",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Account Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name") },
                    placeholder = { Text("e.g. City Bank, bKash Personal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("account_name_field"),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Account Type Dropdown
                ExposedDropdownMenuBox(
                    expanded = typeDropdownExpanded,
                    onExpandedChange = { typeDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Account Type") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeDropdownExpanded) },
                        leadingIcon = {
                            val iconKey = when {
                                selectedType.contains("bkash", true) -> "bkash"
                                selectedType.contains("rocket", true) -> "rocket"
                                selectedType.contains("nagad", true) -> "nagad"
                                selectedType.contains("cash", true) -> "cash"
                                else -> "bank"
                            }
                            AccountIconBadge(accountType = selectedType, iconKey = iconKey, sizeDp = 26)
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = typeDropdownExpanded,
                        onDismissRequest = { typeDropdownExpanded = false }
                    ) {
                        AccountType.allTypes.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type) },
                                onClick = {
                                    selectedType = type
                                    typeDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Opening Balance
                OutlinedTextField(
                    value = openingBalanceInput,
                    onValueChange = { openingBalanceInput = it },
                    label = { Text("Initial / Opening Balance (৳)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("opening_balance_field"),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Optional Account Number / Nickname (masked in UI)
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it },
                    label = { Text("Account Number / Nickname (Optional)") },
                    placeholder = { Text("e.g. 01712345678 or AC-9843") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("account_number_field"),
                    shape = RoundedCornerShape(12.dp)
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = ExpenseRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMessage = "Account name cannot be empty"
                        return@Button
                    }
                    val openingPoisha = CurrencyFormatter.parseTakaToPoisha(openingBalanceInput)
                    val iconKey = when {
                        selectedType.contains("bkash", true) -> "bkash"
                        selectedType.contains("rocket", true) -> "rocket"
                        selectedType.contains("nagad", true) -> "nagad"
                        selectedType.contains("cash", true) -> "cash"
                        selectedType.contains("card", true) -> "card"
                        else -> "bank"
                    }
                    val brandColor = when (iconKey) {
                        "bkash" -> "#E11D48"
                        "rocket" -> "#8B5CF6"
                        "nagad" -> "#EA580C"
                        "cash" -> "#10B981"
                        else -> "#0284C7"
                    }

                    val updatedAccount = (account ?: Account(name = "", type = selectedType)).copy(
                        name = name.trim(),
                        type = selectedType,
                        accountNumber = accountNumber.trim(),
                        initialBalancePoisha = openingPoisha,
                        iconKey = iconKey,
                        colorHex = brandColor
                    )
                    onSave(updatedAccount)
                },
                modifier = Modifier.testTag("save_account_button")
            ) {
                Text("Save Account")
            }
        },
        dismissButton = {
            Row {
                if (account != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(account) },
                        modifier = Modifier.testTag("delete_account_button")
                    ) {
                        Text("Delete", color = ExpenseRed)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
