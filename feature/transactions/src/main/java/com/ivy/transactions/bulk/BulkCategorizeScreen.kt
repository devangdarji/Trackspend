package com.ivy.transactions.bulk

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.legacy.utils.format
import com.ivy.navigation.navigation
import com.ivy.wallet.ui.theme.Gray
import com.ivy.wallet.ui.theme.Green
import com.ivy.wallet.ui.theme.Red
import com.ivy.wallet.ui.theme.components.IvyButton
import com.ivy.wallet.ui.theme.components.IvyToolbar
import com.ivy.wallet.ui.theme.modal.edit.ChooseCategoryModal
import com.ivy.wallet.ui.theme.toComposeColor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import java.util.UUID

@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("LongMethod")
fun BoxWithConstraintsScope.BulkCategorizeScreen(
    modifier: Modifier = Modifier,
) {
    val viewModel: BulkCategorizeViewModel = viewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    var chooseModalVisible by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UI.colors.pure)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        IvyToolbar(onBack = { nav.onBackPressed() }) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Bulk Categorize",
                style = UI.typo.b1.style(
                    fontWeight = FontWeight.ExtraBold,
                    color = UI.colors.pureInverse
                )
            )
        }

        Spacer(Modifier.height(8.dp))

        SearchInputRow(
            query = state.searchQuery,
            onQueryChange = { viewModel.onEvent(BulkCategorizeEvent.Search(it)) }
        )

        Spacer(Modifier.height(10.dp))

        CategoryFilterChips(
            filterMode = state.filterMode,
            selectedCategoryId = state.filterCategoryId,
            categories = state.categories,
            onFilterAll = { viewModel.onEvent(BulkCategorizeEvent.FilterAll) },
            onFilterUncategorized = { viewModel.onEvent(BulkCategorizeEvent.FilterUncategorized) },
            onFilterCategory = { viewModel.onEvent(BulkCategorizeEvent.FilterCategory(it)) },
        )

        Spacer(Modifier.height(10.dp))

        SelectionToolbar(
            totalCount = state.items.size,
            selectedCount = state.selectedIds.size,
            appliedCount = state.appliedCount,
            onSelectAll = { viewModel.onEvent(BulkCategorizeEvent.SelectAllVisible) },
            onClear = { viewModel.onEvent(BulkCategorizeEvent.ClearSelection) },
        )

        Spacer(Modifier.height(8.dp))

        TransactionSelectionList(
            items = state.items,
            selectedIds = state.selectedIds,
            currency = state.currency,
            onToggle = { viewModel.onEvent(BulkCategorizeEvent.ToggleSelection(it)) },
            modifier = Modifier.weight(1f)
        )

        if (state.selectedIds.isNotEmpty()) {
            BulkActionFooter(
                selectedCount = state.selectedIds.size,
                onChooseCategories = { chooseModalVisible = true }
            )
        }
    }

    ChooseCategoryModal(
        visible = chooseModalVisible,
        initialCategory = null,
        categories = state.categories,
        selectedCategories = emptyList(),
        multiSelect = true,
        showCategoryModal = {},
        onCategoryChanged = {},
        onCategoriesChanged = { chosen ->
            viewModel.onEvent(BulkCategorizeEvent.ApplyCategories(chosen))
            chooseModalVisible = false
        },
        onReorderCategories = { reordered ->
            viewModel.onEvent(BulkCategorizeEvent.ReorderCategories(reordered))
        },
        dismiss = { chooseModalVisible = false }
    )
}

@Composable
private fun SearchInputRow(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = "Search transactions by title or note...",
                style = UI.typo.c.style(color = Gray)
            )
        }
    )
}

