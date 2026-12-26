package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.SubcategoryEntity
import com.example.domain.BudgetAlertLevel
import com.example.domain.CurrencyFormatter
import com.example.domain.DateUtils
import com.example.domain.ExpenseCalculator
import com.example.ui.UserWorkspaceState
import com.example.ui.components.CategoryIconOptions
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.HisabCard
import com.example.ui.components.iconForKey
import com.example.ui.theme.CategoryPalette
import com.example.ui.theme.LocalHisabColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(
    state: UserWorkspaceState,
    onAddCategory: (name: String, iconKey: String, colorHex: Long, budget: Double) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    onAddSubcategory: (categoryId: Long, name: String) -> Unit,
    onRenameSubcategory: (SubcategoryEntity, String) -> Unit,
    onDeleteSubcategory: (Long) -> Unit
) {
    val currency = state.currencyCode
    val extra = LocalHisabColors.current
    val today = DateUtils.todayKey()
    val (mStart, mEnd) = DateUtils.monthRange(DateUtils.yearOf(today), DateUtils.monthOf(today))
    val monthExpenses = remember(state.expenses, mStart, mEnd) {
        ExpenseCalculator.filterByDateRange(state.expenses, mStart, mEnd)
    }

    var expandedIds by remember { mutableStateOf(setOf<Long>()) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var addSubForCat by remember { mutableStateOf<CategoryEntity?>(null) }
    var editingSub by remember { mutableStateOf<SubcategoryEntity?>(null) }
    var deletingSub by remember { mutableStateOf<SubcategoryEntity?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Categories", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Tap a category to manage subcategories & budgets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddCategoryDialog = true },
                        modifier = Modifier.testTag("add_category_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            }

            items(state.categories, key = { it.id }) { cat ->
                val subs = state.subcategories.filter { it.categoryId == cat.id }
                val catAllTotal = ExpenseCalculator.sumExpenses(state.expenses.filter { it.categoryId == cat.id })
                val catMonthTotal = ExpenseCalculator.sumExpenses(monthExpenses.filter { it.categoryId == cat.id })
                val budgetStatus = ExpenseCalculator.computeBudgetStatus(cat.name, catMonthTotal, cat.monthlyBudget, cat.id)
                val expanded = expandedIds.contains(cat.id)
                val catColor = Color(cat.colorHex)

                HisabCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        expandedIds = if (expanded) expandedIds - cat.id else expandedIds + cat.id
                    }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(iconForKey(cat.iconKey), contentDescription = cat.name, tint = catColor, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${subs.size} subcategories · All-time ${CurrencyFormatter.format(catAllTotal, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    CurrencyFormatter.format(catMonthTotal, currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("this mo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }

                        if (budgetStatus != null) {
                            Spacer(Modifier.height(10.dp))
                            val barColor = when (budgetStatus.level) {
                                BudgetAlertLevel.EXCEEDED_100 -> extra.danger
                                BudgetAlertLevel.WARNING_80 -> extra.warning
                                BudgetAlertLevel.NORMAL -> extra.positive
                            }
                            LinearProgressIndicator(
                                progress = { (budgetStatus.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "Budget: ${CurrencyFormatter.format(cat.monthlyBudget, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${budgetStatus.percentage.toInt()}% used",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = barColor
                                )
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { editingCategory = cat },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit / Budget")
                                    }
                                    OutlinedButton(
                                        onClick = { addSubForCat = cat },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Subcategory")
                                    }
                                    IconButton(onClick = { deletingCategory = cat }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                if (subs.isEmpty()) {
                                    Text(
                                        "No subcategories yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        subs.forEach { sub ->
                                            val subTotal = ExpenseCalculator.sumExpenses(monthExpenses.filter { it.subcategoryId == sub.id })
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.clickable { editingSub = sub }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = if (subTotal > 0) "${sub.name} · ${CurrencyFormatter.formatCompact(subTotal, currency)}" else sub.name,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                    IconButton(onClick = { deletingSub = sub }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${sub.name}", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        CategoryEditorDialog(
            title = "New Category",
            initialName = "",
            initialIcon = "category",
            initialColor = 0xFF0E9F6E,
            initialBudget = 0.0,
            onSave = { name, icon, color, budget ->
                onAddCategory(name, icon, color, budget)
                showAddCategoryDialog = false
            },
            onDismiss = { showAddCategoryDialog = false }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorDialog(
            title = "Edit Category",
            initialName = cat.name,
            initialIcon = cat.iconKey,
            initialColor = cat.colorHex,
            initialBudget = cat.monthlyBudget,
            onSave = { name, icon, color, budget ->
                onUpdateCategory(cat.copy(name = name, iconKey = icon, colorHex = color, monthlyBudget = budget))
                editingCategory = null
            },
            onDismiss = { editingCategory = null }
        )
    }

    deletingCategory?.let { cat ->
        ConfirmDeleteDialog(
            title = "Delete \"${cat.name}\"?",
            message = "Categories with recorded expenses cannot be deleted until those expenses are removed.",
            onConfirm = {
                onDeleteCategory(cat.id)
                deletingCategory = null
            },
            onDismiss = { deletingCategory = null }
        )
    }

    addSubForCat?.let { cat ->
        SimpleTextDialog(
            title = "Add Subcategory to ${cat.name}",
            label = "Subcategory Name",
            initialValue = "",
            onConfirm = { name ->
                onAddSubcategory(cat.id, name)
                addSubForCat = null
            },
            onDismiss = { addSubForCat = null }
        )
    }

    editingSub?.let { sub ->
        SimpleTextDialog(
            title = "Rename Subcategory",
            label = "New Name",
            initialValue = sub.name,
            onConfirm = { name ->
                onRenameSubcategory(sub, name)
                editingSub = null
            },
            onDismiss = { editingSub = null }
        )
    }

    deletingSub?.let { sub ->
        ConfirmDeleteDialog(
            title = "Delete \"${sub.name}\"?",
            message = "Existing expenses will keep their category but clear this subcategory tag.",
            onConfirm = {
                onDeleteSubcategory(sub.id)
                deletingSub = null
            },
            onDismiss = { deletingSub = null }
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    title: String,
    initialName: String,
    initialIcon: String,
    initialColor: Long,
    initialBudget: Double,
    onSave: (String, String, Long, Double) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var iconKey by remember { mutableStateOf(initialIcon) }
    var colorHex by remember { mutableLongStateOf(initialColor) }
    var budgetText by remember { mutableStateOf(if (initialBudget > 0) initialBudget.toLong().toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Monthly Budget (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Icon", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconOptions.forEach { (key, icon) ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Icon(icon, contentDescription = key, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
                Text("Color", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryPalette.forEach { c ->
                        val hex = (c.alpha * 255).toLong() shl 24 or
                            ((c.red * 255).toLong() shl 16) or
                            ((c.green * 255).toLong() shl 8) or
                            (c.blue * 255).toLong()
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (colorHex == hex) {
                                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color.White))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val b = budgetText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    if (name.trim().isNotEmpty()) onSave(name.trim(), iconKey, colorHex, b)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SimpleTextDialog(
    title: String,
    label: String,
    initialValue: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { if (value.trim().isNotEmpty()) onConfirm(value.trim()) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
