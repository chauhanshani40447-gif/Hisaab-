package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.DateUtils
import com.example.domain.ExpenseCalculator
import com.example.domain.ExpenseFilter
import com.example.ui.UserWorkspaceState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExpenseRowItem
import com.example.ui.components.HisabCard
import com.example.ui.components.HisabDatePickerDialog

@Composable
fun DailyScreen(
    state: UserWorkspaceState,
    onAddExpenseForDate: (Int) -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onRequestDeleteExpense: (ExpenseEntity) -> Unit
) {
    val currency = state.currencyCode
    var viewAllMode by remember { mutableStateOf(false) }
    var selectedDateKey by remember { mutableIntStateOf(DateUtils.todayKey()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var showRangeStartPicker by remember { mutableStateOf(false) }
    var showRangeEndPicker by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCatId by remember { mutableStateOf<Long?>(null) }
    var selectedPmId by remember { mutableStateOf<Long?>(null) }
    var minAmtText by remember { mutableStateOf("") }
    var maxAmtText by remember { mutableStateOf("") }
    var rangeStartKey by remember { mutableStateOf<Int?>(null) }
    var rangeEndKey by remember { mutableStateOf<Int?>(null) }

    val activeFilter = ExpenseFilter(
        query = searchQuery,
        categoryId = selectedCatId,
        paymentMethodId = selectedPmId,
        minAmount = minAmtText.toDoubleOrNull(),
        maxAmount = maxAmtText.toDoubleOrNull(),
        startDateKey = if (viewAllMode || activeSearchOrRange(searchQuery, rangeStartKey, rangeEndKey)) rangeStartKey else selectedDateKey,
        endDateKey = if (viewAllMode || activeSearchOrRange(searchQuery, rangeStartKey, rangeEndKey)) rangeEndKey else selectedDateKey
    )

    val filteredExpenses = remember(
        state.expenses, activeFilter, state.categoryMap, state.paymentMap, viewAllMode, selectedDateKey
    ) {
        ExpenseCalculator.applyFilter(state.expenses, activeFilter, state.categoryMap, state.paymentMap)
    }

    val daySummaries = remember(filteredExpenses) { ExpenseCalculator.daySummaries(filteredExpenses) }
    val filteredTotal = remember(filteredExpenses) { ExpenseCalculator.sumExpenses(filteredExpenses) }
    val catBreakdown = remember(filteredExpenses, state.categories) {
        ExpenseCalculator.categoryBreakdown(filteredExpenses, state.categories)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daily Expenses", style = MaterialTheme.typography.headlineLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !viewAllMode,
                            onClick = { viewAllMode = false },
                            label = { Text("By Date") }
                        )
                        FilterChip(
                            selected = viewAllMode,
                            onClick = { viewAllMode = true },
                            label = { Text("All") }
                        )
                    }
                }
            }

            // Search Bar + Multi-Filter Toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            if (it.isNotBlank() && !viewAllMode) viewAllMode = true
                        },
                        placeholder = { Text("Search name, category, amount, payment...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("daily_search_input")
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (showFilters || selectedCatId != null || selectedPmId != null || minAmtText.isNotEmpty() || maxAmtText.isNotEmpty())
                            MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        IconButton(
                            onClick = { showFilters = !showFilters },
                            modifier = Modifier.testTag("toggle_filters_button")
                        ) {
                            Icon(Icons.Filled.FilterList, contentDescription = "Filter expenses")
                        }
                    }
                }
            }

            // Expandable Multi-Filter Panel
            item {
                AnimatedVisibility(visible = showFilters) {
                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Advanced Filters", style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = {
                                    searchQuery = ""
                                    selectedCatId = null
                                    selectedPmId = null
                                    minAmtText = ""
                                    maxAmtText = ""
                                    rangeStartKey = null
                                    rangeEndKey = null
                                }) {
                                    Text("Reset All")
                                }
                            }
                            Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedCatId == null,
                                    onClick = { selectedCatId = null },
                                    label = { Text("All") }
                                )
                                state.categories.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCatId == cat.id,
                                        onClick = { selectedCatId = if (selectedCatId == cat.id) null else cat.id },
                                        label = { Text(cat.name) }
                                    )
                                }
                            }

                            Text("Payment Method", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedPmId == null,
                                    onClick = { selectedPmId = null },
                                    label = { Text("All") }
                                )
                                state.paymentMethods.forEach { pm ->
                                    FilterChip(
                                        selected = selectedPmId == pm.id,
                                        onClick = { selectedPmId = if (selectedPmId == pm.id) null else pm.id },
                                        label = { Text(pm.name) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = minAmtText,
                                    onValueChange = { minAmtText = it },
                                    label = { Text("Min Amount") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = maxAmtText,
                                    onValueChange = { maxAmtText = it },
                                    label = { Text("Max Amount") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (viewAllMode) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { showRangeStartPicker = true },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(rangeStartKey?.let { DateUtils.formatDisplayDate(it) } ?: "From Date")
                                    }
                                    OutlinedButton(
                                        onClick = { showRangeEndPicker = true },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(rangeEndKey?.let { DateUtils.formatDisplayDate(it) } ?: "To Date")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Date Navigator Strip (By Date Mode)
            if (!viewAllMode) {
                item {
                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { selectedDateKey = DateUtils.addDays(selectedDateKey, -1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                            }
                            TextButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = DateUtils.formatDayHeader(selectedDateKey),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(onClick = { selectedDateKey = DateUtils.addDays(selectedDateKey, 1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                            }
                        }
                    }
                }
            }

            // Summary Bar + Category-Wise Chips for selection
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (viewAllMode) "FILTERED TOTAL" else "DAY TOTAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = CurrencyFormatter.format(filteredTotal, currency),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondary,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${filteredExpenses.size} txn(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (catBreakdown.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                catBreakdown.forEach { b ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(Color(b.category.colorHex), RoundedCornerShape(4.dp))
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "${b.category.name}: ${CurrencyFormatter.format(b.total, currency)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (daySummaries.isEmpty()) {
                item {
                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStatePanel(
                            title = if (viewAllMode) "No matching expenses" else "No expenses on this date",
                            subtitle = if (viewAllMode)
                                "Try clearing your search text or adjusting active filters."
                            else
                                "Tap below to record an expense for ${DateUtils.formatDisplayDate(selectedDateKey)}.",
                            actionLabel = if (!viewAllMode) "Add Expense" else null,
                            onAction = if (!viewAllMode) ({ onAddExpenseForDate(selectedDateKey) }) else null
                        )
                    }
                }
            } else {
                daySummaries.forEach { summary ->
                    item(key = "header_${summary.dateKey}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateUtils.formatDayHeader(summary.dateKey),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = CurrencyFormatter.format(summary.total, currency),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    items(summary.expenses, key = { it.id }) { expense ->
                        ExpenseRowItem(
                            expense = expense,
                            category = state.categoryMap[expense.categoryId],
                            subcategory = expense.subcategoryId?.let { state.subcategoryMap[it] },
                            paymentMethod = state.paymentMap[expense.paymentMethodId],
                            currencyCode = currency,
                            onEdit = { onEditExpense(expense) },
                            onDelete = { onRequestDeleteExpense(expense) },
                            showDate = false
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        HisabDatePickerDialog(
            initialDateKey = selectedDateKey,
            onDateSelected = {
                selectedDateKey = it
                viewAllMode = false
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showRangeStartPicker) {
        HisabDatePickerDialog(
            initialDateKey = rangeStartKey ?: DateUtils.todayKey(),
            onDateSelected = { rangeStartKey = it; showRangeStartPicker = false },
            onDismiss = { showRangeStartPicker = false }
        )
    }

    if (showRangeEndPicker) {
        HisabDatePickerDialog(
            initialDateKey = rangeEndKey ?: DateUtils.todayKey(),
            onDateSelected = { rangeEndKey = it; showRangeEndPicker = false },
            onDismiss = { showRangeEndPicker = false }
        )
    }
}

private fun activeSearchOrRange(query: String, start: Int?, end: Int?): Boolean {
    return query.isNotBlank() || start != null || end != null
}