@Composable
private fun CategoryFilterChips(
    filterMode: BulkCategoryFilter,
    selectedCategoryId: CategoryId?,
    categories: ImmutableList<Category>,
    onFilterAll: () -> Unit,
    onFilterUncategorized: () -> Unit,
    onFilterCategory: (CategoryId) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChipPill(
            label = "All",
            selected = filterMode == BulkCategoryFilter.ALL,
            onClick = onFilterAll
        )
        FilterChipPill(
            label = "Uncategorized",
            selected = filterMode == BulkCategoryFilter.UNCATEGORIZED,
            onClick = onFilterUncategorized
        )
        categories.forEach { cat ->
            FilterChipPill(
                label = cat.name.value,
                selected = filterMode == BulkCategoryFilter.BY_CATEGORY &&
                    selectedCategoryId == cat.id,
                onClick = { onFilterCategory(cat.id) }
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        modifier = Modifier
            .clip(UI.shapes.rFull)
            .background(if (selected) UI.colors.pureInverse else UI.colors.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        text = label,
        style = UI.typo.c.style(
            color = if (selected) UI.colors.pure else UI.colors.pureInverse,
            fontWeight = FontWeight.Bold
        )
    )
}

@Composable
private fun SelectionToolbar(
    totalCount: Int,
    selectedCount: Int,
    appliedCount: Int?,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        if (appliedCount != null) {
            Text(
                modifier = Modifier.padding(bottom = 6.dp),
                text = "Updated categories on $appliedCount transaction(s).",
                style = UI.typo.c.style(color = Green, fontWeight = FontWeight.Bold)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$selectedCount of $totalCount selected",
                style = UI.typo.c.style(color = Gray, fontWeight = FontWeight.Bold)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (totalCount > 0 && selectedCount < totalCount) {
                    SmallActionPill(label = "Select All", onClick = onSelectAll)
                }
                if (selectedCount > 0) {
                    SmallActionPill(label = "Clear", onClick = onClear)
                }
            }
        }
    }
}

@Composable
private fun SmallActionPill(
    label: String,
    onClick: () -> Unit,
) {
    Text(
        modifier = Modifier
            .clip(UI.shapes.rFull)
            .background(UI.colors.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        text = label,
        style = UI.typo.c.style(color = UI.colors.pureInverse, fontWeight = FontWeight.Bold)
    )
}

@Composable
private fun TransactionSelectionList(
    items: ImmutableList<BulkTransactionItem>,
    selectedIds: ImmutableSet<UUID>,
    currency: String,
    onToggle: (UUID) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No matching transactions found.",
                style = UI.typo.b2.style(color = Gray)
            )
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items, key = { it.id }) { item ->
                BulkTransactionRow(
                    item = item,
                    selected = selectedIds.contains(item.id),
                    currency = currency,
                    onClick = { onToggle(item.id) }
                )
            }
            item {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun BulkTransactionRow(
    item: BulkTransactionItem,
    selected: Boolean,
    currency: String,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) UI.colors.pureInverse else UI.colors.medium
    val categorySummary = if (item.categoryNames.isEmpty()) {
        "Uncategorized"
    } else {
        item.categoryNames.joinToString(", ")
    }
    val amountColor = when (item.type) {
        TransactionType.INCOME -> Green
        TransactionType.EXPENSE -> Red
        TransactionType.TRANSFER -> Gray
    }
    val sign = when (item.type) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "-"
        TransactionType.TRANSFER -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .border(width = 1.5.dp, color = borderColor, shape = UI.shapes.r4)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) UI.colors.pureInverse else UI.colors.pure)
                .border(1.5.dp, borderColor, CircleShape)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = UI.typo.b2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(Modifier.height(2.dp))
            val meta = listOf(item.dateLabel, item.accountName, categorySummary)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            Text(
                text = meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = UI.typo.c.style(
                    color = item.primaryCategoryColorInt?.toComposeColor() ?: Gray,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "$sign${item.amount.format(currency)} $currency",
            style = UI.typo.nB2.style(
                color = amountColor,
                fontWeight = FontWeight.ExtraBold
            )
        )
    }
}

@Composable
private fun BulkActionFooter(
    selectedCount: Int,
    onChooseCategories: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(UI.colors.medium)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$selectedCount selected",
            style = UI.typo.b2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.Bold
            )
        )
        IvyButton(
            text = "Set Categories",
            iconStart = com.ivy.ui.R.drawable.ic_edit
        ) {
            onChooseCategories()
        }
    }
}
