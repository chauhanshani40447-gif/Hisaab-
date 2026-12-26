package com.example

import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentMethodEntity
import com.example.domain.BudgetAlertLevel
import com.example.domain.CurrencyFormatter
import com.example.domain.DateUtils
import com.example.domain.ExpenseCalculator
import com.example.domain.ExpenseFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseCalculatorTest {

    private val cats = listOf(
        CategoryEntity(id = 1, userId = 1, name = "Household", iconKey = "home", colorHex = 0xFF0F2942, monthlyBudget = 1000.0),
        CategoryEntity(id = 2, userId = 1, name = "Transportation", iconKey = "directions_car", colorHex = 0xFF0284C7, monthlyBudget = 500.0),
    )

    private val pms = listOf(
        PaymentMethodEntity(id = 1, userId = 1, name = "UPI", iconKey = "qr_code_2"),
        PaymentMethodEntity(id = 2, userId = 1, name = "Cash", iconKey = "payments"),
    )

    @Test
    fun indianNumberFormatting_formatsLakhsAndCroresProperly() {
        assertEquals("₹0", CurrencyFormatter.format(0.0, "INR"))
        assertEquals("₹999", CurrencyFormatter.format(999.0, "INR"))
        assertEquals("₹1,000", CurrencyFormatter.format(1000.0, "INR"))
        assertEquals("₹1,00,000", CurrencyFormatter.format(100_000.0, "INR"))
        assertEquals("₹12,34,567.5", CurrencyFormatter.format(1_234_567.50, "INR"))
        assertEquals("-₹50,000", CurrencyFormatter.format(-50_000.0, "INR"))
    }

    @Test
    fun quarterBoundaries_matchCalendarQuarters() {
        assertEquals(20260101 to 20260331, DateUtils.quarterRange(2026, 1))
        assertEquals(20260401 to 20260630, DateUtils.quarterRange(2026, 2))
        assertEquals(20260701 to 20260930, DateUtils.quarterRange(2026, 3))
        assertEquals(20261001 to 20261231, DateUtils.quarterRange(2026, 4))
    }

    @Test
    fun dashboardTotals_andBudgetAlerts_calculateAccuratelyWithoutDoubleCounting() {
        val today = 20261225
        val expenses = listOf(
            ExpenseEntity(id = 1, userId = 1, title = "Groceries", amount = 850.0, categoryId = 1, paymentMethodId = 1, dateKey = 20261225),
            ExpenseEntity(id = 2, userId = 1, title = "Milk", amount = 50.0, categoryId = 1, paymentMethodId = 2, dateKey = 20261224),
            ExpenseEntity(id = 3, userId = 1, title = "Petrol", amount = 600.0, categoryId = 2, paymentMethodId = 1, dateKey = 20261210),
            ExpenseEntity(id = 4, userId = 1, title = "November Rent", amount = 10000.0, categoryId = 1, paymentMethodId = 1, dateKey = 20261105),
            ExpenseEntity(id = 5, userId = 1, title = "Last Year Trip", amount = 5000.0, categoryId = 2, paymentMethodId = 1, dateKey = 20250615),
        )

        val metrics = ExpenseCalculator.computeDashboard(
            expenses = expenses,
            categories = cats,
            monthlyBudget = 1500.0,
            monthlyIncomeEstimate = 5000.0,
            currencyCode = "INR",
            todayKey = today
        )

        assertEquals(850.0, metrics.todayTotal, 0.001)
        assertEquals(50.0, metrics.yesterdayTotal, 0.001)
        assertEquals(900.0, metrics.thisWeekTotal, 0.001) // Mon Dec 21 - Sun Dec 27
        assertEquals(1500.0, metrics.thisMonthTotal, 0.001)
        assertEquals(11500.0, metrics.thisYearTotal, 0.001)
        assertEquals(16500.0, metrics.totalAllTime, 0.001)
        assertEquals("Household", metrics.highestCategory?.category?.name)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, metrics.monthBudgetStatus?.level)

        // Category alerts: Household 900/1000 = 90% (WARNING_80), Transport 600/500 = 120% (EXCEEDED_100)
        assertEquals(2, metrics.categoryBudgetAlerts.size)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, metrics.categoryBudgetAlerts[0].level)
        assertEquals(BudgetAlertLevel.WARNING_80, metrics.categoryBudgetAlerts[1].level)
    }

    @Test
    fun combinedFilters_respectQueryCategoryPaymentAmountAndInclusiveDates() {
        val expenses = listOf(
            ExpenseEntity(id = 1, userId = 1, title = "Fresh Milk", amount = 60.0, categoryId = 1, paymentMethodId = 1, dateKey = 20261201),
            ExpenseEntity(id = 2, userId = 1, title = "Organic Milk", amount = 120.0, categoryId = 1, paymentMethodId = 2, dateKey = 20261205),
            ExpenseEntity(id = 3, userId = 1, title = "Petrol", amount = 500.0, categoryId = 2, paymentMethodId = 1, dateKey = 20261205),
        )
        val filter = ExpenseFilter(
            query = "milk",
            categoryId = 1L,
            paymentMethodId = 1L,
            minAmount = 50.0,
            maxAmount = 100.0,
            startDateKey = 20261201,
            endDateKey = 20261205
        )
        val result = ExpenseCalculator.applyFilter(expenses, filter, cats.associateBy { it.id }, pms.associateBy { it.id })
        assertEquals(1, result.size)
        assertEquals("Fresh Milk", result.first().title)
    }

    @Test
    fun zeroBudget_returnsNullStatus() {
        assertNull(ExpenseCalculator.computeBudgetStatus("None", 500.0, 0.0))
        assertNotNull(ExpenseCalculator.computeBudgetStatus("Valid", 500.0, 1000.0))
    }
}
