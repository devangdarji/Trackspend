package com.ivy.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.ui.ComposeViewModel
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionExtraCategoriesRepository
import com.ivy.domain.features.Features
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.utils.getDefaultFIATCurrency
import com.ivy.legacy.utils.ioThread
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.AllTrnsAct
import com.ivy.wallet.domain.action.transaction.TrnsWithDateDivsAct
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@Stable
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val trnsWithDateDivsAct: TrnsWithDateDivsAct,
    private val accountsAct: AccountsAct,
    private val categoryRepository: CategoryRepository,
    private val tagRepository: TagRepository,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val allTrnsAct: AllTrnsAct,
    private val features: Features,
    private val extraCategoriesRepository: TransactionExtraCategoriesRepository,
) : ComposeViewModel<SearchState, SearchEvent>() {

    private val transactions =
        mutableStateOf<ImmutableList<TransactionHistoryItem>>(persistentListOf())
    private val baseCurrency = mutableStateOf<String>(getDefaultFIATCurrency().currencyCode)
    private val accounts = mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private val categories = mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private val extraCategories =
        mutableStateOf<ImmutableMap<UUID, ImmutableList<CategoryId>>>(persistentMapOf())
    private val searchQuery = mutableStateOf("")

    @Composable
    fun getShouldShowAccountSpecificColorInTransactions(): Boolean {
        return features.showAccountColorsInTransactions.asEnabledState()
    }

    @Composable
    override fun uiState(): SearchState {
        LaunchedEffect(Unit) {
            search(searchQuery.value)
        }

        return SearchState(
            searchQuery = searchQuery.value,
            transactions = transactions.value,
            baseCurrency = baseCurrency.value,
            accounts = accounts.value,
            categories = categories.value,
            shouldShowAccountSpecificColorInTransactions = getShouldShowAccountSpecificColorInTransactions(),
            extraCategories = extraCategories.value,
        )
    }

    override fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.Search -> search(event.query)
        }
    }

    private fun search(query: String) {
        searchQuery.value = query
        val normalizedQuery = query.lowercase().trim()
        val tagQuery = normalizedQuery.removePrefix("#")

        viewModelScope.launch {
            val loadedExtraCats = ioThread { extraCategoriesRepository.findAllMap() }
            val queryResult = ioThread {
                val allCategories = categoryRepository.findAll()
                val categoryNameById = allCategories.associate { it.id to it.name.value.lowercase() }
                val tagNameById = tagRepository.findAll()
                    .associate { it.id to it.name.value.lowercase() }
                val tagIdsByTrn = tagRepository.findByAllTagsForAssociations()

                val filteredTransactions = allTrnsAct(Unit)
                    .filter { transaction ->
                        val matchesText = transaction.title.matchesQuery(normalizedQuery) ||
                            transaction.description.matchesQuery(normalizedQuery)
                        val matchesTag = tagQuery.isNotEmpty() &&
                            tagIdsByTrn[AssociationId(transaction.id.value)].orEmpty()
                                .any { assoc ->
                                    tagNameById[assoc.id]?.contains(tagQuery) == true
                                }
                        val trnCategoryIds = listOfNotNull(transaction.category) +
                            loadedExtraCats[transaction.id.value].orEmpty()
                        val matchesCategory = normalizedQuery.isNotEmpty() &&
                            trnCategoryIds.any { catId ->
                                categoryNameById[catId]?.contains(normalizedQuery) == true
                            }
                        matchesText || matchesTag || matchesCategory
                    }
                trnsWithDateDivsAct(
                    TrnsWithDateDivsAct.Input(
                        baseCurrency = baseCurrencyAct(Unit),
                        transactions = filteredTransactions
                    )
                ).toImmutableList()
            }

            transactions.value = queryResult
            baseCurrency.value = baseCurrencyAct(Unit)
            accounts.value = accountsAct(Unit)
            categories.value = categoryRepository.findAll().toImmutableList()
            extraCategories.value = loadedExtraCats
        }
    }

    private fun NotBlankTrimmedString?.matchesQuery(query: String): Boolean {
        return this?.value?.lowercase()?.contains(query) == true
    }
}
