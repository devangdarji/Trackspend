package com.ivy.reports.insights

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionExtraCategoriesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.utils.ioThread
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@Suppress("MagicNumber")
enum class InsightsRange(val label: String, val months: Int) {
    THIS_MONTH("This Month", 1),
    LAST_3_MONTHS("3 Months", 3),
    LAST_6_MONTHS("6 Months", 6),
    ALL_TIME("All Time", 0),
}

@Immutable
data class MonthlyBarPoint(
    val label: String,
    val income: Double,
    val expense: Double,
)

@Immutable
@Suppress("DataClassTypedIDs")
data class CategoryBreakdownItem(
    val categoryId: CategoryId?,
    val name: String,
    val colorInt: Int,
    val amount: Double,
    val sharePercent: Double,
    val transactionCount: Int,
    val avgAmount: Double,
)

@Immutable
data class WeekdaySpendPoint(
    val dayLabel: String,
    val amount: Double,
    val transactionCount: Int,
)

@Immutable
data class TagBreakdownItem(
    val tagName: String,
    val amount: Double,
    val transactionCount: Int,
)

@Immutable
@Suppress("DataClassDefaultValues")
data class InsightsUiState(
    val loading: Boolean = true,
    val currency: String = "",
    val selectedRange: InsightsRange = InsightsRange.THIS_MONTH,
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netCashflow: Double = 0.0,
    val savingsRatePercent: Double = 0.0,
    val avgDailySpend: Double = 0.0,
    val expenseChangeVsPrevPercent: Double? = null,
    val prevMonthExpense: Double = 0.0,
    val monthlyTrend: ImmutableList<MonthlyBarPoint> = persistentListOf(),
    val topCategories: ImmutableList<CategoryBreakdownItem> = persistentListOf(),
    val mostFrequentCategories: ImmutableList<CategoryBreakdownItem> = persistentListOf(),
    val highestSpendCategory: CategoryBreakdownItem? = null,
    val mostFrequentCategory: CategoryBreakdownItem? = null,
    val weekdayBreakdown: ImmutableList<WeekdaySpendPoint> = persistentListOf(),
    val topTags: ImmutableList<TagBreakdownItem> = persistentListOf(),
    val topExpenseTitle: String? = null,
    val topExpenseAmount: Double? = null,
    val highestSpendDayLabel: String? = null,
    val highestSpendDayAmount: Double? = null,
)

sealed interface InsightsEvent {
    data class SelectRange(val range: InsightsRange) : InsightsEvent
}

