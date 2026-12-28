package com.ivy.transactions.bulk

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionExtraCategoriesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.utils.ioThread
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

enum class BulkCategoryFilter {
    ALL,
    UNCATEGORIZED,
    BY_CATEGORY,
}

@Immutable
@Suppress("DataClassTypedIDs")
data class BulkTransactionItem(
    val id: UUID,
    val title: String,
    val description: String?,
    val amount: Double,
    val type: TransactionType,
    val dateLabel: String,
    val accountName: String,
    val categoryNames: ImmutableList<String>,
    val primaryCategoryColorInt: Int?,
)

@Immutable
@Suppress("DataClassDefaultValues", "DataClassTypedIDs")
data class BulkCategorizeUiState(
    val loading: Boolean = true,
    val currency: String = "",
    val searchQuery: String = "",
    val filterMode: BulkCategoryFilter = BulkCategoryFilter.ALL,
    val filterCategoryId: CategoryId? = null,
    val categories: ImmutableList<Category> = persistentListOf(),
    val items: ImmutableList<BulkTransactionItem> = persistentListOf(),
    val selectedIds: ImmutableSet<UUID> = persistentSetOf(),
    val appliedCount: Int? = null,
)

sealed interface BulkCategorizeEvent {
    data class Search(val query: String) : BulkCategorizeEvent
    data object FilterAll : BulkCategorizeEvent
    data object FilterUncategorized : BulkCategorizeEvent

    @Suppress("DataClassTypedIDs")
    data class FilterCategory(val categoryId: CategoryId) : BulkCategorizeEvent

    @Suppress("DataClassTypedIDs")
    data class ToggleSelection(val transactionId: UUID) : BulkCategorizeEvent
    data object SelectAllVisible : BulkCategorizeEvent
    data object ClearSelection : BulkCategorizeEvent
    data class ApplyCategories(val categories: List<Category>) : BulkCategorizeEvent
    data class ReorderCategories(val reordered: List<Category>) : BulkCategorizeEvent
}

