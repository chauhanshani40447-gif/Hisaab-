package com.example.domain

import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentMethodEntity
import kotlin.math.abs

enum class BudgetAlertLevel { NORMAL, WARNING_80, EXCEEDED_100 }

data class BudgetStatus(
    val label: String,
    val spent: Double,
    val budget: Double,
    val percentage: Double,
    val level: BudgetAlertLevel,
    val remaining: Double,
    val categoryId: Long? = null
)

data class CategoryBreakdown(
    val category: CategoryEntity,
    val total: Double,
    val count: Int,
    val sharePercent: Double,
    val average: Double
)

data class DaySummary(
    val dateKey: Int,
    val total: Double,
    val count: Int,
    val expenses: List<ExpenseEntity>
)

data class MonthSummary(
    val year: Int,
    val month: Int,
    val label: String,
    val total: Double,
    val count: Int
)

data class DashboardMetrics(
    val totalAllTime: Double,
    val totalTransactions: Int,
    val todayTotal: Double,
    val yesterdayTotal: Double,
    val thisWeekTotal: Double,
    val thisMonthTotal: Double,
    val thisYearTotal: Double,
    val highestCategory: CategoryBreakdown?,
    val recentTransactions: List<ExpenseEntity>,
    val categorySummary: List<CategoryBreakdown>,
    val monthlySeries: List<MonthSummary>,
    val last7DaysSeries: List<DaySummary>,
    val monthBudgetStatus: BudgetStatus?,
    val categoryBudgetAlerts: List<BudgetStatus>,
    val prevMonthComparisonPercent: Double?,
    val savingsInsight: String?
)

data class ExpenseFilter(
    val query: String = "",
    val categoryId: Long? = null,
    val subcategoryId: Long? = null,
    val paymentMethodId: Long? = null,
    val minAmount: Double? = null,
    val maxAmount: Double? = null,
    val startDateKey: Int? = null,
    val endDateKey: Int? = null
) {
    val isActive: Boolean
        get() = query.isNotBlank() ||
            categoryId != null ||
            subcategoryId != null ||
            paymentMethodId != null ||
            minAmount != null ||
            maxAmount != null ||
            startDateKey != null ||
            endDateKey != null
}

/**
 * Single source of truth for every HisabBook financial calculation.
 * Operates exclusively on the user's underlying ExpenseEntity records so totals never double-count.
 */
object ExpenseCalculator {

    fun sumExpenses(expenses: List<ExpenseEntity>): Double {
        var total = 0.0
        for (e in expenses) total += e.amount
        return total
    }

    fun filterByDateRange(
        expenses: List<ExpenseEntity>,
        startDateKey: Int,
        endDateKey: Int
    ): List<ExpenseEntity> {
        val lo = minOf(startDateKey, endDateKey)
        val hi = maxOf(startDateKey, endDateKey)
        return expenses.filter { it.dateKey in lo..hi }
    }

    fun computeBudgetStatus(
        label: String,
        spent: Double,
        budget: Double,
        categoryId: Long? = null
    ): BudgetStatus? {
        if (budget <= 0.0) return null
        val pct = (spent / budget) * 100.0
        val level = when {
            pct >= 100.0 -> BudgetAlertLevel.EXCEEDED_100
            pct >= 80.0 -> BudgetAlertLevel.WARNING_80
            else -> BudgetAlertLevel.NORMAL
        }
        return BudgetStatus(
            label = label,
            spent = spent,
            budget = budget,
            percentage = pct,
            level = level,
            remaining = budget - spent,
            categoryId = categoryId
        )
    }

    fun categoryBreakdown(
        expenses: List<ExpenseEntity>,
        categories: List<CategoryEntity>
    ): List<CategoryBreakdown> {
        val grandTotal = sumExpenses(expenses)
        val grouped = expenses.groupBy { it.categoryId }
        return categories.mapNotNull { cat ->
            val list = grouped[cat.id].orEmpty()
            if (list.isEmpty()) null
            else {
                val total = sumExpenses(list)
                CategoryBreakdown(
                    category = cat,
                    total = total,
                    count = list.size,
                    sharePercent = if (grandTotal > 0.0) (total / grandTotal) * 100.0 else 0.0,
                    average = total / list.size
                )
            }
        }.sortedByDescending { it.total }
    }

    fun daySummaries(expenses: List<ExpenseEntity>): List<DaySummary> {
        return expenses
            .groupBy { it.dateKey }
            .entries
            .sortedByDescending { it.key }
            .map { (key, list) ->
                val sortedList = list.sortedWith(
                    compareByDescending<ExpenseEntity> { it.timeHour }
                        .thenByDescending { it.timeMinute }
                        .thenByDescending { it.id }
                )
                DaySummary(
                    dateKey = key,
                    total = sumExpenses(sortedList),
                    count = sortedList.size,
                    expenses = sortedList
                )
            }
    }

