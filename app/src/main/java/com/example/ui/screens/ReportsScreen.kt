package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseEntity
import com.example.domain.CategoryBreakdown
import com.example.domain.CurrencyFormatter
import com.example.domain.DateUtils
import com.example.domain.ExpenseCalculator
import com.example.domain.ExportManager
import com.example.ui.UserWorkspaceState
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ChartPoint
import com.example.ui.components.ComparisonBarChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExpenseRowItem
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.HisabCard
import com.example.ui.components.HisabDatePickerDialog
import com.example.ui.components.InteractiveBarChart
import com.example.ui.theme.LocalHisabColors
import kotlin.math.abs

@Composable
fun ReportsScreen(
    state: UserWorkspaceState,
    onEditExpense: (ExpenseEntity) -> Unit,
    onRequestDeleteExpense: (ExpenseEntity) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = state.currencyCode
    val today = DateUtils.todayKey()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Monthly", "Quarterly", "Yearly", "Custom", "Category")

    // Monthly state
    var monthYear by remember { mutableIntStateOf(DateUtils.yearOf(today)) }
    var monthNum by remember { mutableIntStateOf(DateUtils.monthOf(today)) }

    // Quarterly state
    var quarterYear by remember { mutableIntStateOf(DateUtils.yearOf(today)) }
    var quarterNum by remember { mutableIntStateOf(DateUtils.quarterOfMonth(DateUtils.monthOf(today))) }

    // Yearly state
    var reportYear by remember { mutableIntStateOf(DateUtils.yearOf(today)) }

    // Custom range state
    var customStart by remember { mutableIntStateOf(DateUtils.addDays(today, -30)) }
    var customEnd by remember { mutableIntStateOf(today) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    // Category drilldown state
    var drillCatId by remember(state.categories) { mutableStateOf(state.categories.firstOrNull()?.id) }
    var drillSubId by remember { mutableStateOf<Long?>(null) }
    var drillScope by remember { mutableIntStateOf(0) } // 0=Month, 1=Quarter, 2=Year, 3=Custom

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Financial Reports", style = MaterialTheme.typography.headlineLarge)
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) },
                    modifier = Modifier.testTag("report_tab_${title.lowercase()}")
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    // --- MONTHLY REPORT ---
                    0 -> {
                        val (mStart, mEnd) = DateUtils.monthRange(monthYear, monthNum)
                        val (pY, pM) = DateUtils.previousMonth(monthYear, monthNum)
                        val (pStart, pEnd) = DateUtils.monthRange(pY, pM)
                        val monthExpenses = ExpenseCalculator.filterByDateRange(state.expenses, mStart, mEnd)
                        val prevTotal = ExpenseCalculator.sumExpenses(ExpenseCalculator.filterByDateRange(state.expenses, pStart, pEnd))
                        val total = ExpenseCalculator.sumExpenses(monthExpenses)
                        val cmp = ExpenseCalculator.comparisonPercent(total, prevTotal)
                        val catBreakdown = ExpenseCalculator.categoryBreakdown(monthExpenses, state.categories)
                        val daySummaries = ExpenseCalculator.daySummaries(monthExpenses)
                        val highestDay = daySummaries.maxByOrNull { it.total }
                        val daysCount = DateUtils.daysInMonth(monthYear, monthNum)

                        item {
                            PeriodNavigator(
                                label = DateUtils.formatMonthYear(monthYear, monthNum),
                                onPrev = {
                                    val (ny, nm) = DateUtils.previousMonth(monthYear, monthNum)
                                    monthYear = ny; monthNum = nm
                                },
                                onNext = {
                                    val (ny, nm) = DateUtils.nextMonth(monthYear, monthNum)
                                    monthYear = ny; monthNum = nm
                                }
                            )
                        }

                        item {
                            ReportSummaryHero(
                                title = "MONTHLY TOTAL",
                                total = total,
                                count = monthExpenses.size,
                                currencyCode = currency,
                                comparisonPercent = cmp,
                                comparisonLabel = "vs ${DateUtils.monthShortName(pM)} $pY"
                            )
                        }

                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                QuickActionChip(
                                    label = "Print Monthly",
                                    icon = Icons.Filled.Print,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val pdf = ExportManager.generatePdfBytes(
                                            reportTitle = "Monthly Expense Report",
                                            subtitle = DateUtils.formatMonthYear(monthYear, monthNum),
                                            userName = state.user?.fullName ?: "User",
                                            expenses = monthExpenses,
                                            categories = state.categories,
                                            paymentMap = state.paymentMap,
                                            currencyCode = currency
                                        )
                                        ExportManager.printPdfReport(
                                            context,
                                            "HisabBook_${DateUtils.monthShortName(monthNum)}_$monthYear",
                                            pdf
                                        )
                                    }
                                )
                                QuickActionChip(
                                    label = "Share PDF",
                                    icon = Icons.Filled.Download,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val pdf = ExportManager.generatePdfBytes(
                                            reportTitle = "Monthly Expense Report",
                                            subtitle = DateUtils.formatMonthYear(monthYear, monthNum),
                                            userName = state.user?.fullName ?: "User",
                                            expenses = monthExpenses,
                                            categories = state.categories,
                                            paymentMap = state.paymentMap,
                                            currencyCode = currency
                                        )
                                        ExportManager.shareBytes(
                                            context,
                                            "HisabBook_${DateUtils.monthShortName(monthNum)}_$monthYear.pdf",
                                            "application/pdf",
                                            pdf
                                        )
                                        onNotify("PDF report ready to share")
                                    }
                                )
                            }
                        }

                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                InsightMiniCard(
                                    label = "Highest Day",
                                    value = highestDay?.let { DateUtils.formatDisplayDate(it.dateKey) } ?: "—",
                                    sub = highestDay?.let { CurrencyFormatter.format(it.total, currency) } ?: "No data",
                                    modifier = Modifier.weight(1f)
                                )
                                InsightMiniCard(
                                    label = "Top Category",
                                    value = catBreakdown.firstOrNull()?.category?.name ?: "—",
                                    sub = catBreakdown.firstOrNull()?.let { CurrencyFormatter.format(it.total, currency) } ?: "No data",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (monthExpenses.isEmpty()) {
                            item {
                                HisabCard {
                                    EmptyStatePanel(
                                        title = "No expenses for ${DateUtils.formatMonthYear(monthYear, monthNum)}",
                                        subtitle = "Select another month or record a transaction to view charts and breakdowns."
                                    )
                                }
                            }
                        } else {
                            item {
                                val dayMap = daySummaries.associateBy { DateUtils.dayOf(it.dateKey) }
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Daily Breakdown", style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(8.dp))
                                        InteractiveBarChart(
                                            points = (1..daysCount).map { d ->
                                                ChartPoint(
                                                    label = if (d == 1 || d % 5 == 0 || d == daysCount) d.toString() else "",
                                                    value = dayMap[d]?.total ?: 0.0,
                                                    tooltipTitle = "$d ${DateUtils.monthShortName(monthNum)}"
                                                )
                                            },
                                            currencyCode = currency,
                                            heightDp = 165
                                        )
                                    }
                                }
                            }
                            item {
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Category Breakdown", style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryDonutChart(catBreakdown, currency)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryListRows(catBreakdown, currency)
                                    }
                                }
                            }
                            item { Text("Daily Totals", style = MaterialTheme.typography.titleMedium) }
                            items(daySummaries, key = { it.dateKey }) { ds ->
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(DateUtils.formatDayHeader(ds.dateKey), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text("${ds.count} transaction(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            CurrencyFormatter.format(ds.total, currency),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- QUARTERLY REPORT ---
                    1 -> {
                        val (qStart, qEnd) = DateUtils.quarterRange(quarterYear, quarterNum)
                        val qExpenses = ExpenseCalculator.filterByDateRange(state.expenses, qStart, qEnd)
                        val total = ExpenseCalculator.sumExpenses(qExpenses)
                        val catBreakdown = ExpenseCalculator.categoryBreakdown(qExpenses, state.categories)
                        val startMonth = (quarterNum - 1) * 3 + 1
                        val quarterMonths = (startMonth..(startMonth + 2)).map { m ->
                            val (ms, me) = DateUtils.monthRange(quarterYear, m)
                            ChartPoint(
                                label = DateUtils.monthShortName(m),
                                value = ExpenseCalculator.sumExpenses(ExpenseCalculator.filterByDateRange(qExpenses, ms, me)),
                                tooltipTitle = DateUtils.formatMonthYear(quarterYear, m)
                            )
                        }

                        item {
                            PeriodNavigator(
                                label = "$quarterYear · ${DateUtils.quarterLabel(quarterNum)}",
                                onPrev = {
                                    if (quarterNum == 1) { quarterYear--; quarterNum = 4 } else quarterNum--
                                },
                                onNext = {
                                    if (quarterNum == 4) { quarterYear++; quarterNum = 1 } else quarterNum++
                                }
                            )
                        }

                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (1..4).forEach { q ->
                                    FilterChip(
                                        selected = quarterNum == q,
                                        onClick = { quarterNum = q },
                                        label = { Text("Q$q") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        item {
                            ReportSummaryHero(
                                title = "QUARTERLY TOTAL · Q$quarterNum $quarterYear",
                                total = total,
                                count = qExpenses.size,
                                currencyCode = currency
                            )
                        }

                        if (qExpenses.isEmpty()) {
                            item {
                                HisabCard {
                                    EmptyStatePanel(
                                        title = "No expenses in Q$quarterNum $quarterYear",
                                        subtitle = "Switch quarters or add transactions to inspect quarterly totals."
                                    )
                                }
                            }
                        } else {
                            item {
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Month-by-Month in Q$quarterNum", style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(8.dp))
                                        InteractiveBarChart(quarterMonths, currency, heightDp = 170)
                                    }
                                }
                            }
                            item {
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Category Breakdown", style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryDonutChart(catBreakdown, currency)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryListRows(catBreakdown, currency)
                                    }
                                }
                            }
                        }
                    }

                    // --- YEARLY REPORT ---
                    2 -> {
                        val (yStart, yEnd) = DateUtils.yearRange(reportYear)
                        val (pyStart, pyEnd) = DateUtils.yearRange(reportYear - 1)
                        val yExpenses = ExpenseCalculator.filterByDateRange(state.expenses, yStart, yEnd)
                        val pyExpenses = ExpenseCalculator.filterByDateRange(state.expenses, pyStart, pyEnd)
                        val total = ExpenseCalculator.sumExpenses(yExpenses)
                        val prevTotal = ExpenseCalculator.sumExpenses(pyExpenses)
                        val yoyCmp = ExpenseCalculator.comparisonPercent(total, prevTotal)
                        val monthlySeries = ExpenseCalculator.monthlySeriesForYear(state.expenses, reportYear)
                        val prevMonthlySeries = ExpenseCalculator.monthlySeriesForYear(state.expenses, reportYear - 1)
                        val highestMonth = monthlySeries.maxByOrNull { it.total }?.takeIf { it.total > 0 }
                        val catBreakdown = ExpenseCalculator.categoryBreakdown(yExpenses, state.categories)

                        item {
                            PeriodNavigator(
                                label = "Year $reportYear",
                                onPrev = { reportYear-- },
                                onNext = { reportYear++ }
                            )
                        }

                        item {
                            ReportSummaryHero(
                                title = "YEARLY TOTAL ($reportYear)",
                                total = total,
                                count = yExpenses.size,
                                currencyCode = currency,
                                comparisonPercent = yoyCmp,
                                comparisonLabel = "vs ${reportYear - 1} (${CurrencyFormatter.formatCompact(prevTotal, currency)})"
                            )
                        }

                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                InsightMiniCard(
                                    label = "Highest Month",
                                    value = highestMonth?.let { DateUtils.monthFullName(it.month) } ?: "—",
                                    sub = highestMonth?.let { CurrencyFormatter.format(it.total, currency) } ?: "No data",
                                    modifier = Modifier.weight(1f)
                                )
                                InsightMiniCard(
                                    label = "Monthly Average",
                                    value = CurrencyFormatter.format(total / 12.0, currency),
                                    sub = "Over 12 months",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            HisabCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Year-over-Year Comparison", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(10.dp))
                                    ComparisonBarChart(
                                        labels = monthlySeries.map { it.label },
                                        currentSeries = monthlySeries.map { it.total },
                                        previousSeries = prevMonthlySeries.map { it.total },
                                        currentLabel = reportYear.toString(),
                                        previousLabel = (reportYear - 1).toString()
                                    )
                                }
                            }
                        }

                        item {
                            HisabCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Month-wise Summary", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(8.dp))
                                    monthlySeries.forEach { m ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "${DateUtils.monthFullName(m.month)} (${m.count})",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                CurrencyFormatter.format(m.total, currency),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (m.total > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (catBreakdown.isNotEmpty()) {
                            item {
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Category Summary ($reportYear)", style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryDonutChart(catBreakdown, currency)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryListRows(catBreakdown, currency)
                                    }
                                }
                            }
                        }
                    }

                    // --- CUSTOM DATE RANGE REPORT ---
                    3 -> {
                        val lo = minOf(customStart, customEnd)
                        val hi = maxOf(customStart, customEnd)
                        val rExpenses = ExpenseCalculator.filterByDateRange(state.expenses, lo, hi)
                        val total = ExpenseCalculator.sumExpenses(rExpenses)
                        val catBreakdown = ExpenseCalculator.categoryBreakdown(rExpenses, state.categories)
                        val daySummaries = ExpenseCalculator.daySummaries(rExpenses)
                        val multiMonth = ExpenseCalculator.monthlySeriesAcrossRange(state.expenses, lo, hi)

                        item {
                            HisabCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Select Inclusive Date Range", style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(DateUtils.formatDisplayDate(lo))
                                        }
                                        OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(DateUtils.formatDisplayDate(hi))
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(selected = false, onClick = { customStart = DateUtils.addDays(today, -6); customEnd = today }, label = { Text("Last 7 Days") })
                                        FilterChip(selected = false, onClick = { customStart = DateUtils.addDays(today, -29); customEnd = today }, label = { Text("Last 30 Days") })
                                        FilterChip(selected = false, onClick = { customStart = DateUtils.addDays(today, -89); customEnd = today }, label = { Text("Last 90 Days") })
                                        FilterChip(selected = false, onClick = {
                                            val (ys, ye) = DateUtils.yearRange(DateUtils.yearOf(today))
                                            customStart = ys; customEnd = ye
                                        }, label = { Text("This Year") })
                                    }
                                }
                            }
                        }

                        item {
                            ReportSummaryHero(
                                title = "${DateUtils.formatDisplayDate(lo)} – ${DateUtils.formatDisplayDate(hi)}",
                                total = total,
                                count = rExpenses.size,
                                currencyCode = currency
                            )
                        }

                        if (rExpenses.isEmpty()) {
                            item {
                                HisabCard {
                                    EmptyStatePanel(
                                        title = "No expenses in selected range",
                                        subtitle = "Try expanding your start or end date to include recorded transactions."
                                    )
                                }
                            }
                        } else {
                            if (multiMonth.size > 1) {
                                item {
                                    HisabCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text("Monthly Breakdown", style = MaterialTheme.typography.titleMedium)
                                            Spacer(Modifier.height(8.dp))
                                            InteractiveBarChart(
                                                points = multiMonth.map { ChartPoint(it.label, it.total, it.label) },
                                                currencyCode = currency,
                                                heightDp = 165
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Highest Category & Breakdown", style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryDonutChart(catBreakdown, currency)
                                        Spacer(Modifier.height(10.dp))
                                        CategoryListRows(catBreakdown, currency)
                                    }
                                }
                            }
                            item { Text("Daily Totals", style = MaterialTheme.typography.titleMedium) }
                            items(daySummaries, key = { it.dateKey }) { ds ->
                                HisabCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(DateUtils.formatDisplayDate(ds.dateKey), style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            CurrencyFormatter.format(ds.total, currency),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // --- CATEGORY-WISE DRILLDOWN REPORT ---
                    4 -> {
                        val activeCat = state.categories.firstOrNull { it.id == drillCatId } ?: state.categories.firstOrNull()
                        val subsForCat = state.subcategories.filter { it.categoryId == activeCat?.id }
                        val (sKey, eKey) = when (drillScope) {
                            0 -> DateUtils.monthRange(monthYear, monthNum)
                            1 -> DateUtils.quarterRange(quarterYear, quarterNum)
                            2 -> DateUtils.yearRange(reportYear)
                            else -> minOf(customStart, customEnd) to maxOf(customStart, customEnd)
                        }
                        val scopedExpenses = ExpenseCalculator.filterByDateRange(state.expenses, sKey, eKey)
                            .filter { it.categoryId == activeCat?.id }
                            .filter { drillSubId == null || it.subcategoryId == drillSubId }
                        val total = ExpenseCalculator.sumExpenses(scopedExpenses)
                        val avg = if (scopedExpenses.isNotEmpty()) total / scopedExpenses.size else 0.0
                        val trendYear = DateUtils.yearOf(sKey)
                        val trendMonths = ExpenseCalculator.monthlySeriesForYear(
                            state.expenses.filter { it.categoryId == activeCat?.id && (drillSubId == null || it.subcategoryId == drillSubId) },
                            trendYear
                        )

                        item {
                            HisabCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Select Category", style = MaterialTheme.typography.titleSmall)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.categories.forEach { cat ->
                                            FilterChip(
                                                selected = activeCat?.id == cat.id,
                                                onClick = { drillCatId = cat.id; drillSubId = null },
                                                label = { Text(cat.name) }
                                            )
                                        }
                                    }
                                    if (subsForCat.isNotEmpty()) {
                                        Text("Subcategory Filter", style = MaterialTheme.typography.titleSmall)
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilterChip(selected = drillSubId == null, onClick = { drillSubId = null }, label = { Text("All") })
                                            subsForCat.forEach { s ->
                                                FilterChip(selected = drillSubId == s.id, onClick = { drillSubId = s.id }, label = { Text(s.name) })
                                            }
                                        }
                                    }
                                    Text("Time Period", style = MaterialTheme.typography.titleSmall)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("Month", "Quarter", "Year", "Custom").forEachIndexed { idx, lbl ->
                                            FilterChip(selected = drillScope == idx, onClick = { drillScope = idx }, label = { Text(lbl) })
                                        }
                                    }
                                    if (drillScope == 3) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.weight(1f)) {
                                                Text(DateUtils.formatDisplayDate(minOf(customStart, customEnd)))
                                            }
                                            OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.weight(1f)) {
                                                Text(DateUtils.formatDisplayDate(maxOf(customStart, customEnd)))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            ReportSummaryHero(
                                title = "${activeCat?.name ?: "Category"} · ${DateUtils.formatDisplayDate(sKey)} – ${DateUtils.formatDisplayDate(eKey)}",
                                total = total,
                                count = scopedExpenses.size,
                                currencyCode = currency
                            )
                        }

                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                InsightMiniCard("Average Expense", CurrencyFormatter.format(avg, currency), "${scopedExpenses.size} transaction(s)", Modifier.weight(1f))
                                InsightMiniCard(
                                    "Highest Entry",
                                    scopedExpenses.maxByOrNull { it.amount }?.let { CurrencyFormatter.format(it.amount, currency) } ?: "—",
                                    scopedExpenses.maxByOrNull { it.amount }?.title ?: "No data",
                                    Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            HisabCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Monthly Trend ($trendYear)", style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(8.dp))
                                    InteractiveBarChart(
                                        points = trendMonths.map { ChartPoint(it.label.take(1), it.total, "${it.label} $trendYear") },
                                        currencyCode = currency,
                                        barColor = Color(activeCat?.colorHex ?: 0xFF0F2942L),
                                        heightDp = 160
                                    )
                                }
                            }
                        }

                        if (scopedExpenses.isEmpty()) {
                            item {
                                HisabCard {
                                    EmptyStatePanel(
                                        title = "No matching records",
                                        subtitle = "Try a wider period or pick a different subcategory."
                                    )
                                }
                            }
                        } else {
                            items(scopedExpenses, key = { it.id }) { e ->
                                ExpenseRowItem(
                                    expense = e,
                                    category = state.categoryMap[e.categoryId],
                                    subcategory = e.subcategoryId?.let { state.subcategoryMap[it] },
                                    paymentMethod = state.paymentMap[e.paymentMethodId],
                                    currencyCode = currency,
                                    onEdit = { onEditExpense(e) },
                                    onDelete = { onRequestDeleteExpense(e) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickStart) {
        HisabDatePickerDialog(
            initialDateKey = customStart,
            onDateSelected = { customStart = it; pickStart = false },
            onDismiss = { pickStart = false }
        )
    }
    if (pickEnd) {
        HisabDatePickerDialog(
            initialDateKey = customEnd,
            onDateSelected = { customEnd = it; pickEnd = false },
            onDismiss = { pickEnd = false }
        )
    }
}

@Composable
private fun PeriodNavigator(label: String, onPrev: () -> Unit, onNext: () -> Unit) {
    HisabCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrev) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous period")
            }
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next period")
            }
        }
    }
}

