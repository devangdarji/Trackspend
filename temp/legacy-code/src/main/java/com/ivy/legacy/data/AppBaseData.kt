package com.ivy.legacy.data

import androidx.compose.runtime.Immutable
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.legacy.datamodel.Account
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import java.util.UUID

@Immutable
@Suppress("DataClassDefaultValues", "DataClassTypedIDs")
data class AppBaseData(
    val baseCurrency: String,
    val accounts: ImmutableList<Account>,
    val categories: ImmutableList<Category>,
    val extraCategoriesByTransactionId: ImmutableMap<UUID, ImmutableList<CategoryId>> =
        persistentMapOf(),
)
