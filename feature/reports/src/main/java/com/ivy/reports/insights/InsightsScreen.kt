package com.ivy.reports.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.legacy.utils.format
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.wallet.ui.theme.Gray
import com.ivy.wallet.ui.theme.Green
import com.ivy.wallet.ui.theme.Red
import com.ivy.wallet.ui.theme.components.IvyToolbar
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("LongMethod", "MagicNumber")
fun BoxWithConstraintsScope.InsightsScreen(
    modifier: Modifier = Modifier,
) {
    val viewModel: InsightsViewModel = viewModel()
    val state = viewModel.uiState()
    val nav = navigation()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(UI.colors.pure)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        stickyHeader {
            IvyToolbar(onBack = { nav.onBackPressed() }) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Spending Insights",
                    style = UI.typo.b1.style(
                        fontWeight = FontWeight.ExtraBold,
                        color = UI.colors.pureInverse
                    )
                )
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            RangeSelectorRow(
                selected = state.selectedRange,
                onSelect = { viewModel.onEvent(InsightsEvent.SelectRange(it)) }
            )
            Spacer(Modifier.height(16.dp))
        }

        item {
            SummaryGrid(state)
            Spacer(Modifier.height(16.dp))
        }

        item {
            MonthlyTrendChartCard(
                points = state.monthlyTrend,
                currency = state.currency
            )
            Spacer(Modifier.height(16.dp))
        }

        if (state.highestSpendCategory != null || state.mostFrequentCategory != null) {
            item {
                CategorySpotlightRow(
                    highestSpend = state.highestSpendCategory,
                    mostFrequent = state.mostFrequentCategory,
                    currency = state.currency,
                    onCategoryClick = { cat ->
                        nav.navigateTo(
                            TransactionsScreen(
                                categoryId = cat.categoryId?.value,
                                unspecifiedCategory = cat.categoryId == null
                            )
                        )
                    }
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        if (state.topCategories.isNotEmpty() && state.totalExpense > 0.0) {
            item {
                CategoryDonutChartCard(
                    categories = state.topCategories,
                    totalExpense = state.totalExpense,
                    currency = state.currency
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        if (state.weekdayBreakdown.any { it.amount > 0.0 }) {
            item {
                WeekdaySpendChartCard(
                    points = state.weekdayBreakdown,
                    currency = state.currency
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        if (state.mostFrequentCategories.isNotEmpty()) {
            item {
                MostFrequentCategoriesCard(
                    categories = state.mostFrequentCategories,
                    currency = state.currency,
                    onCategoryClick = { cat ->
                        nav.navigateTo(
                            TransactionsScreen(
                                categoryId = cat.categoryId?.value,
                                unspecifiedCategory = cat.categoryId == null
                            )
                        )
                    }
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        if (state.topExpenseAmount != null || state.highestSpendDayAmount != null) {
            item {
                HighlightsCard(state)
                Spacer(Modifier.height(16.dp))
            }
        }

        item {
            SectionTitle("Top Categories")
            Spacer(Modifier.height(8.dp))
        }

        if (state.topCategories.isEmpty()) {
            item {
                EmptySectionHint("No expenses recorded in this period.")
            }
        } else {
            items(state.topCategories) { cat ->
                CategoryShareRow(
                    item = cat,
                    currency = state.currency,
                    onClick = {
                        nav.navigateTo(
                            TransactionsScreen(
                                categoryId = cat.categoryId?.value,
                                unspecifiedCategory = cat.categoryId == null
                            )
                        )
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            SectionTitle("Top Tags")
            Spacer(Modifier.height(8.dp))
        }

        if (state.topTags.isEmpty()) {
            item {
                EmptySectionHint("Assign tags to transactions to see tag spend analytics.")
            }
        } else {
            items(state.topTags) { tag ->
                TagSpendRow(item = tag, currency = state.currency)
                Spacer(Modifier.height(8.dp))
            }
        }

        item {
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun RangeSelectorRow(
    selected: InsightsRange,
    onSelect: (InsightsRange) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InsightsRange.entries.forEach { range ->
            val isSelected = range == selected
            Text(
                modifier = Modifier
                    .clip(UI.shapes.rFull)
                    .background(
                        if (isSelected) UI.colors.pureInverse else UI.colors.medium,
                        UI.shapes.rFull
                    )
                    .clickable { onSelect(range) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                text = range.label,
                style = UI.typo.c.style(
                    color = if (isSelected) UI.colors.pure else UI.colors.pureInverse,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
@Suppress("MagicNumber")
private fun SummaryGrid(state: InsightsUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(
                modifier = Modifier.weight(1f),
                title = "Total Spent",
                value = "${state.totalExpense.format(state.currency)} ${state.currency}",
                subtitle = state.expenseChangeVsPrevPercent?.let { delta ->
                    val sign = if (delta >= 0) "+" else "-"
                    "$sign${abs(delta).format(1)}% vs last month"
                },
                accentColor = if ((state.expenseChangeVsPrevPercent ?: 0.0) <= 0.0) Green else Red
            )
            MetricCard(
                modifier = Modifier.weight(1f),
                title = "Total Income",
                value = "${state.totalIncome.format(state.currency)} ${state.currency}",
                subtitle = "Savings rate: ${state.savingsRatePercent.format(1)}%",
                accentColor = Green
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val netPrefix = if (state.netCashflow >= 0) "+" else ""
            MetricCard(
                modifier = Modifier.weight(1f),
                title = "Net Cashflow",
                value = "$netPrefix${state.netCashflow.format(state.currency)} ${state.currency}",
                subtitle = null,
                accentColor = if (state.netCashflow >= 0) Green else Red
            )
            MetricCard(
                modifier = Modifier.weight(1f),
                title = "Avg Daily Spend",
                value = "${state.avgDailySpend.format(state.currency)} ${state.currency}",
                subtitle = "Per day in period",
                accentColor = Gray
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String?,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(14.dp)
    ) {
        Text(
            text = title,
            style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.SemiBold)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = UI.typo.nB1.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = UI.typo.c.style(color = accentColor, fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
@Suppress("MagicNumber")
private fun MonthlyTrendChartCard(
    points: ImmutableList<MonthlyBarPoint>,
    currency: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "6-Month Income vs Spend",
                style = UI.typo.b2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LegendDot(color = Green, label = "Income")
                LegendDot(color = Color(0xFF9EA5B3), label = "Spend")
            }
        }

        Spacer(Modifier.height(16.dp))

        val maxVal = max(
            1.0,
            points.maxOfOrNull { max(it.income, it.expense) } ?: 1.0
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtLeast(8f)
            val gap = barWidth * 0.3f

            points.forEachIndexed { idx, p ->
                val centerX = groupWidth * idx + groupWidth / 2f
                val incHeight = ((p.income / maxVal).toFloat() * size.height).coerceAtLeast(4f)
                val expHeight = ((p.expense / maxVal).toFloat() * size.height).coerceAtLeast(4f)

                drawRoundRect(
                    color = Green,
                    topLeft = Offset(centerX - barWidth - gap / 2f, size.height - incHeight),
                    size = Size(barWidth, incHeight),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                drawRoundRect(
                    color = Color(0xFF9EA5B3),
                    topLeft = Offset(centerX + gap / 2f, size.height - expHeight),
                    size = Size(barWidth, expHeight),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = p.label,
                        style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = p.expense.format(currency),
                        style = UI.typo.nC.style(color = UI.colors.pureInverse)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(UI.shapes.rFull)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = UI.typo.c.style(color = Gray))
    }
}

@Composable
private fun HighlightsCard(state: InsightsUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Period Highlights",
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )
        if (state.topExpenseAmount != null) {
            val formattedTop = state.topExpenseAmount.format(state.currency)
            Text(
                text = "Largest expense: ${state.topExpenseTitle} ($formattedTop ${state.currency})",
                style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.SemiBold)
            )
        }
        if (state.highestSpendDayAmount != null && state.highestSpendDayLabel != null) {
            val formattedDay = state.highestSpendDayAmount.format(state.currency)
            Text(
                text = "Peak day: ${state.highestSpendDayLabel} ($formattedDay ${state.currency})",
                style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        modifier = Modifier.padding(horizontal = 24.dp),
        text = title,
        style = UI.typo.b2.style(
            color = UI.colors.pureInverse,
            fontWeight = FontWeight.ExtraBold
        )
    )
}

@Composable
private fun EmptySectionHint(text: String) {
    Text(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        text = text,
        style = UI.typo.c.style(color = Gray)
    )
}

@Composable
@Suppress("MagicNumber")
private fun CategoryShareRow(
    item: CategoryBreakdownItem,
    currency: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${item.name} (${item.transactionCount})",
                style = UI.typo.b2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = "${item.amount.format(currency)} $currency (${item.sharePercent.format(1)}%)",
                style = UI.typo.nB2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(UI.shapes.rFull)
                .background(UI.colors.pure)
        ) {
            val fraction = (item.sharePercent / 100.0).toFloat().coerceIn(0.02f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(UI.shapes.rFull)
                    .background(Color(item.colorInt))
            )
        }
    }
}

@Composable
private fun TagSpendRow(
    item: TagBreakdownItem,
    currency: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#${item.tagName} (${item.transactionCount})",
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "${item.amount.format(currency)} $currency",
            style = UI.typo.nB2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )
    }
}

@Composable
@Suppress("MagicNumber")
private fun CategorySpotlightRow(
    highestSpend: CategoryBreakdownItem?,
    mostFrequent: CategoryBreakdownItem?,
    currency: String,
    onCategoryClick: (CategoryBreakdownItem) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (highestSpend != null) {
            SpotlightCategoryCard(
                title = "Highest Spend",
                category = highestSpend,
                primaryText = "${highestSpend.amount.format(currency)} $currency",
                secondaryText = "${highestSpend.sharePercent.format(1)}% of total spend",
                onClick = { onCategoryClick(highestSpend) },
                modifier = Modifier.weight(1f)
            )
        }
        if (mostFrequent != null) {
            SpotlightCategoryCard(
                title = "Most Frequent",
                category = mostFrequent,
                primaryText = "${mostFrequent.transactionCount} tx",
                secondaryText = "Avg ${mostFrequent.avgAmount.format(currency)} $currency",
                onClick = { onCategoryClick(mostFrequent) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SpotlightCategoryCard(
    title: String,
    category: CategoryBreakdownItem,
    primaryText: String,
    secondaryText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(UI.shapes.rFull)
                    .background(Color(category.colorInt))
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.SemiBold)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = category.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = primaryText,
            style = UI.typo.nB2.style(
                color = Color(category.colorInt),
                fontWeight = FontWeight.ExtraBold
            )
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = secondaryText,
            style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.Medium)
        )
    }
}

@Composable
@Suppress("MagicNumber")
private fun CategoryDonutChartCard(
    categories: ImmutableList<CategoryBreakdownItem>,
    totalExpense: Double,
    currency: String,
) {
    val sliceItems = categories.take(5)
    val accountedPercent = sliceItems.sumOf { it.sharePercent }
    val otherPercent = (100.0 - accountedPercent).coerceAtLeast(0.0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp)
    ) {
        Text(
            text = "Category Breakdown",
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(132.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 24f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    var startAngle = -90f

                    sliceItems.forEach { cat ->
                        val sweep = ((cat.sharePercent / 100.0) * 360.0).toFloat()
                        if (sweep > 1.5f) {
                            drawArc(
                                color = Color(cat.colorInt),
                                startAngle = startAngle,
                                sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                    if (otherPercent > 1.0) {
                        val sweep = ((otherPercent / 100.0) * 360.0).toFloat()
                        drawArc(
                            color = Gray,
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Spent",
                        style = UI.typo.c.style(color = Gray)
                    )
                    Text(
                        text = "${totalExpense.format(currency)}",
                        style = UI.typo.nB2.style(
                            color = UI.colors.pureInverse,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sliceItems.forEach { cat ->
                    DonutLegendItem(
                        color = Color(cat.colorInt),
                        name = cat.name,
                        percentText = "${cat.sharePercent.format(1)}%"
                    )
                }
                if (otherPercent > 1.0) {
                    DonutLegendItem(
                        color = Gray,
                        name = "Other",
                        percentText = "${otherPercent.format(1)}%"
                    )
                }
            }
        }
    }
}

@Composable
private fun DonutLegendItem(
    color: Color,
    name: String,
    percentText: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(UI.shapes.rFull)
                    .background(color)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = UI.typo.c.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = percentText,
            style = UI.typo.nC.style(color = Gray, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
@Suppress("MagicNumber")
private fun WeekdaySpendChartCard(
    points: ImmutableList<WeekdaySpendPoint>,
    currency: String,
) {
    val maxAmount = max(1.0, points.maxOfOrNull { it.amount } ?: 1.0)
    val peakDayLabel = points.maxByOrNull { it.amount }?.dayLabel

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Spending by Day of Week",
                style = UI.typo.b2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            if (peakDayLabel != null) {
                Text(
                    text = "Peak: $peakDayLabel",
                    style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.Bold)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.48f).coerceAtLeast(12f)
            points.forEachIndexed { idx, point ->
                val ratio = (point.amount / maxAmount).toFloat()
                val barHeight = (ratio * size.height).coerceAtLeast(if (point.amount > 0) 6f else 2f)
                val barColor = if (point.dayLabel == peakDayLabel && point.amount > 0) {
                    Red
                } else {
                    Color(0xFF9EA5B3)
                }
                val x = groupWidth * idx + (groupWidth - barWidth) / 2f
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = p.dayLabel,
                        style = UI.typo.c.style(
                            color = if (p.dayLabel == peakDayLabel && p.amount > 0) {
                                UI.colors.pureInverse
                            } else {
                                Gray
                            },
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (p.amount > 0) p.amount.format(currency) else "-",
                        style = UI.typo.nC.style(color = Gray)
                    )
                }
            }
        }
    }
}

@Composable
@Suppress("MagicNumber")
private fun MostFrequentCategoriesCard(
    categories: ImmutableList<CategoryBreakdownItem>,
    currency: String,
    onCategoryClick: (CategoryBreakdownItem) -> Unit,
) {
    val maxCount = max(1, categories.maxOfOrNull { it.transactionCount } ?: 1)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Most Frequently Used Categories",
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )
        categories.take(6).forEach { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCategoryClick(item) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        style = UI.typo.c.style(
                            color = UI.colors.pureInverse,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${item.transactionCount} tx · avg ${item.avgAmount.format(currency)} $currency",
                        style = UI.typo.nC.style(color = Gray, fontWeight = FontWeight.SemiBold)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(UI.shapes.rFull)
                        .background(UI.colors.pure)
                ) {
                    val fraction = (item.transactionCount.toFloat() / maxCount.toFloat())
                        .coerceIn(0.05f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(7.dp)
                            .clip(UI.shapes.rFull)
                            .background(Color(item.colorInt))
                    )
                }
            }
        }
    }
}