@Stable
@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val tagRepository: TagRepository,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val extraCategoriesRepository: TransactionExtraCategoriesRepository,
) : ComposeViewModel<InsightsUiState, InsightsEvent>() {

    companion object {
        private const val PERCENT_SCALE = 100.0
        private const val MAX_BREAKDOWN_ITEMS = 8
        private const val TREND_MONTH_OFFSETS = 5
        private const val MONTH_OFFSET_3M = 2L
        private const val MONTH_OFFSET_6M = 5L
        private const val EPOCH_YEAR = 1970
        private const val DEFAULT_COLOR_INT = 0xFF6E7585.toInt()
    }

    private var state by mutableStateOf(InsightsUiState())

    @Composable
    override fun uiState(): InsightsUiState {
        LaunchedEffect(Unit) {
            load(InsightsRange.THIS_MONTH)
        }
        return state
    }

    override fun onEvent(event: InsightsEvent) {
        when (event) {
            is InsightsEvent.SelectRange -> {
                viewModelScope.launch {
                    load(event.range)
                }
            }
        }
    }

    private suspend fun load(range: InsightsRange) {
        state = state.copy(loading = true, selectedRange = range)
        val computed = ioThread {
            val currency = baseCurrencyAct(Unit)
            val allTransactions = transactionRepository.findAll()
            val categoriesById = categoryRepository.findAll().associateBy { it.id }
            val extraCategoriesByTrn = extraCategoriesRepository.findAllMap()
            val tagsById = tagRepository.findAll().associateBy { it.id }

            val today = timeProvider.localDateNow()
            val currentYm = YearMonth.from(today)
            val (startDate, endDate) = dateRangeFor(range, today, currentYm)

            val inRange = allTransactions.filter { trn ->
                val d = with(timeConverter) { trn.time.toLocalDate() }
                !d.isBefore(startDate) && !d.isAfter(endDate)
            }

            val expenses = inRange.filterIsInstance<Expense>()
            val incomes = inRange.filterIsInstance<Income>()
            val totalIncome = incomes.sumOf { it.value.amount.value }
            val totalExpense = expenses.sumOf { it.value.amount.value }
            val prevMonthExpense = monthExpense(allTransactions, currentYm.minusMonths(1))
            val biggestExpense = expenses.maxByOrNull { it.value.amount.value }
            val topDay = findTopSpendDay(expenses)
            val allCategoryBreakdowns = buildCategoryBreakdowns(
                expenses = expenses,
                categoriesById = categoriesById,
                extraCategoriesByTrn = extraCategoriesByTrn,
                totalExpense = totalExpense,
            )

            InsightsUiState(
                loading = false,
                currency = currency,
                selectedRange = range,
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                netCashflow = totalIncome - totalExpense,
                savingsRatePercent = calcSavingsRate(totalIncome, totalExpense),
                avgDailySpend = calcAvgDailySpend(range, expenses, startDate, endDate, totalExpense),
                expenseChangeVsPrevPercent = calcExpenseChange(range, totalExpense, prevMonthExpense),
                prevMonthExpense = prevMonthExpense,
                monthlyTrend = buildMonthlyTrend(allTransactions, currentYm),
                topCategories = allCategoryBreakdowns
                    .sortedByDescending { it.amount }
                    .take(MAX_BREAKDOWN_ITEMS)
                    .toImmutableList(),
                mostFrequentCategories = allCategoryBreakdowns
                    .sortedWith(
                        compareByDescending<CategoryBreakdownItem> { it.transactionCount }
                            .thenByDescending { it.amount }
                    )
                    .take(MAX_BREAKDOWN_ITEMS)
                    .toImmutableList(),
                highestSpendCategory = allCategoryBreakdowns.maxByOrNull { it.amount },
                mostFrequentCategory = allCategoryBreakdowns.maxWithOrNull(
                    compareBy<CategoryBreakdownItem> { it.transactionCount }
                        .thenBy { it.amount }
                ),
                weekdayBreakdown = buildWeekdayBreakdown(expenses),
                topTags = buildTopTags(expenses, tagsById),
                topExpenseTitle = biggestExpense?.title?.value ?: "Expense",
                topExpenseAmount = biggestExpense?.value?.amount?.value,
                highestSpendDayLabel = topDay?.first?.toString(),
                highestSpendDayAmount = topDay?.second,
            )
        }
        state = computed
    }

    private fun dateRangeFor(
        range: InsightsRange,
        today: LocalDate,
        currentYm: YearMonth,
    ): Pair<LocalDate, LocalDate> = when (range) {
        InsightsRange.THIS_MONTH -> currentYm.atDay(1) to today
        InsightsRange.LAST_3_MONTHS -> currentYm.minusMonths(MONTH_OFFSET_3M).atDay(1) to today
        InsightsRange.LAST_6_MONTHS -> currentYm.minusMonths(MONTH_OFFSET_6M).atDay(1) to today
        InsightsRange.ALL_TIME -> LocalDate.of(EPOCH_YEAR, 1, 1) to today
    }

    private fun calcSavingsRate(totalIncome: Double, totalExpense: Double): Double =
        if (totalIncome > 0.0) ((totalIncome - totalExpense) / totalIncome) * PERCENT_SCALE else 0.0

    private fun calcAvgDailySpend(
        range: InsightsRange,
        expenses: List<Expense>,
        startDate: LocalDate,
        endDate: LocalDate,
        totalExpense: Double,
    ): Double {
        val activeStart = if (range == InsightsRange.ALL_TIME) {
            expenses.minOfOrNull { with(timeConverter) { it.time.toLocalDate() } } ?: endDate
        } else {
            startDate
        }
        val daysSpan = (ChronoUnit.DAYS.between(activeStart, endDate) + 1).coerceAtLeast(1L)
        return totalExpense / daysSpan.toDouble()
    }

    private fun monthExpense(allTransactions: List<Transaction>, month: YearMonth): Double =
        allTransactions.filterIsInstance<Expense>()
            .filter { YearMonth.from(with(timeConverter) { it.time.toLocalDate() }) == month }
            .sumOf { it.value.amount.value }

    private fun calcExpenseChange(
        range: InsightsRange,
        totalExpense: Double,
        prevMonthExpense: Double,
    ): Double? = if (range == InsightsRange.THIS_MONTH && prevMonthExpense > 0.0) {
        ((totalExpense - prevMonthExpense) / prevMonthExpense) * PERCENT_SCALE
    } else {
        null
    }

    private fun buildMonthlyTrend(
        allTransactions: List<Transaction>,
        currentYm: YearMonth,
    ): ImmutableList<MonthlyBarPoint> = (TREND_MONTH_OFFSETS downTo 0).map { offset ->
        val ym = currentYm.minusMonths(offset.toLong())
        val monthTrns = allTransactions.filter {
            YearMonth.from(with(timeConverter) { it.time.toLocalDate() }) == ym
        }
        MonthlyBarPoint(
            label = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
            income = monthTrns.filterIsInstance<Income>().sumOf { it.value.amount.value },
            expense = monthTrns.filterIsInstance<Expense>().sumOf { it.value.amount.value },
        )
    }.toImmutableList()

    private fun buildCategoryBreakdowns(
        expenses: List<Expense>,
        categoriesById: Map<CategoryId, Category>,
        extraCategoriesByTrn: ImmutableMap<UUID, ImmutableList<CategoryId>>,
        totalExpense: Double,
    ): List<CategoryBreakdownItem> {
        val grouped = mutableMapOf<CategoryId?, MutableList<Expense>>()
        expenses.forEach { exp ->
            val catIds = (listOfNotNull(exp.category) + extraCategoriesByTrn[exp.id.value].orEmpty())
                .distinct()
            if (catIds.isEmpty()) {
                grouped.getOrPut(null) { mutableListOf() }.add(exp)
            } else {
                catIds.forEach { cid ->
                    grouped.getOrPut(cid) { mutableListOf() }.add(exp)
                }
            }
        }
        return grouped.map { (catId, list) ->
            val sum = list.sumOf { it.value.amount.value }
            val cat = catId?.let { categoriesById[it] }
            val share = if (totalExpense > 0.0) (sum / totalExpense) * PERCENT_SCALE else 0.0
            val count = list.size
            CategoryBreakdownItem(
                categoryId = catId,
                name = cat?.name?.value ?: "Uncategorized",
                colorInt = cat?.color?.value ?: DEFAULT_COLOR_INT,
                amount = sum,
                sharePercent = share,
                transactionCount = count,
                avgAmount = if (count > 0) sum / count else 0.0,
            )
        }
    }

    private fun buildWeekdayBreakdown(
        expenses: List<Expense>,
    ): ImmutableList<WeekdaySpendPoint> {
        val byDay = expenses.groupBy { with(timeConverter) { it.time.toLocalDate().dayOfWeek } }
        return DayOfWeek.entries.map { dow ->
            val dayExpenses = byDay[dow].orEmpty()
            WeekdaySpendPoint(
                dayLabel = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                amount = dayExpenses.sumOf { it.value.amount.value },
                transactionCount = dayExpenses.size,
            )
        }.toImmutableList()
    }

    private fun buildTopTags(
        expenses: List<Expense>,
        tagsById: Map<TagId, Tag>,
    ): ImmutableList<TagBreakdownItem> {
        val tagTotals = mutableMapOf<String, Pair<Double, Int>>()
        expenses.forEach { exp ->
            val expAmount = exp.value.amount.value
            exp.tags.distinct().forEach { tagId ->
                val tagName = tagsById[tagId]?.name?.value ?: return@forEach
                val prev = tagTotals[tagName] ?: (0.0 to 0)
                tagTotals[tagName] = (prev.first + expAmount) to (prev.second + 1)
            }
        }
        return tagTotals.entries
            .map { (name, pair) ->
                TagBreakdownItem(
                    tagName = name,
                    amount = pair.first,
                    transactionCount = pair.second,
                )
            }
            .sortedByDescending { it.amount }
            .take(MAX_BREAKDOWN_ITEMS)
            .toImmutableList()
    }

    private fun findTopSpendDay(expenses: List<Expense>): Pair<LocalDate, Double>? =
        expenses.groupBy { with(timeConverter) { it.time.toLocalDate() } }
            .mapValues { (_, list) -> list.sumOf { it.value.amount.value } }
            .maxByOrNull { it.value }
            ?.toPair()
}
