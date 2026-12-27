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
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.utils.ioThread
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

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
data class CategoryBreakdownItem(
    val categoryId: UUID?,
    val name: String,
    val colorInt: Int,
    val amount: Double,
    val sharePercent: Double,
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
) : ComposeViewModel<InsightsUiState, InsightsEvent>() {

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

    @Suppress("MagicNumber", "LongMethod")
    private suspend fun load(range: InsightsRange) {
        state = state.copy(loading = true, selectedRange = range)
        val computed = ioThread {
            val currency = baseCurrencyAct(Unit)
            val allTransactions = transactionRepository.findAll()
            val categoriesById = categoryRepository.findAll().associateBy { it.id }
            val tagsById = tagRepository.findAll().associateBy { it.id }

            val today = timeProvider.localDateNow()
            val currentYm = YearMonth.from(today)

            val (startDate, endDate) = when (range) {
                InsightsRange.THIS_MONTH -> currentYm.atDay(1) to today
                InsightsRange.LAST_3_MONTHS -> currentYm.minusMonths(2).atDay(1) to today
                InsightsRange.LAST_6_MONTHS -> currentYm.minusMonths(5).atDay(1) to today
                InsightsRange.ALL_TIME -> LocalDate.of(1970, 1, 1) to today
            }

            val inRange = allTransactions.filter { trn ->
                val d = with(timeConverter) { trn.time.toLocalDate() }
                !d.isBefore(startDate) && !d.isAfter(endDate)
            }

            val expenses = inRange.filterIsInstance<Expense>()
            val incomes = inRange.filterIsInstance<Income>()

            val totalIncome = incomes.sumOf { it.value.value }
            val totalExpense = expenses.sumOf { it.value.value }
            val netCashflow = totalIncome - totalExpense
            val savingsRate = if (totalIncome > 0.0) {
                ((totalIncome - totalExpense) / totalIncome) * 100.0
            } else {
                0.0
            }

            val earliestExpenseDate = expenses.minOfOrNull {
                with(timeConverter) { it.time.toLocalDate() }
            } ?: today
            val activeStart = if (range == InsightsRange.ALL_TIME) earliestExpenseDate else startDate
            val daysSpan = (java.time.temporal.ChronoUnit.DAYS.between(activeStart, endDate) + 1)
                .coerceAtLeast(1L)
            val avgDailySpend = totalExpense / daysSpan.toDouble()

            // Previous period comparison (for THIS_MONTH vs previous month)
            val prevMonthYm = currentYm.minusMonths(1)
            val prevMonthExpense = allTransactions.filterIsInstance<Expense>()
                .filter { YearMonth.from(with(timeConverter) { it.time.toLocalDate() }) == prevMonthYm }
                .sumOf { it.value.value }
            val expenseChangePercent = if (range == InsightsRange.THIS_MONTH && prevMonthExpense > 0.0) {
                ((totalExpense - prevMonthExpense) / prevMonthExpense) * 100.0
            } else {
                null
            }

            // 6-month trend bars
            val trend = (5 downTo 0).map { offset ->
                val ym = currentYm.minusMonths(offset.toLong())
                val monthTrns = allTransactions.filter {
                    YearMonth.from(with(timeConverter) { it.time.toLocalDate() }) == ym
                }
                MonthlyBarPoint(
                    label = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    income = monthTrns.filterIsInstance<Income>().sumOf { it.value.value },
                    expense = monthTrns.filterIsInstance<Expense>().sumOf { it.value.value },
                )
            }.toImmutableList()

            // Category breakdown
            val topCategories = expenses.groupBy { it.category }
                .map { (catId, list) ->
                    val sum = list.sumOf { it.value.value }
                    val cat = catId?.let { categoriesById[it] }
                    CategoryBreakdownItem(
                        categoryId = catId?.value,
                        name = cat?.name?.value ?: "Uncategorized",
                        colorInt = cat?.color?.value ?: 0xFF6E7585.toInt(),
                        amount = sum,
                        sharePercent = if (totalExpense > 0.0) (sum / totalExpense) * 100.0 else 0.0,
                        transactionCount = list.size,
                    )
                }
                .sortedByDescending { it.amount }
                .take(8)
                .toImmutableList()

            // Tag breakdown (supports multiple tags per transaction!)
            val tagTotals = mutableMapOf<String, Pair<Double, Int>>()
            expenses.forEach { exp ->
                exp.tags.distinct().forEach { tagId ->
                    val tagName = tagsById[tagId]?.name?.value ?: return@forEach
                    val prev = tagTotals[tagName] ?: (0.0 to 0)
                    tagTotals[tagName] = (prev.first + exp.value.value) to (prev.second + 1)
                }
            }
            val topTags = tagTotals.entries
                .map { (name, pair) ->
                    TagBreakdownItem(
                        tagName = name,
                        amount = pair.first,
                        transactionCount = pair.second,
                    )
                }
                .sortedByDescending { it.amount }
                .take(8)
                .toImmutableList()

            val biggestExpense = expenses.maxByOrNull { it.value.value }
            val byDay = expenses.groupBy { with(timeConverter) { it.time.toLocalDate() } }
                .mapValues { (_, list) -> list.sumOf { it.value.value } }
            val topDay = byDay.maxByOrNull { it.value }

            InsightsUiState(
                loading = false,
                currency = currency,
                selectedRange = range,
                totalIncome = totalIncome,
                totalExpense = totalExpense,
                netCashflow = netCashflow,
                savingsRatePercent = savingsRate,
                avgDailySpend = avgDailySpend,
                expenseChangeVsPrevPercent = expenseChangePercent,
                prevMonthExpense = prevMonthExpense,
                monthlyTrend = trend,
                topCategories = topCategories,
                topTags = topTags,
                topExpenseTitle = biggestExpense?.title?.value ?: "Expense",
                topExpenseAmount = biggestExpense?.value?.value,
                highestSpendDayLabel = topDay?.key?.toString(),
                highestSpendDayAmount = topDay?.value,
            )
        }
        state = computed
    }
}
