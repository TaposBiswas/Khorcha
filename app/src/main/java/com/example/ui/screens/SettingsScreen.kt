package com.example.ui.screens

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseUser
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
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import com.example.ui.components.AccountIconBadge
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.SetPinDialog
import com.example.ui.components.VerifyPinDialog
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.BackupRestoreHelper
import com.example.util.CurrencyFormatter
import com.example.util.FullBackupData
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun SettingsScreen(
    viewModel: FinanceViewModel,
    onOpenAddAccount: () -> Unit,
    onOpenAddCategory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var showClearDataConfirm by remember { mutableStateOf(false) }
    var showImportPreviewDialog by remember { mutableStateOf(false) }
    var importedPreviewText by remember { mutableStateOf("") }
    var parsedImportRows by remember { mutableStateOf<List<com.example.util.ParsedCsvRow>>(emptyList()) }

    var showSetPinDialog by remember { mutableStateOf(false) }
    var showVerifyPinToDisableDialog by remember { mutableStateOf(false) }

    var showRestoreBackupConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestoreBackupData by remember { mutableStateOf<FullBackupData?>(null) }

    // Launcher for Full JSON Backup restore
    val jsonBackupPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val content = BufferedReader(InputStreamReader(stream)).readText()
                    val parsed = BackupRestoreHelper.parseFullJsonBackup(content)
                    if (parsed != null && (parsed.accounts.isNotEmpty() || parsed.transactions.isNotEmpty())) {
                        pendingRestoreBackupData = parsed
                        showRestoreBackupConfirmDialog = true
                    } else {
                        Toast.makeText(context, "Invalid or empty Khorcha backup file", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to read backup: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Launcher for CSV transactions import
    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val content = BufferedReader(InputStreamReader(stream)).readText()
                    val accMapByName = accounts.associateBy { it.name }
                    val parsed = BackupRestoreHelper.parseAndValidateCsv(
                        content,
                        accMapByName,
                        transactions
                    )
                    parsedImportRows = parsed
                    val validCount = parsed.count { it.error == null }
                    val dupCount = parsed.count { it.isDuplicate }
                    val errCount = parsed.count { it.error != null }
                    importedPreviewText = "Found ${parsed.size} CSV rows:\n• Valid: $validCount\n• Duplicates: $dupCount\n• Errors: $errCount"
                    showImportPreviewDialog = true
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to read CSV: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = "Preferences & Security",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "PIN protection, phone transfer backup, themes and reminders",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section: Real-Time Multi-Device Sync (Google / Gmail)
        item {
            val currentUser: FirebaseUser? by viewModel.currentUser.collectAsStateWithLifecycle()
            val coroutineScope = rememberCoroutineScope()
            var isAuthLoading by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = if (currentUser != null) IncomeGreen else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Google Real-Time Device Sync",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (currentUser != null) "🟢 Live sync active between your devices" else "Sync between phone & tablet",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (currentUser != null) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (currentUser != null) {
                        Text(
                            text = "Signed in as: ${currentUser?.email}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Any transaction, account, or category change made on this device (e.g. Samsung phone or tablet) instantly syncs in real-time to your other devices using this Gmail account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                isAuthLoading = true
                                com.example.auth.GoogleAuthHelper.signOut(
                                    credentialManager = androidx.credentials.CredentialManager.create(context),
                                    onSignOutComplete = {
                                        isAuthLoading = false
                                        Toast.makeText(context, "Signed out of Google Sync", Toast.LENGTH_SHORT).show()
                                    },
                                    scope = coroutineScope
                                )
                            },
                            enabled = !isAuthLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("settings_google_sign_out_button")
                        ) {
                            Text("Sign Out of Google Sync")
                        }
                    } else {
                        Text(
                            text = "Sign in with your Gmail account on both your devices (e.g., Samsung S20 FE and Tab S9 FE+) so your balances and transactions update automatically in real-time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                isAuthLoading = true
                                com.example.auth.GoogleAuthHelper.onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = androidx.credentials.CredentialManager.create(context),
                                    onAuthSuccess = {
                                        isAuthLoading = false
                                        Toast.makeText(context, "Google Sync connected!", Toast.LENGTH_SHORT).show()
                                    },
                                    onAuthError = { err ->
                                        isAuthLoading = false
                                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                    },
                                    scope = coroutineScope,
                                    onAuthCancelled = { isAuthLoading = false }
                                )
                            },
                            enabled = !isAuthLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("settings_google_sign_in_button")
                        ) {
                            Text("Sign in with Google", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Section: PIN Lock & App Security
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(text = "App PIN Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (settings.isPinEnabled) "Protected: PIN required each time app opens" else "Disabled: App opens without PIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (settings.isPinEnabled) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.isPinEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    showSetPinDialog = true
                                } else {
                                    showVerifyPinToDisableDialog = true
                                }
                            },
                            modifier = Modifier.testTag("pin_lock_switch")
                        )
                    }

                    if (settings.isPinEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showSetPinDialog = true }) {
                                Text("Change PIN", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Section: Theme & Accent Color (Warm darkish tones)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "App Theme & Warm Color Accents", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    AppThemeMode.entries.forEach { mode ->
                        val isSelected = settings.themeMode == mode.name
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.setThemeMode(mode) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = mode.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        // Section: Daily Reminder
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(text = "Daily Reminder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Remind to record daily TAKA entries",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.reminderEnabled,
                            onCheckedChange = {
                                viewModel.updateReminderSettings(it, settings.reminderHour, settings.reminderMinute)
                            },
                            modifier = Modifier.testTag("reminder_toggle_switch")
                        )
                    }

                    if (settings.reminderEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val formattedTime = String.format(
                            java.util.Locale.US,
                            "%02d:%02d %s",
                            if (settings.reminderHour % 12 == 0) 12 else settings.reminderHour % 12,
                            settings.reminderMinute,
                            if (settings.reminderHour >= 12) "PM" else "AM"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable {
                                    TimePickerDialog(
                                        context,
                                        { _, hourOfDay, minute ->
                                            viewModel.updateReminderSettings(true, hourOfDay, minute)
                                        },
                                        settings.reminderHour,
                                        settings.reminderMinute,
                                        false
                                    ).show()
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Preferred Reminder Time", style = MaterialTheme.typography.bodyMedium)
                            Text(text = formattedTime, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Section: Phone Transfer & Data Backup
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Phone Transfer & Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Transfer your complete ledger to a new phone without losing any records. Export your backup file or restore an existing one anytime.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val backup = BackupRestoreHelper.exportFullJsonBackup(
                                    context,
                                    accounts,
                                    categories,
                                    transactions
                                )
                                try {
                                    val authority = "${context.packageName}.fileprovider"
                                    val uri = FileProvider.getUriForFile(context, authority, backup)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "Khorcha Phone Backup (${accounts.size} accounts, ${transactions.size} records)")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Save or Transfer Backup"))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Backup saved: ${backup.name}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export Backup", fontSize = 13.sp)
                        }

                        FilledTonalButton(
                            onClick = { jsonBackupPickerLauncher.launch("*/*") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_backup_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restore Backup", fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FilledTonalButton(
                        onClick = { csvPickerLauncher.launch("*/*") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_csv_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Import CSV Spreadsheet Records")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.loadSampleData() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Load Demo Data", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { showClearDataConfirm = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear All Data", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Section: Account Management
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Manage Accounts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = onOpenAddAccount) {
                            Text(text = "+ Add New", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    accounts.forEach { acc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AccountIconBadge(accountType = acc.type, iconKey = acc.iconKey, sizeDp = 32)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(text = acc.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (acc.isActive) "Active • " + acc.type else "Deactivated",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (acc.isActive) MaterialTheme.colorScheme.onSurfaceVariant else ExpenseRed
                                    )
                                }
                            }

                            Row {
                                TextButton(onClick = { viewModel.toggleAccountActive(acc) }) {
                                    Text(text = if (acc.isActive) "Deactivate" else "Activate")
                                }
                                TextButton(onClick = {
                                    viewModel.editingAccount.value = acc
                                    viewModel.isAccountDialogOpen.value = true
                                }) {
                                    Text(text = "Edit")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Category Management
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Categories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = onOpenAddCategory) {
                            Text(text = "+ Custom Category", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    categories.forEach { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIconBadge(category = cat.name, sizeDp = 30)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (cat.isCustom) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Custom",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                    val subList = cat.getSubcategories()
                                    if (subList.isNotEmpty()) {
                                        Text(
                                            text = subList.joinToString(", "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    viewModel.editingCategory.value = cat
                                    viewModel.isCategoryDialogOpen.value = true
                                }) {
                                    Text(text = "Edit")
                                }
                                if (cat.isCustom) {
                                    TextButton(onClick = { viewModel.deleteCategory(cat) }) {
                                        Text(text = "Delete", color = ExpenseRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Set PIN Dialog
    if (showSetPinDialog) {
        SetPinDialog(
            onPinSet = { pin ->
                viewModel.setPin(pin)
                showSetPinDialog = false
                Toast.makeText(context, "PIN lock enabled successfully", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showSetPinDialog = false }
        )
    }

    // Verify PIN before disabling Dialog
    if (showVerifyPinToDisableDialog) {
        VerifyPinDialog(
            title = "Enter PIN to Disable Lock",
            expectedPin = settings.pinCode,
            onVerified = {
                viewModel.disablePin()
                showVerifyPinToDisableDialog = false
                Toast.makeText(context, "PIN lock turned off", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showVerifyPinToDisableDialog = false }
        )
    }

    // Restore Backup Confirmation Dialog
    if (showRestoreBackupConfirmDialog && pendingRestoreBackupData != null) {
        val backup = pendingRestoreBackupData!!
        AlertDialog(
            onDismissRequest = {
                showRestoreBackupConfirmDialog = false
                pendingRestoreBackupData = null
            },
            title = { Text("Restore Khorcha Backup?", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Found valid backup data:\n• Accounts: ${backup.accounts.size}\n• Transactions: ${backup.transactions.size}\n• Categories: ${backup.categories.size}\n\nRestoring this backup will replace current ledger records with your backup file."
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.restoreFullBackup(backup)
                        showRestoreBackupConfirmDialog = false
                        pendingRestoreBackupData = null
                        Toast.makeText(context, "Backup restored successfully! All records recovered.", Toast.LENGTH_LONG).show()
                    }
                ) {
                    Text("Confirm Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreBackupConfirmDialog = false
                    pendingRestoreBackupData = null
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Clear Data Confirmation Dialog
    if (showClearDataConfirm) {
        ConfirmDeleteDialog(
            title = "Clear All Khorcha Records?",
            message = "This will erase all accounts, income, and expense records. Make sure you have exported a backup file if needed.",
            onConfirm = {
                viewModel.clearAllData()
                showClearDataConfirm = false
            },
            onDismiss = { showClearDataConfirm = false }
        )
    }

    // CSV Import Preview Dialog
    if (showImportPreviewDialog) {
        val validRows = parsedImportRows.filter { it.error == null }
        AlertDialog(
            onDismissRequest = { showImportPreviewDialog = false },
            title = { Text("CSV Import Preview", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(text = importedPreviewText)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (parsedImportRows.any { it.isDuplicate }) {
                        Text(
                            text = "Warning: Some rows appear to be duplicates of existing records.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ExpenseRed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val accMap = accounts.associateBy { it.name }
                        viewModel.importTransactions(validRows, accMap)
                        showImportPreviewDialog = false
                        Toast.makeText(context, "Successfully imported ${validRows.size} transactions!", Toast.LENGTH_LONG).show()
                    }
                ) {
                    Text("Import ${validRows.size} Records")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportPreviewDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
