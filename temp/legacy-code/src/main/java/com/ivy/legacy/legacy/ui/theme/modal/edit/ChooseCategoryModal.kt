package com.ivy.wallet.ui.theme.modal.edit

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.design.utils.thenIf
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.drawColoredShadow
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.onScreenStart
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.Gradient
import com.ivy.wallet.ui.theme.Ivy
import com.ivy.wallet.ui.theme.Orange
import com.ivy.wallet.ui.theme.Red
import com.ivy.wallet.ui.theme.components.ItemIconSDefaultIcon
import com.ivy.wallet.ui.theme.components.IvyBorderButton
import com.ivy.wallet.ui.theme.components.IvyCircleButton
import com.ivy.wallet.ui.theme.components.WrapContentRow
import com.ivy.wallet.ui.theme.findContrastTextColor
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalSave
import com.ivy.wallet.ui.theme.modal.ModalSkip
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.ivy.wallet.ui.theme.toComposeColor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Suppress("ParameterNaming", "LongParameterList")
@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.ChooseCategoryModal(
    id: UUID = UUID.randomUUID(),
    visible: Boolean,
    initialCategory: Category?,
    categories: List<Category>,

    showCategoryModal: (Category?) -> Unit,
    onCategoryChanged: (Category?) -> Unit,
    selectedCategories: List<Category> = listOfNotNull(initialCategory),
    multiSelect: Boolean = false,
    onCategoriesChanged: ((List<Category>) -> Unit)? = null,
    onReorderCategories: ((List<Category>) -> Unit)? = null,
    dismiss: () -> Unit
) {
    var selectedCategory by remember(initialCategory) {
        mutableStateOf(initialCategory)
    }
    var pickedCategories by remember(visible, selectedCategories, initialCategory) {
        mutableStateOf(selectedCategories)
    }
    var reorderMode by remember(visible) {
        mutableStateOf(false)
    }
    var orderedCategories by remember(categories, visible) {
        mutableStateOf(categories)
    }

    IvyModal(
        id = id,
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            if (reorderMode && onReorderCategories != null) {
                ModalSave {
                    onReorderCategories(orderedCategories)
                    reorderMode = false
                }
            } else if (multiSelect) {
                ModalSave {
                    onCategoriesChanged?.invoke(pickedCategories)
                    onCategoryChanged(pickedCategories.firstOrNull())
                    dismiss()
                }
            } else {
                ModalSkip {
                    save(
                        category = selectedCategory,
                        onCategoryChanged = onCategoryChanged,
                        dismiss = dismiss
                    )
                }
            }
        }
    ) {
        val view = LocalView.current
        onScreenStart {
            hideKeyboard(view)
        }

        Spacer(Modifier.height(32.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                ModalTitle(
                    text = when {
                        reorderMode -> "Reorder Categories"
                        multiSelect -> "Choose Categories (${pickedCategories.size})"
                        else -> stringResource(R.string.choose_category)
                    }
                )
            }
            if (onReorderCategories != null && categories.size > 1) {
                Text(
                    modifier = Modifier
                        .clip(UI.shapes.rFull)
                        .background(if (reorderMode) UI.colors.pureInverse else UI.colors.medium)
                        .clickable {
                            if (reorderMode) {
                                onReorderCategories(orderedCategories)
                                reorderMode = false
                            } else {
                                orderedCategories = categories
                                reorderMode = true
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    text = if (reorderMode) "Done" else "Reorder",
                    style = UI.typo.c.style(
                        color = if (reorderMode) UI.colors.pure else UI.colors.pureInverse,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        if (reorderMode) {
            CategoryReorderList(
                categories = orderedCategories.toImmutableList(),
                onUpdateOrder = { updated ->
                    orderedCategories = updated
                }
            )
        } else {
            CategoryPicker(
                categories = categories,
                selectedCategories = if (multiSelect) pickedCategories else listOfNotNull(selectedCategory),
                multiSelect = multiSelect,
                showCategoryModal = showCategoryModal,
                onEditCategory = {
                    showCategoryModal(it)
                },
                onSelected = { clicked ->
                    if (multiSelect) {
                        if (clicked == null) {
                            pickedCategories = emptyList()
                        } else {
                            val exists = pickedCategories.any { it.id == clicked.id }
                            pickedCategories = if (exists) {
                                pickedCategories.filterNot { it.id == clicked.id }
                            } else {
                                pickedCategories + clicked
                            }
                        }
                    } else {
                        selectedCategory = clicked
                        save(
                            shouldDismissModal = clicked != null,
                            category = clicked,
                            onCategoryChanged = onCategoryChanged,
                            dismiss = dismiss
                        )
                    }
                },
                onDeselectCategory = { cat ->
                    if (multiSelect) {
                        pickedCategories = pickedCategories.filterNot { it.id == cat.id }
                    } else {
                        selectedCategory = null
                        save(
                            shouldDismissModal = false,
                            category = null,
                            onCategoryChanged = onCategoryChanged,
                            dismiss = dismiss
                        )
                    }
                }
            )
        }

        Spacer(Modifier.height(56.dp))
    }
}

@Composable
@Suppress("MagicNumber")
private fun CategoryReorderList(
    categories: ImmutableList<Category>,
    onUpdateOrder: (List<Category>) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 340.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier.padding(bottom = 4.dp),
            text = "Pin frequent categories to the top with arrows or Top.",
            style = UI.typo.c.style(color = com.ivy.wallet.ui.theme.Gray)
        )
        categories.forEachIndexed { index, cat ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(UI.shapes.r4)
                    .background(UI.colors.medium)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val catColor = cat.color.value.toComposeColor()
                ItemIconSDefaultIcon(
                    modifier = Modifier.background(catColor, CircleShape),
                    iconName = cat.icon?.id,
                    defaultIcon = R.drawable.ic_custom_category_s,
                    tint = findContrastTextColor(catColor)
                )
                Text(
                    modifier = Modifier.weight(1f),
                    text = cat.name.value,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = UI.typo.b2.style(
                        color = UI.colors.pureInverse,
                        fontWeight = FontWeight.Bold
                    )
                )
                if (index > 0) {
                    ReorderActionChip(label = "Top") {
                        val updated = categories.toMutableList()
                        val moved = updated.removeAt(index)
                        updated.add(0, moved)
                        onUpdateOrder(updated)
                    }
                    ReorderActionChip(label = "Up") {
                        val updated = categories.toMutableList()
                        val moved = updated.removeAt(index)
                        updated.add(index - 1, moved)
                        onUpdateOrder(updated)
                    }
                }
                if (index < categories.lastIndex) {
                    ReorderActionChip(label = "Dn") {
                        val updated = categories.toMutableList()
                        val moved = updated.removeAt(index)
                        updated.add(index + 1, moved)
                        onUpdateOrder(updated)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderActionChip(
    label: String,
    onClick: () -> Unit,
) {
    Text(
        modifier = Modifier
            .clip(UI.shapes.rFull)
            .background(UI.colors.pure)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        text = label,
        style = UI.typo.c.style(
            color = UI.colors.pureInverse,
            fontWeight = FontWeight.Bold
        )
    )
}

private fun save(
    shouldDismissModal: Boolean = true,

    category: Category?,
    onCategoryChanged: (Category?) -> Unit,
    dismiss: () -> Unit
) {
    onCategoryChanged(category)
    if (shouldDismissModal) {
        dismiss()
    }
}

@ExperimentalFoundationApi
@Suppress("ParameterNaming", "LongParameterList")
@Composable
private fun CategoryPicker(
    categories: List<Category>,
    selectedCategories: List<Category>,
    multiSelect: Boolean,
    showCategoryModal: (Category?) -> Unit,
    onEditCategory: (Category) -> Unit,
    onSelected: (Category?) -> Unit,
    onDeselectCategory: (Category) -> Unit,
) {
    val data = mutableListOf<Any>()
    data.addAll(categories)
    data.add(AddNewCategory())

    WrapContentRow(
        modifier = Modifier
            .padding(horizontal = 16.dp),
        horizontalMarginBetweenItems = 12.dp,
        verticalMarginBetweenRows = 12.dp,
        items = data
    ) {
        when (it) {
            is Category -> {
                val isSelected = selectedCategories.any { sel -> sel.id == it.id }
                CategoryButton(
                    category = it,
                    selected = isSelected,
                    onClick = {
                        onSelected(it)
                    },
                    onLongClick = {
                        onEditCategory(it)
                    },
                    onDeselect = {
                        if (multiSelect) {
                            onDeselectCategory(it)
                        } else {
                            onSelected(null)
                        }
                    }
                )
            }

            is AddNewCategory -> {
                AddNewButton {
                    showCategoryModal(null)
                }
            }
        }
    }
}

@ExperimentalFoundationApi
@Composable
private fun CategoryButton(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeselect: () -> Unit,
) {
    val categoryColor = category.color.value.toComposeColor()

    val rFull = UI.shapes.rFull

    Row(
        modifier = Modifier
            .thenIf(selected) {
                drawColoredShadow(categoryColor)
            }
            .clip(UI.shapes.rFull)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .border(
                width = 2.dp,
                color = if (selected) UI.colors.pureInverse else UI.colors.medium,
                shape = UI.shapes.rFull
            )
            .thenIf(selected) {
                background(categoryColor, rFull)
            }
            .testTag("choose_category_button"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(if (selected) 12.dp else 8.dp))

        ItemIconSDefaultIcon(
            modifier = Modifier
                .background(categoryColor, CircleShape),
            iconName = category.icon?.id,
            defaultIcon = R.drawable.ic_custom_category_s,
            tint = findContrastTextColor(categoryColor)
        )

        Text(
            modifier = Modifier
                .padding(vertical = 12.dp)
                .padding(
                    start = if (selected) 12.dp else 12.dp,
                    end = if (selected) 20.dp else 24.dp
                ),
            text = category.name.value,
            style = UI.typo.b2.style(
                color = if (selected) {
                    findContrastTextColor(categoryColor)
                } else {
                    UI.colors.pureInverse
                },
                fontWeight = FontWeight.SemiBold
            )
        )

        if (selected) {
            val deselectBtnBackground = findContrastTextColor(categoryColor)
            IvyCircleButton(
                modifier = Modifier
                    .size(32.dp),
                icon = R.drawable.ic_remove,
                backgroundGradient = Gradient.solid(deselectBtnBackground),
                tint = findContrastTextColor(deselectBtnBackground)
            ) {
                onDeselect()
            }

            Spacer(Modifier.width(8.dp))
        }
    }
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun AddNewButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    IvyBorderButton(
        modifier = modifier,
        text = stringResource(R.string.add_new),
        backgroundGradient = Gradient.solid(UI.colors.mediumInverse),
        iconStart = R.drawable.ic_plus,
        textStyle = UI.typo.b2.style(
            color = UI.colors.pureInverse,
            fontWeight = FontWeight.Bold
        ),
        iconTint = UI.colors.pureInverse,
        padding = 10.dp,
        onClick = onClick
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
private class AddNewCategory

@ExperimentalFoundationApi
@Preview
@Composable
private fun PreviewChooseCategoryModal() {
    IvyWalletPreview {
        val categories = mutableListOf(
            Category(
                name = NotBlankTrimmedString.unsafe("Test"),
                color = ColorInt(Ivy.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            ),
            Category(
                name = NotBlankTrimmedString.unsafe("Second"),
                color = ColorInt(Orange.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            ),
            Category(
                name = NotBlankTrimmedString.unsafe("Third"),
                color = ColorInt(Red.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            ),
        )

        ChooseCategoryModal(
            visible = true,
            initialCategory = categories.first(),
            categories = categories,
            showCategoryModal = { },
            onCategoryChanged = { }
        ) {
        }
    }
}