    fun monthlySeriesForYear(expenses: List<ExpenseEntity>, year: Int): List<MonthSummary> {
        val yearExpenses = expenses.filter { DateUtils.yearOf(it.dateKey) == year }
        val byMonth = yearExpenses.groupBy { DateUtils.monthOf(it.dateKey) }
        return (1..12).map { m ->
            val list = byMonth[m].orEmpty()
            MonthSummary(
                year = year,
                month = m,
                label = DateUtils.monthShortName(m),
                total = sumExpenses(list),
                count = list.size
            )
        }
    }

    fun monthlySeriesAcrossRange(
        expenses: List<ExpenseEntity>,
        startDateKey: Int,
        endDateKey: Int
    ): List<MonthSummary> {
        val filtered = filterByDateRange(expenses, startDateKey, endDateKey)
        return filtered
            .groupBy { DateUtils.yearOf(it.dateKey) to DateUtils.monthOf(it.dateKey) }
            .entries
            .sortedWith(compareBy({ it.key.first }, { it.key.second }))
            .map { (ym, list) ->
                MonthSummary(
                    year = ym.first,
                    month = ym.second,
                    label = "${DateUtils.monthShortName(ym.second)} ${ym.first % 100}",
                    total = sumExpenses(list),
                    count = list.size
                )
            }
    }

    fun lastNDaysSeries(expenses: List<ExpenseEntity>, days: Int = 7, todayKey: Int = DateUtils.todayKey()): List<DaySummary> {
        val byDate = expenses.groupBy { it.dateKey }
        return ((days - 1) downTo 0).map { offset ->
            val key = DateUtils.addDays(todayKey, -offset)
            val list = byDate[key].orEmpty()
            DaySummary(
                dateKey = key,
                total = sumExpenses(list),
                count = list.size,
                expenses = list
            )
        }
    }

    fun comparisonPercent(current: Double, previous: Double): Double? {
        if (previous <= 0.0) return null
        return ((current - previous) / previous) * 100.0
    }

    fun applyFilter(
        expenses: List<ExpenseEntity>,
        filter: ExpenseFilter,
        categoryMap: Map<Long, CategoryEntity>,
        paymentMap: Map<Long, PaymentMethodEntity>
    ): List<ExpenseEntity> {
        val q = filter.query.trim().lowercase()
        return expenses.filter { e ->
            val matchesDate = (filter.startDateKey == null || e.dateKey >= filter.startDateKey) &&
                (filter.endDateKey == null || e.dateKey <= filter.endDateKey)
            val matchesCat = filter.categoryId == null || e.categoryId == filter.categoryId
            val matchesSub = filter.subcategoryId == null || e.subcategoryId == filter.subcategoryId
            val matchesPm = filter.paymentMethodId == null || e.paymentMethodId == filter.paymentMethodId
            val matchesMin = filter.minAmount == null || e.amount >= filter.minAmount
            val matchesMax = filter.maxAmount == null || e.amount <= filter.maxAmount
            val matchesQuery = if (q.isEmpty()) true else {
                val catName = categoryMap[e.categoryId]?.name?.lowercase().orEmpty()
                val pmName = paymentMap[e.paymentMethodId]?.name?.lowercase().orEmpty()
                val amountStr = e.amount.toString()
                val dateStr = DateUtils.formatDisplayDate(e.dateKey).lowercase()
                e.title.lowercase().contains(q) ||
                    e.notes.lowercase().contains(q) ||
                    catName.contains(q) ||
                    pmName.contains(q) ||
                    amountStr.contains(q) ||
                    dateStr.contains(q)
            }
            matchesDate && matchesCat && matchesSub && matchesPm && matchesMin && matchesMax && matchesQuery
        }
    }

