package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.ui.theme.ExpenseRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryManagementDialog(
    category: CategoryItem? = null,
    onDismiss: () -> Unit,
    onSave: (CategoryItem) -> Unit,
    onDelete: ((CategoryItem) -> Unit)? = null
) {
    var name by remember { mutableStateOf(category?.name ?: "") }
    var kind by remember { mutableStateOf(category?.kind ?: CategoryKind.EXPENSE) }
    val subcategories = remember {
        mutableStateListOf<String>().apply {
            category?.getSubcategories()?.let { addAll(it) }
        }
    }
    var newSubcategoryInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun addSubcategory() {
        val trimmed = newSubcategoryInput.trim()
        if (trimmed.isNotBlank()) {
            if (!subcategories.any { it.equals(trimmed, ignoreCase = true) }) {
                subcategories.add(trimmed)
            }
            newSubcategoryInput = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (category != null) "Edit Category & Subcategories" else "Add Custom Category",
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
                // Kind selection
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = kind == CategoryKind.EXPENSE,
                        onClick = { kind = CategoryKind.EXPENSE },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Expense")
                    }
                    SegmentedButton(
                        selected = kind == CategoryKind.INCOME,
                        onClick = { kind = CategoryKind.INCOME },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Income")
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Freelance Client, Gym & Fitness") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_field"),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Subcategories Header
                Text(
                    text = "Subcategories (${subcategories.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Add specific items like Vegetables, Fish, Mobile Data, Rickshaw",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Subcategory Add Field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newSubcategoryInput,
                        onValueChange = { newSubcategoryInput = it },
                        placeholder = { Text("Add subcategory...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_subcategory_field"),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            if (newSubcategoryInput.isNotBlank()) {
                                IconButton(onClick = { addSubcategory() }) {
                                    Icon(Icons.Default.Add, contentDescription = "Add subcategory", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { addSubcategory() },
                        enabled = newSubcategoryInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Add")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // FlowRow of Subcategory Chips
                if (subcategories.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subcategories.forEach { sub ->
                            InputChip(
                                selected = false,
                                onClick = {},
                                label = { Text(sub) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { subcategories.remove(sub) },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove $sub", modifier = Modifier.size(14.dp))
                                    }
                                }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "No subcategories added yet. Type above to add one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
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
                        errorMessage = "Category name cannot be empty"
                        return@Button
                    }
                    if (newSubcategoryInput.isNotBlank()) {
                        addSubcategory()
                    }
                    val updated = (category ?: CategoryItem(
                        kind = kind,
                        name = "",
                        isCustom = true
                    )).copy(
                        name = name.trim(),
                        kind = kind,
                        subcategoriesRaw = CategoryItem.encodeSubcategories(subcategories),
                        isCustom = category?.isCustom ?: true
                    )
                    onSave(updated)
                },
                modifier = Modifier.testTag("save_category_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (category != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(category) },
                        colors = ButtonDefaults.textButtonColors(contentColor = ExpenseRed)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