@Stable
@HiltViewModel
class BulkCategorizeViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository,
    private val extraCategoriesRepository: TransactionExtraCategoriesRepository,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<BulkCategorizeUiState, BulkCategorizeEvent>() {

    companion object {
        private val DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    }

    private var state by mutableStateOf(BulkCategorizeUiState())
    private var allTransactions: List<Transaction> = emptyList()
    private var categoriesById: Map<CategoryId, Category> = emptyMap()
    private var accountsById: Map<AccountId, Account> = emptyMap()
    private var extraCategoriesByTrn: ImmutableMap<UUID, ImmutableList<CategoryId>> =
        kotlinx.collections.immutable.persistentMapOf()

    @Composable
    override fun uiState(): BulkCategorizeUiState {
        LaunchedEffect(Unit) {
            reload()
        }
        return state
    }

    @Suppress("CyclomaticComplexMethod")
    override fun onEvent(event: BulkCategorizeEvent) {
        when (event) {
            is BulkCategorizeEvent.Search -> {
                state = state.copy(searchQuery = event.query, appliedCount = null)
                rebuildFilteredItems()
            }

            BulkCategorizeEvent.FilterAll -> {
                state = state.copy(
                    filterMode = BulkCategoryFilter.ALL,
                    filterCategoryId = null,
                    selectedIds = persistentSetOf(),
                    appliedCount = null,
                )
                rebuildFilteredItems()
            }

            BulkCategorizeEvent.FilterUncategorized -> {
                state = state.copy(
                    filterMode = BulkCategoryFilter.UNCATEGORIZED,
                    filterCategoryId = null,
                    selectedIds = persistentSetOf(),
                    appliedCount = null,
                )
                rebuildFilteredItems()
            }

            is BulkCategorizeEvent.FilterCategory -> {
                state = state.copy(
                    filterMode = BulkCategoryFilter.BY_CATEGORY,
                    filterCategoryId = event.categoryId,
                    selectedIds = persistentSetOf(),
                    appliedCount = null,
                )
                rebuildFilteredItems()
            }

            is BulkCategorizeEvent.ToggleSelection -> toggleSelection(event.transactionId)
            BulkCategorizeEvent.SelectAllVisible -> {
                state = state.copy(
                    selectedIds = state.items.map { it.id }.toImmutableSet(),
                    appliedCount = null,
                )
            }

            BulkCategorizeEvent.ClearSelection -> {
                state = state.copy(selectedIds = persistentSetOf(), appliedCount = null)
            }

            is BulkCategorizeEvent.ApplyCategories -> applyCategories(event.categories)
            is BulkCategorizeEvent.ReorderCategories -> reorderCategories(event.reordered)
        }
    }

    private suspend fun reload(appliedCount: Int? = null) {
        val loaded = ioThread {
            val currency = baseCurrencyAct(Unit)
            val categories = categoryRepository.findAll().sortedBy { it.orderNum }
            val accounts = accountRepository.findAll()
            val transactions = transactionRepository.findAll()
            val extras = extraCategoriesRepository.findAllMap()
            LoadedData(currency, categories, accounts, transactions, extras)
        }
        allTransactions = loaded.transactions
        categoriesById = loaded.categories.associateBy { it.id }
        accountsById = loaded.accounts.associateBy { it.id }
        extraCategoriesByTrn = loaded.extras
        state = state.copy(
            loading = false,
            currency = loaded.currency,
            categories = loaded.categories.toImmutableList(),
            appliedCount = appliedCount,
        )
        rebuildFilteredItems()
    }

    private fun toggleSelection(id: UUID) {
        val current = state.selectedIds.toMutableSet()
        if (!current.add(id)) {
            current.remove(id)
        }
        state = state.copy(selectedIds = current.toImmutableSet(), appliedCount = null)
    }

    private fun rebuildFilteredItems() {
        val query = state.searchQuery.trim().lowercase(Locale.getDefault())
        val items = allTransactions.asSequence()
            .filter { trn -> matchesFilter(trn) && matchesQuery(trn, query) }
            .map { trn -> toItem(trn) }
            .toImmutableList()
        state = state.copy(items = items)
    }

    private fun matchesFilter(trn: Transaction): Boolean {
        val catIds = categoryIdsFor(trn)
        return when (state.filterMode) {
            BulkCategoryFilter.ALL -> true
            BulkCategoryFilter.UNCATEGORIZED -> catIds.isEmpty()
            BulkCategoryFilter.BY_CATEGORY -> state.filterCategoryId?.let { catIds.contains(it) } ?: true
        }
    }

    private fun matchesQuery(trn: Transaction, query: String): Boolean {
        if (query.isEmpty()) return true
        val titleMatch = trn.title?.value?.lowercase(Locale.getDefault())?.contains(query) == true
        val descMatch = trn.description?.value?.lowercase(Locale.getDefault())?.contains(query) == true
        return titleMatch || descMatch
    }

    private fun categoryIdsFor(trn: Transaction): List<CategoryId> =
        (listOfNotNull(trn.category) + extraCategoriesByTrn[trn.id.value].orEmpty()).distinct()

    private fun toItem(trn: Transaction): BulkTransactionItem {
        val catIds = categoryIdsFor(trn)
        val cats = catIds.mapNotNull { categoriesById[it] }
        val accountId = when (trn) {
            is Income -> trn.account
            is Expense -> trn.account
            is Transfer -> trn.fromAccount
        }
        val (amount, type) = when (trn) {
            is Income -> trn.value.amount.value to TransactionType.INCOME
            is Expense -> trn.value.amount.value to TransactionType.EXPENSE
            is Transfer -> trn.fromValue.amount.value to TransactionType.TRANSFER
        }
        val dateStr = with(timeConverter) { trn.time.toLocalDate() }.format(DATE_FORMAT)
        val fallbackTitle = when (type) {
            TransactionType.INCOME -> "Income"
            TransactionType.EXPENSE -> "Expense"
            TransactionType.TRANSFER -> "Transfer"
        }
        return BulkTransactionItem(
            id = trn.id.value,
            title = trn.title?.value ?: fallbackTitle,
            description = trn.description?.value,
            amount = amount,
            type = type,
            dateLabel = dateStr,
            accountName = accountsById[accountId]?.name?.value ?: "",
            categoryNames = cats.map { it.name.value }.toImmutableList(),
            primaryCategoryColorInt = cats.firstOrNull()?.color?.value,
        )
    }

    private fun applyCategories(chosenCategories: List<Category>) {
        val selected = state.selectedIds
        if (selected.isEmpty()) return

        viewModelScope.launch {
            val primaryId = chosenCategories.firstOrNull()?.id
            val extraIds = chosenCategories.drop(1).map { it.id }
            val updatedCount = ioThread {
                var count = 0
                allTransactions.filter { selected.contains(it.id.value) }.forEach { trn ->
                    val updated = when (trn) {
                        is Income -> trn.copy(category = primaryId)
                        is Expense -> trn.copy(category = primaryId)
                        is Transfer -> trn.copy(category = primaryId)
                    }
                    transactionRepository.save(updated)
                    extraCategoriesRepository.setExtraCategories(trn.id.value, extraIds)
                    count++
                }
                count
            }
            state = state.copy(selectedIds = persistentSetOf())
            reload(appliedCount = updatedCount)
        }
    }

    private fun reorderCategories(reordered: List<Category>) {
        state = state.copy(categories = reordered.toImmutableList())
        viewModelScope.launch {
            ioThread {
                reordered.forEachIndexed { index, cat ->
                    categoryRepository.save(cat.copy(orderNum = index.toDouble()))
                }
            }
        }
    }

    private data class LoadedData(
        val currency: String,
        val categories: List<Category>,
        val accounts: List<Account>,
        val transactions: List<Transaction>,
        val extras: ImmutableMap<UUID, ImmutableList<CategoryId>>,
    )
}
