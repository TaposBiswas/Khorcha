package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Account
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferCyan
import com.example.util.CurrencyFormatter
import com.example.util.DateUtils

fun getAccountIconAndColor(type: String, iconKey: String): Pair<ImageVector, Color> {
    return when {
        iconKey.equals("bkash", true) || type.contains("bkash", true) -> {
            Pair(Icons.Default.PhoneAndroid, Color(0xFFE11D48)) // bKash official brand crimson
        }
        iconKey.equals("rocket", true) || type.contains("rocket", true) -> {
            Pair(Icons.Default.PhoneAndroid, Color(0xFF8B5CF6)) // Rocket violet
        }
        iconKey.equals("nagad", true) || type.contains("nagad", true) -> {
            Pair(Icons.Default.PhoneAndroid, Color(0xFFEA580C)) // Nagad warm orange
        }
        iconKey.equals("cash", true) || type.contains("cash", true) -> {
            Pair(Icons.Default.Payments, Color(0xFF10B981)) // Emerald Cash
        }
        iconKey.equals("card", true) || type.contains("card", true) -> {
            Pair(Icons.Default.CreditCard, Color(0xFF3B82F6))
        }
        else -> {
            Pair(Icons.Default.AccountBalance, Color(0xFF0284C7)) // Bank blue
        }
    }
}

fun getCategoryIcon(key: String, name: String): ImageVector {
    val lower = (key + " " + name).lowercase()
    return when {
        lower.contains("food") || lower.contains("groc") || lower.contains("tea") -> Icons.Default.Fastfood
        lower.contains("home") || lower.contains("house") || lower.contains("rent") -> Icons.Default.Home
        lower.contains("transport") || lower.contains("travel") || lower.contains("commute") -> Icons.Default.DirectionsCar
        lower.contains("shop") || lower.contains("cloth") || lower.contains("personal") -> Icons.Default.ShoppingBag
        lower.contains("phone") || lower.contains("recharge") || lower.contains("comm") -> Icons.Default.PhoneAndroid
        lower.contains("salary") || lower.contains("work") || lower.contains("freelance") -> Icons.Default.Work
        lower.contains("school") || lower.contains("edu") || lower.contains("tuition") -> Icons.Default.School
        lower.contains("money") || lower.contains("bank") || lower.contains("charge") -> Icons.Default.AccountBalanceWallet
        else -> Icons.Default.Category
    }
}

@Composable
fun AccountIconBadge(
    accountType: String,
    iconKey: String,
    modifier: Modifier = Modifier,
    sizeDp: Int = 40
) {
    val (icon, brandColor) = getAccountIconAndColor(accountType, iconKey)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(brandColor.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = accountType,
            tint = brandColor,
            modifier = Modifier.size((sizeDp * 0.55).dp)
        )
    }
}

@Composable
fun CategoryIconBadge(
    category: String,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    sizeDp: Int = 40
) {
    val icon = getCategoryIcon("", category)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category,
            tint = color,
            modifier = Modifier.size((sizeDp * 0.55).dp)
        )
    }
}

@Composable
fun TransactionRow(
    transaction: TransactionItem,
    accountMap: Map<Long, Account>,
    hideBalance: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("tx_row_${transaction.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Type badge
            when (transaction.type) {
                TransactionType.EXPENSE -> {
                    CategoryIconBadge(
                        category = transaction.category,
                        color = ExpenseRed,
                        sizeDp = 44
                    )
                }
                TransactionType.INCOME -> {
                    CategoryIconBadge(
                        category = transaction.category,
                        color = IncomeGreen,
                        sizeDp = 44
                    )
                }
                TransactionType.TRANSFER -> {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TransferCyan.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Transfer",
                            tint = TransferCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Transaction Details
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = transaction.category,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    transaction.subcategory?.let { sub ->
                        Text(
                            text = " • $sub",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Account & Recipient
                val accountDesc = when (transaction.type) {
                    TransactionType.EXPENSE -> accountMap[transaction.fromAccountId]?.name ?: "Account"
                    TransactionType.INCOME -> accountMap[transaction.toAccountId]?.name ?: "Account"
                    TransactionType.TRANSFER -> {
                        val from = accountMap[transaction.fromAccountId]?.name ?: "From"
                        val to = accountMap[transaction.toAccountId]?.name ?: "To"
                        "$from ➔ $to"
                    }
                }

                val secondaryText = buildString {
                    append(accountDesc)
                    if (transaction.merchantOrRecipient.isNotBlank()) {
                        append(" • ")
                        append(transaction.merchantOrRecipient)
                    }
                }

                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = DateUtils.formatTime(transaction.date),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Amount and Action
            Column(horizontalAlignment = Alignment.End) {
                val (amtColor, prefix) = when (transaction.type) {
                    TransactionType.EXPENSE -> Pair(ExpenseRed, "-")
                    TransactionType.INCOME -> Pair(IncomeGreen, "+")
                    TransactionType.TRANSFER -> Pair(TransferCyan, "⇄ ")
                }

                val amountStr = if (hideBalance) {
                    "৳ ••••••"
                } else {
                    val formatted = CurrencyFormatter.formatTaka(transaction.amountPoisha, showDecimals = true)
                    if (transaction.type == TransactionType.TRANSFER) formatted else "$prefix$formatted"
                }

                Text(
                    text = amountStr,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = amtColor
                )

                if (transaction.feePoisha > 0) {
                    Text(
                        text = "Fee: " + CurrencyFormatter.formatTaka(transaction.feePoisha, showDecimals = true),
                        style = MaterialTheme.typography.labelSmall,
                        color = ExpenseRed.copy(alpha = 0.8f)
                    )
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("edit_tx_${transaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit transaction",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("delete_tx_${transaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete transaction",
                            tint = ExpenseRed.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String = "Delete Transaction?",
    message: String = "Are you sure you want to delete this record? Account balance will be recalculated accordingly.",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = { Text(text = message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(text = "Delete", color = ExpenseRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_button")
            ) {
                Text(text = "Cancel")
            }
        }
    )
}

@Composable
fun EmptyStateCard(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Payments,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.size(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.size(12.dp))
                TextButton(onClick = onAction) {
                    Text(text = actionLabel, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