    fun computeDashboard(
        expenses: List<ExpenseEntity>,
        categories: List<CategoryEntity>,
        monthlyBudget: Double,
        monthlyIncomeEstimate: Double,
        currencyCode: String,
        todayKey: Int = DateUtils.todayKey()
    ): DashboardMetrics {
        val yesterday = DateUtils.yesterdayKey(todayKey)
        val (weekStart, weekEnd) = DateUtils.weekRange(todayKey)
        val year = DateUtils.yearOf(todayKey)
        val month = DateUtils.monthOf(todayKey)
        val (monthStart, monthEnd) = DateUtils.monthRange(year, month)
        val (prevY, prevM) = DateUtils.previousMonth(year, month)
        val (prevStart, prevEnd) = DateUtils.monthRange(prevY, prevM)
        val (yearStart, yearEnd) = DateUtils.yearRange(year)

        val todayTotal = sumExpenses(expenses.filter { it.dateKey == todayKey })
        val yesterdayTotal = sumExpenses(expenses.filter { it.dateKey == yesterday })
        val weekTotal = sumExpenses(filterByDateRange(expenses, weekStart, weekEnd))
        val monthExpenses = filterByDateRange(expenses, monthStart, monthEnd)
        val monthTotal = sumExpenses(monthExpenses)
        val prevMonthTotal = sumExpenses(filterByDateRange(expenses, prevStart, prevEnd))
        val yearTotal = sumExpenses(filterByDateRange(expenses, yearStart, yearEnd))

        val breakdown = categoryBreakdown(monthExpenses, categories)
        val highest = breakdown.firstOrNull()

        val monthBudgetStatus = computeBudgetStatus("Monthly Budget", monthTotal, monthlyBudget)
        val catAlerts = categories.mapNotNull { cat ->
            if (cat.monthlyBudget <= 0.0) null
            else {
                val spent = sumExpenses(monthExpenses.filter { it.categoryId == cat.id })
                computeBudgetStatus(cat.name, spent, cat.monthlyBudget, cat.id)
            }
        }.filter { it.level != BudgetAlertLevel.NORMAL }
            .sortedByDescending { it.percentage }

        val cmp = comparisonPercent(monthTotal, prevMonthTotal)
        val savingsInsight = buildSavingsInsight(
            monthTotal = monthTotal,
            prevMonthTotal = prevMonthTotal,
            monthlyBudget = monthlyBudget,
            monthlyIncome = monthlyIncomeEstimate,
            currencyCode = currencyCode,
            topCategory = highest
        )

        return DashboardMetrics(
            totalAllTime = sumExpenses(expenses),
            totalTransactions = expenses.size,
            todayTotal = todayTotal,
            yesterdayTotal = yesterdayTotal,
            thisWeekTotal = weekTotal,
            thisMonthTotal = monthTotal,
            thisYearTotal = yearTotal,
            highestCategory = highest,
            recentTransactions = expenses.take(6),
            categorySummary = breakdown,
            monthlySeries = monthlySeriesForYear(expenses, year),
            last7DaysSeries = lastNDaysSeries(expenses, 7, todayKey),
            monthBudgetStatus = monthBudgetStatus,
            categoryBudgetAlerts = catAlerts,
            prevMonthComparisonPercent = cmp,
            savingsInsight = savingsInsight
        )
    }

    private fun buildSavingsInsight(
        monthTotal: Double,
        prevMonthTotal: Double,
        monthlyBudget: Double,
        monthlyIncome: Double,
        currencyCode: String,
        topCategory: CategoryBreakdown?
    ): String? {
        if (monthTotal <= 0.0) {
            return "Add your first expense this month to unlock live savings & spending insights."
        }
        return when {
            monthlyIncome > 0.0 && monthTotal < monthlyIncome -> {
                val saved = monthlyIncome - monthTotal
                val rate = (saved / monthlyIncome) * 100.0
                "Projected savings of ${CurrencyFormatter.format(saved, currencyCode)} (${rate.toInt()}% of income) this month."
            }
            monthlyIncome > 0.0 && monthTotal >= monthlyIncome -> {
                val over = monthTotal - monthlyIncome
                "Spending exceeds income estimate by ${CurrencyFormatter.format(over, currencyCode)}. Review ${topCategory?.category?.name ?: "top categories"}."
            }
            prevMonthTotal > 0.0 && monthTotal < prevMonthTotal -> {
                val saved = prevMonthTotal - monthTotal
                "You've spent ${CurrencyFormatter.format(saved, currencyCode)} less than last month so far — keep it up!"
            }
            prevMonthTotal > 0.0 && monthTotal > prevMonthTotal -> {
                val diff = monthTotal - prevMonthTotal
                val pct = abs((diff / prevMonthTotal) * 100.0).toInt()
                "Spending is $pct% higher (+${CurrencyFormatter.format(diff, currencyCode)}) than last month. Top driver: ${topCategory?.category?.name ?: "N/A"}."
            }
            monthlyBudget > 0.0 && monthTotal < monthlyBudget -> {
                val left = monthlyBudget - monthTotal
                "${CurrencyFormatter.format(left, currencyCode)} remaining in your monthly budget."
            }
            else -> {
                topCategory?.let {
                    "${it.category.name} accounts for ${it.sharePercent.toInt()}% of this month's spending."
                }
            }
        }
    }
}
