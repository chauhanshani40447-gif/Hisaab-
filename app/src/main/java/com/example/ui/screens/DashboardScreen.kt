package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseEntity
import com.example.domain.BudgetAlertLevel
import com.example.domain.CurrencyFormatter
import com.example.domain.DateUtils
import com.example.domain.ExpenseCalculator
import com.example.ui.UserWorkspaceState
import com.example.ui.components.BudgetStatusCard
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ChartPoint
import com.example.ui.components.DailyTrendLineChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExpenseRowItem
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.HisabCard
import com.example.ui.components.InteractiveBarChart
import com.example.ui.components.iconForKey
import com.example.ui.theme.LocalHisabColors
import kotlin.math.abs

@Composable
fun DashboardScreen(
    state: UserWorkspaceState,
    onAddExpense: () -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onRequestDeleteExpense: (ExpenseEntity) -> Unit,
    onNavigateDaily: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateBudgets: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val settings = state.settings
    val currency = state.currencyCode
    val extra = LocalHisabColors.current
    val todayKey = DateUtils.todayKey()

    val metrics = remember(
        state.expenses, state.categories, settings?.monthlyBudget,
        settings?.monthlyIncomeEstimate, currency, todayKey
    ) {
        ExpenseCalculator.computeDashboard(
            expenses = state.expenses,
            categories = state.categories,
            monthlyBudget = settings?.monthlyBudget ?: 0.0,
            monthlyIncomeEstimate = settings?.monthlyIncomeEstimate ?: 0.0,
            currencyCode = currency,
            todayKey = todayKey
        )
    }

    val isDark = state.themeMode == "DARK"

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Greeting Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HisabBook",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val firstName = state.user?.fullName?.substringBefore(" ").orEmpty().ifBlank { "Friend" }
                        Text(
                            text = "Namaste, $firstName · ${DateUtils.formatMonthYear(DateUtils.yearOf(todayKey), DateUtils.monthOf(todayKey))}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("toggle_theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Toggle light or dark mode",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Hero Navy Balance Card (This Month + All-Time Total + Prev Month Delta)
            item {
                HeroGradientCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "THIS MONTH'S EXPENSES",
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.heroOnMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                            metrics.prevMonthComparisonPercent?.let { pct ->
                                val down = pct <= 0.0
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (down) Color(0x3310B981) else Color(0x33F87171)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (down) Icons.AutoMirrored.Filled.TrendingDown else Icons.AutoMirrored.Filled.TrendingUp,
                                            contentDescription = null,
                                            tint = if (down) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${if (down) "" else "+"}${abs(pct).toInt()}% vs last mo",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (down) Color(0xFF6EE7B7) else Color(0xFFFCA5A5)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = CurrencyFormatter.format(metrics.thisMonthTotal, currency),
                            style = MaterialTheme.typography.displayLarge,
                            color = extra.heroOnText
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Total All-Time",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extra.heroOnMuted
                                )
                                Text(
                                    text = CurrencyFormatter.format(metrics.totalAllTime, currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = extra.heroOnText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "This Year (${DateUtils.yearOf(todayKey)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extra.heroOnMuted
                                )
                                Text(
                                    text = CurrencyFormatter.format(metrics.thisYearTotal, currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFF6EE7B7),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Summary KPI Grid (Today, Yesterday, This Week, Highest Category)
            if (settings?.showSummaryCards != false) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                label = "Today",
                                value = CurrencyFormatter.format(metrics.todayTotal, currency),
                                accent = extra.positive,
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateDaily
                            )
                            MetricTile(
                                label = "Yesterday",
                                value = CurrencyFormatter.format(metrics.yesterdayTotal, currency),
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateDaily
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                label = "This Week",
                                value = CurrencyFormatter.format(metrics.thisWeekTotal, currency),
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateReports
                            )
                            MetricTile(
                                label = "Top Category",
                                value = metrics.highestCategory?.let {
                                    "${it.category.name} (${CurrencyFormatter.formatCompact(it.total, currency)})"
                                } ?: "No data yet",
                                accent = Color(metrics.highestCategory?.category?.colorHex ?: 0xFFD97706L),
                                modifier = Modifier.weight(1f),
                                onClick = onNavigateReports
                            )
                        }
                    }
                }
            }

            // Budget Alert Banner (Monthly + 80%/100% category alerts)
            metrics.monthBudgetStatus?.let { status ->
                item {
                    BudgetStatusCard(
                        status = status,
                        currencyCode = currency,
                        onClick = onNavigateBudgets
                    )
                }
            }

            if (metrics.categoryBudgetAlerts.isNotEmpty()) {
                item {
                    val topAlert = metrics.categoryBudgetAlerts.first()
                    val isOver = topAlert.level == BudgetAlertLevel.EXCEEDED_100
                    Surface(
                        color = if (isOver) extra.dangerContainer else extra.warningContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNavigateBudgets)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.WarningAmber,
                                contentDescription = "Budget warning",
                                tint = if (isOver) extra.danger else extra.warning,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isOver)
                                        "${topAlert.label} exceeded budget (${topAlert.percentage.toInt()}%)"
                                    else
                                        "${topAlert.label} reached ${topAlert.percentage.toInt()}% of budget",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isOver) extra.danger else extra.warning,
                                    fontWeight = FontWeight.Bold
                                )
                                if (metrics.categoryBudgetAlerts.size > 1) {
                                    Text(
                                        text = "+${metrics.categoryBudgetAlerts.size - 1} more category alert(s). Tap to review budgets.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Savings Insight
            if (settings?.showSavingsInsight != false && !metrics.savingsInsight.isNullOrBlank()) {
                item {
                    Surface(
                        color = extra.positiveContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(extra.positive.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Savings,
                                    contentDescription = null,
                                    tint = extra.positive,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Savings Insight",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extra.positive,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = metrics.savingsInsight,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Expense Graph (12 months of current year)
            if (settings?.showMonthlyGraph != false) {
                item {
                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Monthly Expenses (${DateUtils.yearOf(todayKey)})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(onClick = onNavigateReports) {
                                    Text("Report")
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            InteractiveBarChart(
                                points = metrics.monthlySeries.map {
                                    ChartPoint(it.label.take(1), it.total, "${it.label} ${it.year}")
                                },
                                currencyCode = currency,
                                heightDp = 170
                            )
                        }
                    }
                }
            }

            // Daily Expense Graph (Last 7 days)
            if (settings?.showDailyGraph != false) {
                item {
                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Last 7 Days Trend",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(10.dp))
                            DailyTrendLineChart(
                                points = metrics.last7DaysSeries.map {
                                    ChartPoint(
                                        label = DateUtils.formatShortDay(it.dateKey).take(3),
                                        value = it.total,
                                        tooltipTitle = DateUtils.formatDisplayDate(it.dateKey)
                                    )
                                },
                                currencyCode = currency,
                                heightDp = 156
                            )
                        }
                    }
                }
            }

            // Category-Wise Summary Donut
            if (settings?.showCategorySummary != false && metrics.categorySummary.isNotEmpty()) {
                item {
                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Category Breakdown (This Month)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            CategoryDonutChart(
                                items = metrics.categorySummary,
                                currencyCode = currency
                            )
                            Spacer(Modifier.height(12.dp))
                            metrics.categorySummary.take(4).forEach { b ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(b.category.colorHex).copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = iconForKey(b.category.iconKey),
                                            contentDescription = null,
                                            tint = Color(b.category.colorHex),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = b.category.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = CurrencyFormatter.format(b.total, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Transactions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Transactions",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (state.expenses.isNotEmpty()) {
                        TextButton(onClick = onNavigateDaily) {
                            Text("View All")
                        }
                    }
                }
            }

            if (metrics.recentTransactions.isEmpty()) {
                item {
                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStatePanel(
                            title = "No expenses recorded yet",
                            subtitle = "Start tracking your daily household, bills, and personal spending in seconds.",
                            actionLabel = "Add First Expense",
                            onAction = onAddExpense
                        )
                    }
                }
            } else {
                items(metrics.recentTransactions, key = { it.id }) { expense ->
                    ExpenseRowItem(
                        expense = expense,
                        category = state.categoryMap[expense.categoryId],
                        subcategory = expense.subcategoryId?.let { state.subcategoryMap[it] },
                        paymentMethod = state.paymentMap[expense.paymentMethodId],
                        currencyCode = currency,
                        onEdit = { onEditExpense(expense) },
                        onDelete = { onRequestDeleteExpense(expense) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    HisabCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
