package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.BackupRecordEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.RecurringRuleEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.UserSettingsEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.DateUtils
import com.example.domain.ExpenseCalculator
import com.example.domain.ExportManager
import com.example.ui.UserWorkspaceState
import com.example.ui.components.BudgetStatusCard
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.HisabCard
import com.example.ui.components.HisabDatePickerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsToolScreen(
    state: UserWorkspaceState,
    onUpdateSettings: ((UserSettingsEntity) -> UserSettingsEntity) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val currency = state.currencyCode
    val today = DateUtils.todayKey()
    val (mStart, mEnd) = DateUtils.monthRange(DateUtils.yearOf(today), DateUtils.monthOf(today))
    val monthExpenses = remember(state.expenses, mStart, mEnd) {
        ExpenseCalculator.filterByDateRange(state.expenses, mStart, mEnd)
    }
    val monthTotal = remember(monthExpenses) { ExpenseCalculator.sumExpenses(monthExpenses) }
    val overallBudget = state.settings?.monthlyBudget ?: 0.0
    val overallIncome = state.settings?.monthlyIncomeEstimate ?: 0.0

    var budgetInput by remember(overallBudget) { mutableStateOf(if (overallBudget > 0) overallBudget.toLong().toString() else "") }
    var incomeInput by remember(overallIncome) { mutableStateOf(if (overallIncome > 0) overallIncome.toLong().toString() else "") }
    var editingCatBudget by remember { mutableStateOf<CategoryEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Budgets & Alerts") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 800.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    HisabCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Overall Monthly Budget & Income", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Warnings trigger automatically at 80% and alerts at 100%.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = budgetInput,
                                onValueChange = { budgetInput = it },
                                label = { Text("Monthly Spending Budget (${CurrencyFormatter.symbolFor(currency)})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = incomeInput,
                                onValueChange = { incomeInput = it },
                                label = { Text("Monthly Income Estimate (for savings insights)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    val b = budgetInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    val inc = incomeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    onUpdateSettings { it.copy(monthlyBudget = b, monthlyIncomeEstimate = inc) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Save Monthly Targets") }
                        }
                    }
                }

                ExpenseCalculator.computeBudgetStatus("Overall Monthly Budget", monthTotal, overallBudget)?.let { status ->
                    item { BudgetStatusCard(status, currency) }
                }

                item { Text("Category-Wise Budgets", style = MaterialTheme.typography.titleMedium) }
                items(state.categories, key = { it.id }) { cat ->
                    val spent = ExpenseCalculator.sumExpenses(monthExpenses.filter { it.categoryId == cat.id })
                    val status = ExpenseCalculator.computeBudgetStatus(cat.name, spent, cat.monthlyBudget, cat.id)
                    if (status != null) {
                        BudgetStatusCard(status, currency, onClick = { editingCatBudget = cat })
                    } else {
                        HisabCard(Modifier.fillMaxWidth(), onClick = { editingCatBudget = cat }) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("Spent ${CurrencyFormatter.format(spent, currency)} · No budget set", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Set Limit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }

    editingCatBudget?.let { cat ->
        var text by remember(cat.id) { mutableStateOf(if (cat.monthlyBudget > 0) cat.monthlyBudget.toLong().toString() else "") }
        AlertDialog(
            onDismissRequest = { editingCatBudget = null },
            title = { Text("${cat.name} Monthly Budget") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Budget Limit (0 to remove)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = text.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onUpdateCategory(cat.copy(monthlyBudget = v))
                    editingCatBudget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingCatBudget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringToolScreen(
    state: UserWorkspaceState,
    onAddRule: (String, Double, Long, Long?, Long, String, Int, String) -> Unit,
    onToggleRule: (RecurringRuleEntity) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recurring Expenses") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Filled.Add, "Add recurring expense")
                    }
                }
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 800.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Active recurring rules automatically record expenses when their due date arrives — ideal for rent, EMIs, Wi-Fi, and milk.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                if (state.recurringRules.isEmpty()) {
                    item {
                        HisabCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No recurring schedules yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text("Automate monthly bills like rent, electricity, or subscriptions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { showAddDialog = true }) { Text("Add Recurring Expense") }
                            }
                        }
                    }
                } else {
                    items(state.recurringRules, key = { it.id }) { rule ->
                        HisabCard(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(rule.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${CurrencyFormatter.format(rule.amount, state.currencyCode)} · ${rule.frequency.lowercase().replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "Next due: ${DateUtils.formatDisplayDate(rule.nextDueDateKey)} · ${state.categoryMap[rule.categoryId]?.name ?: "Other"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = rule.isActive, onCheckedChange = { onToggleRule(rule) })
                                IconButton(onClick = { onDeleteRule(rule.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete rule", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var catId by remember { mutableLongStateOf(state.categories.firstOrNull()?.id ?: 0L) }
        var pmId by remember { mutableLongStateOf(state.paymentMethods.firstOrNull()?.id ?: 0L) }
        var freq by remember { mutableStateOf("MONTHLY") }
        var nextDue by remember { mutableIntStateOf(DateUtils.todayKey()) }
        var showDate by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Recurring Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g., House Rent)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY").forEach { f ->
                            FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.lowercase().replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.categories.forEach { c ->
                            FilterChip(selected = catId == c.id, onClick = { catId = c.id }, label = { Text(c.name) })
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.paymentMethods.forEach { pm ->
                            FilterChip(selected = pmId == pm.id, onClick = { pmId = pm.id }, label = { Text(pm.name) })
                        }
                    }
                    OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("First Due Date: ${DateUtils.formatDisplayDate(nextDue)}")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull()
                    if (title.isNotBlank() && amt != null && amt > 0 && catId > 0 && pmId > 0) {
                        onAddRule(title.trim(), amt, catId, null, pmId, freq, nextDue, "")
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
        if (showDate) {
            HisabDatePickerDialog(nextDue, { nextDue = it; showDate = false }, { showDate = false })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersToolScreen(
    state: UserWorkspaceState,
    onAddReminder: (String, Double, Int, String) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expense Reminders") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, "Add reminder") }
                }
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 800.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.reminders.isEmpty()) {
                    item {
                        HisabCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(36.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("No upcoming bill reminders", style = MaterialTheme.typography.titleMedium)
                                Text("Keep track of electricity, EMI, insurance, or school fee due dates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { showAdd = true }) { Text("Add Reminder") }
                            }
                        }
                    }
                } else {
                    items(state.reminders, key = { it.id }) { r ->
                        HisabCard(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = r.isCompleted, onCheckedChange = { onToggleReminder(r) })
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = r.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        textDecoration = if (r.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    Text(
                                        text = "Due ${DateUtils.formatDisplayDate(r.dueDateKey)}${if (r.amount > 0) " · ${CurrencyFormatter.format(r.amount, state.currencyCode)}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteReminder(r) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete reminder", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var amt by remember { mutableStateOf("") }
        var due by remember { mutableIntStateOf(DateUtils.addDays(DateUtils.todayKey(), 3)) }
        var showDate by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Expense Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reminder Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Estimated Amount (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Due Date: ${DateUtils.formatDisplayDate(due)}")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onAddReminder(title.trim(), amt.toDoubleOrNull() ?: 0.0, due, "")
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
        if (showDate) {
            HisabDatePickerDialog(due, { due = it; showDate = false }, { showDate = false })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBackupToolScreen(
    state: UserWorkspaceState,
    onCreateBackup: (String) -> Unit,
    onRestoreBackup: (BackupRecordEntity) -> Unit,
    onDeleteBackup: (Long) -> Unit,
    onExportBackupUri: (android.net.Uri) -> Unit,
    onRestoreBackupUri: (android.net.Uri) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val today = DateUtils.todayKey()
    val year = DateUtils.yearOf(today)
    val month = DateUtils.monthOf(today)
    val (mStart, mEnd) = DateUtils.monthRange(year, month)
    val monthExpenses = ExpenseCalculator.filterByDateRange(state.expenses, mStart, mEnd)

    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var restoringRecord by remember { mutableStateOf<BackupRecordEntity?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val bytes = ExportManager.generatePdfBytes(
                "Complete Expense Report", "All Recorded Expenses (${state.expenses.size})",
                state.user?.fullName ?: "User", state.expenses, state.categories, state.paymentMap, state.currencyCode
            )
            ExportManager.writeToUri(context, uri, bytes)
                .onSuccess { onNotify("PDF report saved") }
                .onFailure { onNotify(it.message ?: "Save failed") }
        }
    }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            val bytes = ExportManager.generateXlsxBytes(
                "HisabBook Report", state.expenses, state.categories, state.subcategoryMap, state.paymentMap, state.currencyCode
            )
            ExportManager.writeToUri(context, uri, bytes)
                .onSuccess { onNotify("Excel (.xlsx) file saved") }
                .onFailure { onNotify(it.message ?: "Save failed") }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val bytes = ExportManager.generateCsvBytes(
                state.expenses, state.categoryMap, state.subcategoryMap, state.paymentMap, state.currencyCode
            )
            ExportManager.writeToUri(context, uri, bytes)
                .onSuccess { onNotify("CSV file saved") }
                .onFailure { onNotify(it.message ?: "Save failed") }
        }
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackupUri(uri)
    }

    val openBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onRestoreBackupUri(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Export, Print & Backup") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 800.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Text("Export & Print Reports", style = MaterialTheme.typography.titleMedium) }
                item {
                    ExportActionRow(
                        icon = Icons.Filled.Description,
                        title = "Download PDF Report",
                        subtitle = "Branded A4 report with summary KPIs & transaction table",
                        onSave = { savePdfLauncher.launch("HisabBook_Report_$today.pdf") },
                        onShare = {
                            val bytes = ExportManager.generatePdfBytes(
                                "Complete Expense Report", "All Recorded Expenses",
                                state.user?.fullName ?: "User", state.expenses, state.categories, state.paymentMap, state.currencyCode
                            )
                            ExportManager.shareBytes(context, "HisabBook_Report_$today.pdf", "application/pdf", bytes)
                        }
                    )
                }
                item {
                    ExportActionRow(
                        icon = Icons.Filled.TableChart,
                        title = "Export to Excel (.xlsx)",
                        subtitle = "Native multi-sheet workbook (Transactions + Category Summary)",
                        onSave = { saveXlsxLauncher.launch("HisabBook_Expenses_$today.xlsx") },
                        onShare = {
                            val bytes = ExportManager.generateXlsxBytes(
                                "HisabBook Report", state.expenses, state.categories, state.subcategoryMap, state.paymentMap, state.currencyCode
                            )
                            ExportManager.shareBytes(context, "HisabBook_Expenses_$today.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes)
                        }
                    )
                }
                item {
                    ExportActionRow(
                        icon = Icons.Filled.Download,
                        title = "Export Data to CSV",
                        subtitle = "Universal spreadsheet format for Sheets & Excel",
                        onSave = { saveCsvLauncher.launch("HisabBook_Expenses_$today.csv") },
                        onShare = {
                            val bytes = ExportManager.generateCsvBytes(
                                state.expenses, state.categoryMap, state.subcategoryMap, state.paymentMap, state.currencyCode
                            )
                            ExportManager.shareBytes(context, "HisabBook_Expenses_$today.csv", "text/csv", bytes)
                        }
                    )
                }
                item {
                    HisabCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val bytes = ExportManager.generatePdfBytes(
                                "Monthly Expense Report",
                                DateUtils.formatMonthYear(year, month),
                                state.user?.fullName ?: "User",
                                monthExpenses,
                                state.categories,
                                state.paymentMap,
                                state.currencyCode
                            )
                            ExportManager.printPdfReport(context, "HisabBook_${DateUtils.monthShortName(month)}_$year", bytes)
                        }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Print, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Print Monthly Report", style = MaterialTheme.typography.titleMedium)
                                Text("${DateUtils.formatMonthYear(year, month)} (${monthExpenses.size} transactions)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(6.dp)); Text("Backup & Restore", style = MaterialTheme.typography.titleMedium) }
                item {
                    HisabCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onCreateBackup("Snapshot · ${DateUtils.formatDisplayDate(today)}") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Create Instant In-App Backup")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { saveBackupLauncher.launch("HisabBook_Backup_$today.json") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export JSON")
                                }
                                OutlinedButton(
                                    onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore File")
                                }
                            }
                        }
                    }
                }

                if (state.backups.isNotEmpty()) {
                    item { Text("Saved Backup Snapshots", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(state.backups, key = { it.id }) { b ->
                        HisabCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(b.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${b.expenseCount} expenses · ${b.categoryCount} categories · ${CurrencyFormatter.format(b.totalAmount, state.currencyCode)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(DateUtils.formatTimestamp(b.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { restoringRecord = b }) {
                                    Icon(Icons.Filled.Restore, contentDescription = "Restore backup", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteBackup(b.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete backup", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    restoringRecord?.let { rec ->
        ConfirmDeleteDialog(
            title = "Restore \"${rec.label}\"?",
            message = "This will replace your current expenses, categories, and settings with the ${rec.expenseCount} expense(s) from this snapshot.",
            onConfirm = {
                onRestoreBackup(rec)
                restoringRecord = null
            },
            onDismiss = { restoringRecord = null }
        )
    }
}

@Composable
private fun ExportActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    HisabCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onSave) {
                Icon(Icons.Filled.Download, contentDescription = "Save $title")
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = "Share $title", tint = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}
