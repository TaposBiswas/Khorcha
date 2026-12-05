package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TransactionType
import com.example.ui.screens.AccountManagementDialog
import com.example.ui.screens.AddTransactionDialog
import com.example.ui.screens.CategoryManagementDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatementsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.KhorchaTheme
import com.example.ui.viewmodel.FinanceViewModel

enum class MainNavTab(val label: String) {
    HOME("Home"),
    TRANSACTIONS("Transactions"),
    STATISTICS("Statistics"),
    STATEMENTS("Statements"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    private val viewModel: FinanceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.auth.configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleWidgetIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val accounts by viewModel.accounts.collectAsStateWithLifecycle()
            val categories by viewModel.categories.collectAsStateWithLifecycle()

            val currentTheme = try {
                AppThemeMode.valueOf(settings.themeMode)
            } catch (e: Exception) {
                AppThemeMode.DARK_GREEN
            }

            // Request Notification Permission for Android 13+
            val context = LocalContext.current
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { /* Permission handled gracefully */ }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                com.example.auth.GoogleAuthHelper.attemptAutoSignIn(
                    context = context,
                    credentialManager = androidx.credentials.CredentialManager.create(context),
                    onAuthSuccess = {},
                    onUnauthenticated = {},
                    scope = this
                )
            }

            var isUnlocked by remember(settings.isPinEnabled) {
                mutableStateOf(!settings.isPinEnabled || settings.pinCode.isBlank())
            }

