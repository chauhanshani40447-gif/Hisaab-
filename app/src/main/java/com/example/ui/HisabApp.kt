package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ExpenseEntity
import com.example.domain.DateUtils
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.screens.AddEditExpenseScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetsToolScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DailyScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportBackupToolScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.MoreToolDestination
import com.example.ui.screens.RecurringToolScreen
import com.example.ui.screens.RemindersToolScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.HisabBookTheme

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PrimaryTabs = listOf(
    NavTab("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTab("Daily", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_daily"),
    NavTab("Reports", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_reports"),
    NavTab("Categories", Icons.Filled.Category, Icons.Outlined.Category, "nav_categories"),
    NavTab("More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, "nav_more"),
)

@Composable
fun HisabApp(viewModel: HisabViewModel) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val authBusy by viewModel.authBusy.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val workspace by viewModel.workspace.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    HisabBookTheme(themeMode = workspace.themeMode) {
        when (authState) {
            is AuthUiState.Checking -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is AuthUiState.Unauthenticated -> {
                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { _ ->
                    AuthScreen(
                        isBusy = authBusy,
                        errorMessage = authError,
                        onLogin = { e, p -> viewModel.login(e, p) },
                        onRegister = { n, e, p -> viewModel.register(n, e, p) },
                        onClearError = { viewModel.clearAuthError() }
                    )
                }
            }
            is AuthUiState.Authenticated -> {
                AuthenticatedWorkspace(
                    state = workspace,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    state: UserWorkspaceState,
    viewModel: HisabViewModel,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showExpenseEditor by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var editorInitialDate by remember { mutableIntStateOf(DateUtils.todayKey()) }
    var pendingDeleteExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var activeTool by remember { mutableStateOf(MoreToolDestination.NONE) }

    if (showExpenseEditor) {
        AddEditExpenseScreen(
            state = state,
            editingExpense = editingExpense,
            initialDateKey = editorInitialDate,
            onSave = { id, title, amt, catId, subId, pmId, dateKey, hour, min, notes, receipt, rec, freq, createRule, createdAt ->
                viewModel.saveExpense(
                    existingId = id,
                    title = title,
                    amount = amt,
                    categoryId = catId,
                    subcategoryId = subId,
                    paymentMethodId = pmId,
                    dateKey = dateKey,
                    timeHour = hour,
                    timeMinute = min,
                    notes = notes,
                    receiptPath = receipt,
                    isRecurring = rec,
                    recurringFrequency = freq,
                    createRecurringRule = createRule,
                    createdAt = createdAt,
                    onSuccess = {
                        showExpenseEditor = false
                        editingExpense = null
                    }
                )
            },
            onCancel = {
                showExpenseEditor = false
                editingExpense = null
            }
        )
        return
    }

    when (activeTool) {
        MoreToolDestination.BUDGETS -> {
            BudgetsToolScreen(
                state = state,
                onUpdateSettings = { viewModel.updateSettings(it) },
                onUpdateCategory = { viewModel.updateCategory(it) },
                onBack = { activeTool = MoreToolDestination.NONE }
            )
            return
        }
        MoreToolDestination.RECURRING -> {
            RecurringToolScreen(
                state = state,
                onAddRule = { t, a, c, s, pm, f, d, n -> viewModel.addRecurringRule(t, a, c, s, pm, f, d, n) },
                onToggleRule = { viewModel.toggleRecurringRule(it) },
                onDeleteRule = { viewModel.deleteRecurringRule(it) },
                onBack = { activeTool = MoreToolDestination.NONE }
            )
            return
        }
        MoreToolDestination.REMINDERS -> {
            RemindersToolScreen(
                state = state,
                onAddReminder = { t, a, d, n -> viewModel.addReminder(t, a, d, n) },
                onToggleReminder = { viewModel.toggleReminder(it) },
                onDeleteReminder = { viewModel.deleteReminder(it) },
                onBack = { activeTool = MoreToolDestination.NONE }
            )
            return
        }
        MoreToolDestination.EXPORT_BACKUP -> {
            ExportBackupToolScreen(
                state = state,
                onCreateBackup = { viewModel.createInAppBackup(it) },
                onRestoreBackup = { viewModel.restoreFromBackup(it) },
                onDeleteBackup = { viewModel.deleteBackup(it) },
                onExportBackupUri = { uri -> viewModel.exportBackupToUri(context, uri) },
                onRestoreBackupUri = { uri -> viewModel.safeRestoreFromUri(context, uri) },
                onNotify = { viewModel.notifyMessage(it) },
                onBack = { activeTool = MoreToolDestination.NONE }
            )
            return
        }
        MoreToolDestination.NONE -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (selectedTab in 0..3) {
                    FloatingActionButton(
                        onClick = {
                            editingExpense = null
                            editorInitialDate = DateUtils.todayKey()
                            showExpenseEditor = true
                        },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("fab_add_expense")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add expense")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        PrimaryTabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(12.dp))
                        PrimaryTabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        0 -> DashboardScreen(
                            state = state,
                            onAddExpense = {
                                editingExpense = null
                                editorInitialDate = DateUtils.todayKey()
                                showExpenseEditor = true
                            },
                            onEditExpense = { exp ->
                                editingExpense = exp
                                showExpenseEditor = true
                            },
                            onRequestDeleteExpense = { pendingDeleteExpense = it },
                            onNavigateDaily = { selectedTab = 1 },
                            onNavigateReports = { selectedTab = 2 },
                            onNavigateBudgets = { activeTool = MoreToolDestination.BUDGETS },
                            onToggleTheme = {
                                viewModel.updateSettings { s ->
                                    val next = if (s.themeMode == "DARK") "LIGHT" else "DARK"
                                    s.copy(themeMode = next)
                                }
                            }
                        )
                        1 -> DailyScreen(
                            state = state,
                            onAddExpenseForDate = { d ->
                                editingExpense = null
                                editorInitialDate = d
                                showExpenseEditor = true
                            },
                            onEditExpense = { exp ->
                                editingExpense = exp
                                showExpenseEditor = true
                            },
                            onRequestDeleteExpense = { pendingDeleteExpense = it }
                        )
                        2 -> ReportsScreen(
                            state = state,
                            onEditExpense = { exp ->
                                editingExpense = exp
                                showExpenseEditor = true
                            },
                            onRequestDeleteExpense = { pendingDeleteExpense = it },
                            onNotify = { viewModel.notifyMessage(it) }
                        )
                        3 -> CategoriesScreen(
                            state = state,
                            onAddCategory = { n, i, c, b -> viewModel.addCategory(n, i, c, b) },
                            onUpdateCategory = { viewModel.updateCategory(it) },
                            onDeleteCategory = { viewModel.deleteCategory(it) },
                            onAddSubcategory = { c, n -> viewModel.addSubcategory(c, n) },
                            onRenameSubcategory = { s, n -> viewModel.renameSubcategory(s, n) },
                            onDeleteSubcategory = { viewModel.deleteSubcategory(it) }
                        )
                        4 -> MoreScreen(
                            state = state,
                            onOpenTool = { activeTool = it },
                            onUpdateSettings = { viewModel.updateSettings(it) },
                            onUpdateName = { viewModel.updateProfileName(it) },
                            onChangePassword = { c, n, done -> viewModel.changePassword(c, n, done) },
                            onLogout = { viewModel.logout() }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteExpense?.let { expense ->
        ConfirmDeleteDialog(
            title = "Delete Expense?",
            message = "Delete \"${expense.title}\" (${com.example.domain.CurrencyFormatter.format(expense.amount, state.currencyCode)})? All dashboard totals and reports will recalculate automatically.",
            onConfirm = {
                viewModel.deleteExpense(expense.id)
                pendingDeleteExpense = null
            },
            onDismiss = { pendingDeleteExpense = null }
        )
    }
}