@Composable
private fun ReportSummaryHero(
    title: String,
    total: Double,
    count: Int,
    currencyCode: String,
    comparisonPercent: Double? = null,
    comparisonLabel: String = ""
) {
    val extra = LocalHisabColors.current
    HeroGradientCard {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = extra.heroOnMuted, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(CurrencyFormatter.format(total, currencyCode), style = MaterialTheme.typography.displayMedium, color = extra.heroOnText)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$count transaction(s)", style = MaterialTheme.typography.bodySmall, color = extra.heroOnMuted)
                if (comparisonPercent != null) {
                    val down = comparisonPercent <= 0.0
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (down) Color(0x3310B981) else Color(0x33F87171)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (down) Icons.AutoMirrored.Filled.TrendingDown else Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = if (down) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${if (down) "" else "+"}${abs(comparisonPercent).toInt()}% $comparisonLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (down) Color(0xFF6EE7B7) else Color(0xFFFCA5A5)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightMiniCard(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    HisabCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickActionChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1)
    }
}

@Composable
private fun CategoryListRows(items: List<CategoryBreakdown>, currencyCode: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { b ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(b.category.colorHex)))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(b.category.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("${b.count} txn(s) · avg ${CurrencyFormatter.format(b.average, currencyCode)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(CurrencyFormatter.format(b.total, currencyCode), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${b.sharePercent.toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