            KhorchaTheme(themeMode = currentTheme) {
                if (settings.isPinEnabled && settings.pinCode.isNotBlank() && !isUnlocked) {
                    com.example.ui.components.PinLockScreen(
                        expectedPin = settings.pinCode,
                        onUnlocked = { isUnlocked = true }
                    )
                } else if (!settings.isOnboarded && accounts.isEmpty()) {
                    OnboardingScreen(
                        onComplete = { initialAccounts, reminderEnabled ->
                            viewModel.completeOnboarding(initialAccounts, reminderEnabled)
                        }
                    )
                } else {
                    KhorchaMainApp(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: android.content.Intent?) {
        when (intent?.action) {
            com.example.widget.KhorchaLedgerWidgetProvider.ACTION_VOICE_COMMAND -> {
                val autoStart = intent.getBooleanExtra(
                    com.example.widget.KhorchaLedgerWidgetProvider.EXTRA_AUTO_START_LISTENING,
                    false
                )
                viewModel.isVoiceCommandAutoListening.value = autoStart
                viewModel.isVoiceCommandOpen.value = true
            }
        }
    }
}

@Composable
fun KhorchaMainApp(viewModel: FinanceViewModel) {
    var currentTab by remember { mutableStateOf(MainNavTab.HOME) }

    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    val isAddExpenseOpen by viewModel.isAddExpenseOpen.collectAsStateWithLifecycle()
    val isAddIncomeOpen by viewModel.isAddIncomeOpen.collectAsStateWithLifecycle()
    val isTransferOpen by viewModel.isTransferOpen.collectAsStateWithLifecycle()
    val editingTransaction by viewModel.editingTransaction.collectAsStateWithLifecycle()

    val isAccountDialogOpen by viewModel.isAccountDialogOpen.collectAsStateWithLifecycle()
    val editingAccount by viewModel.editingAccount.collectAsStateWithLifecycle()
    val isVoiceCommandOpen by viewModel.isVoiceCommandOpen.collectAsStateWithLifecycle()
    val isCategoryDialogOpen by viewModel.isCategoryDialogOpen.collectAsStateWithLifecycle()
    val editingCategory by viewModel.editingCategory.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.testTag("bottom_nav_bar")
            ) {
                NavigationBarItem(
                    selected = currentTab == MainNavTab.HOME,
                    onClick = { currentTab = MainNavTab.HOME },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home", fontWeight = if (currentTab == MainNavTab.HOME) FontWeight.Bold else FontWeight.Normal) },
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = currentTab == MainNavTab.TRANSACTIONS,
                    onClick = { currentTab = MainNavTab.TRANSACTIONS },
                    icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Transactions") },
                    label = { Text("Ledger", fontWeight = if (currentTab == MainNavTab.TRANSACTIONS) FontWeight.Bold else FontWeight.Normal) },
                    modifier = Modifier.testTag("nav_transactions")
                )
                NavigationBarItem(
                    selected = currentTab == MainNavTab.STATISTICS,
                    onClick = { currentTab = MainNavTab.STATISTICS },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = "Statistics") },
                    label = { Text("Stats", fontWeight = if (currentTab == MainNavTab.STATISTICS) FontWeight.Bold else FontWeight.Normal) },
                    modifier = Modifier.testTag("nav_statistics")
                )
                NavigationBarItem(
                    selected = currentTab == MainNavTab.STATEMENTS,
                    onClick = { currentTab = MainNavTab.STATEMENTS },
                    icon = { Icon(Icons.Default.Description, contentDescription = "Statements") },
                    label = { Text("Reports", fontWeight = if (currentTab == MainNavTab.STATEMENTS) FontWeight.Bold else FontWeight.Normal) },
                    modifier = Modifier.testTag("nav_statements")
                )
                NavigationBarItem(
                    selected = currentTab == MainNavTab.SETTINGS,
                    onClick = { currentTab = MainNavTab.SETTINGS },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings", fontWeight = if (currentTab == MainNavTab.SETTINGS) FontWeight.Bold else FontWeight.Normal) },
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (currentTab) {
                MainNavTab.HOME -> {
                    HomeScreen(
                        viewModel = viewModel,
                        onNavigateToTransactions = { currentTab = MainNavTab.TRANSACTIONS },
                        onNavigateToStatistics = { currentTab = MainNavTab.STATISTICS },
                        onNavigateToStatements = { currentTab = MainNavTab.STATEMENTS },
                        onOpenAddExpense = {
                            viewModel.editingTransaction.value = null
                            viewModel.isAddExpenseOpen.value = true
                        },
                        onOpenAddIncome = {
                            viewModel.editingTransaction.value = null
                            viewModel.isAddIncomeOpen.value = true
                        },
                        onOpenTransfer = {
                            viewModel.editingTransaction.value = null
                            viewModel.isTransferOpen.value = true
                        },
                        onOpenVoiceCommand = {
                            viewModel.isVoiceCommandOpen.value = true
                        },
                        onOpenAddAccount = {
                            viewModel.editingAccount.value = null
                            viewModel.isAccountDialogOpen.value = true
                        }
                    )
                }
                MainNavTab.TRANSACTIONS -> {
                    com.example.ui.screens.TransactionsScreen(viewModel = viewModel)
                }
                MainNavTab.STATISTICS -> {
                    StatisticsScreen(viewModel = viewModel)
                }
                MainNavTab.STATEMENTS -> {
                    StatementsScreen(viewModel = viewModel)
                }
                MainNavTab.SETTINGS -> {
                    SettingsScreen(
                        viewModel = viewModel,
                        onOpenAddAccount = {
                            viewModel.editingAccount.value = null
                            viewModel.isAccountDialogOpen.value = true
                        },
                        onOpenAddCategory = {
                            viewModel.editingCategory.value = null
                            viewModel.isCategoryDialogOpen.value = true
                        }
                    )
                }
            }
        }
    }

    // Add / Edit Transaction Sheet
    if (isAddExpenseOpen || isAddIncomeOpen || isTransferOpen || editingTransaction != null) {
        val initialType = when {
            isAddIncomeOpen -> TransactionType.INCOME
            isTransferOpen -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }
        AddTransactionDialog(
            initialType = editingTransaction?.type ?: initialType,
            editingItem = editingTransaction,
            accounts = accounts,
            categories = categories,
            onDismiss = {
                viewModel.isAddExpenseOpen.value = false
                viewModel.isAddIncomeOpen.value = false
                viewModel.isTransferOpen.value = false
                viewModel.editingTransaction.value = null
            },
            onSaveExpense = { id, amount, cat, sub, accId, date, desc, merchant ->
                viewModel.saveExpense(id, amount, cat, sub, accId, date, desc, merchant)
            },
            onSaveIncome = { id, amount, cat, accId, date, desc, source ->
                viewModel.saveIncome(id, amount, cat, accId, date, desc, source)
            },
            onSaveTransfer = { id, amount, fee, fromId, toId, date, notes ->
                viewModel.saveTransfer(id, amount, fee, fromId, toId, date, notes)
            }
        )
    }

    // Account Management Dialog
    if (isAccountDialogOpen || editingAccount != null) {
        AccountManagementDialog(
            account = editingAccount,
            onDismiss = {
                viewModel.isAccountDialogOpen.value = false
                viewModel.editingAccount.value = null
            },
            onSave = { acc ->
                viewModel.saveAccount(acc)
            },
            onDelete = { acc ->
                viewModel.deleteAccount(acc)
            }
        )
    }

    // Category Management Dialog
    if (isCategoryDialogOpen || editingCategory != null) {
        CategoryManagementDialog(
            category = editingCategory,
            onDismiss = {
                viewModel.isCategoryDialogOpen.value = false
                viewModel.editingCategory.value = null
            },
            onSave = { cat ->
                viewModel.saveCategory(cat)
            },
            onDelete = { cat ->
                viewModel.deleteCategory(cat)
            }
        )
    }

    // Voice Command Sheet
    if (isVoiceCommandOpen) {
        val context = LocalContext.current
        val transactions by viewModel.transactions.collectAsStateWithLifecycle()
        val accountBalances by viewModel.accountBalances.collectAsStateWithLifecycle()
        val accountMap = remember(accounts) { accounts.associateBy { it.id } }

        val isVoiceCommandAutoListening by viewModel.isVoiceCommandAutoListening.collectAsStateWithLifecycle()

        com.example.ui.components.VoiceCommandSheet(
            accounts = accounts,
            categories = categories,
            accountBalances = accountBalances,
            recentTransactions = transactions,
            autoStartListening = isVoiceCommandAutoListening,
            onDismiss = {
                viewModel.isVoiceCommandOpen.value = false
                viewModel.isVoiceCommandAutoListening.value = false
            },
            onExecuteTransaction = { cmd ->
                viewModel.autoSaveVoiceTransaction(cmd)
                android.widget.Toast.makeText(context, cmd.feedbackSummary, android.widget.Toast.LENGTH_SHORT).show()
            },
            onExecuteDebt = { cmd ->
                viewModel.recordVoiceDebt(cmd)
                android.widget.Toast.makeText(context, cmd.feedbackSummary, android.widget.Toast.LENGTH_SHORT).show()
            },
            onExecuteCreateAccount = { cmd ->
                viewModel.createVoiceAccount(cmd)
                android.widget.Toast.makeText(context, cmd.feedbackSummary, android.widget.Toast.LENGTH_SHORT).show()
            },
            onExecuteNavigate = { dest ->
                when (dest) {
                    com.example.util.VoiceNavDestination.HOME -> currentTab = MainNavTab.HOME
                    com.example.util.VoiceNavDestination.TRANSACTIONS -> currentTab = MainNavTab.TRANSACTIONS
                    com.example.util.VoiceNavDestination.STATISTICS -> currentTab = MainNavTab.STATISTICS
                    com.example.util.VoiceNavDestination.STATEMENTS -> currentTab = MainNavTab.STATEMENTS
                    com.example.util.VoiceNavDestination.SETTINGS -> currentTab = MainNavTab.SETTINGS
                }
                android.widget.Toast.makeText(context, "Navigated to ${dest.name.lowercase()}", android.widget.Toast.LENGTH_SHORT).show()
            },
            onExecuteUndo = {
                viewModel.undoLastVoiceTransaction { msg ->
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onEditLastSaved = {
                viewModel.lastVoiceSavedItem.value?.let { saved ->
                    viewModel.editingTransaction.value = saved
                }
            },
            onExecuteStatement = { stmtCmd ->
                val relevantAccounts = if (stmtCmd.accountId != null) {
                    accounts.filter { it.id == stmtCmd.accountId }
                } else {
                    accounts.filter { it.isActive }
                }

                val periodFiltered = transactions.filter { tx ->
                    val inDate = tx.date in stmtCmd.startMillis..stmtCmd.endMillis
                    if (!inDate) return@filter false
                    if (stmtCmd.accountId != null) {
                        when (tx.type) {
                            TransactionType.EXPENSE -> tx.fromAccountId == stmtCmd.accountId
                            TransactionType.INCOME -> tx.toAccountId == stmtCmd.accountId
                            TransactionType.TRANSFER -> tx.fromAccountId == stmtCmd.accountId || tx.toAccountId == stmtCmd.accountId
                        }
                    } else true
                }

                val totalInc = periodFiltered.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
                val totalExp = periodFiltered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } +
                        periodFiltered.filter { it.type == TransactionType.TRANSFER }.sumOf { it.feePoisha }
                val net = totalInc - totalExp

                val priorTx = transactions.filter { it.date < stmtCmd.startMillis }
                val initialBal = relevantAccounts.sumOf { it.initialBalancePoisha }
                var openBal = initialBal
                for (ptx in priorTx) {
                    if (stmtCmd.accountId == null || ptx.fromAccountId == stmtCmd.accountId || ptx.toAccountId == stmtCmd.accountId) {
                        when (ptx.type) {
                            TransactionType.EXPENSE -> if (stmtCmd.accountId == null || ptx.fromAccountId == stmtCmd.accountId) openBal -= ptx.amountPoisha
                            TransactionType.INCOME -> if (stmtCmd.accountId == null || ptx.toAccountId == stmtCmd.accountId) openBal += ptx.amountPoisha
                            TransactionType.TRANSFER -> {
                                if (stmtCmd.accountId == null) openBal -= ptx.feePoisha
                                else if (ptx.fromAccountId == stmtCmd.accountId) openBal -= (ptx.amountPoisha + ptx.feePoisha)
                                else if (ptx.toAccountId == stmtCmd.accountId) openBal += ptx.amountPoisha
                            }
                        }
                    }
                }
                val closeBal = openBal + net

                val pdfFile = com.example.util.PdfExporter.exportToPdf(
                    context = context,
                    periodLabel = "${stmtCmd.periodLabel} ${if (stmtCmd.accountName != null) "• " + stmtCmd.accountName else ""}",
                    openingBalancePoisha = openBal,
                    totalIncomePoisha = totalInc,
                    totalExpensePoisha = totalExp,
                    netFlowPoisha = net,
                    closingBalancePoisha = closeBal,
                    accounts = relevantAccounts,
                    accountBalances = accountBalances,
                    transactions = periodFiltered,
                    accountMap = accountMap
                )

                try {
                    val authority = "${context.packageName}.fileprovider"
                    val uri = androidx.core.content.FileProvider.getUriForFile(context, authority, pdfFile)
                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "Khorcha Statement - ${stmtCmd.periodLabel}")
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(android.content.Intent.createChooser(shareIntent, "View or Share PDF Statement"))
                } catch (e: Exception) {
                    android.widget.Toast.makeText(context, "Error opening PDF: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}
