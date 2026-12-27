package com.ivy.data.backup

import kotlinx.collections.immutable.ImmutableList

@Suppress("DataClassDefaultValues")
data class ImportResult(
    val rowsFound: Int,
    val transactionsImported: Int,
    val accountsImported: Int,
    val categoriesImported: Int,
    val failedRows: ImmutableList<CSVRow>,
    val passwordRequired: Boolean = false,
    val invalidPassword: Boolean = false,
)
