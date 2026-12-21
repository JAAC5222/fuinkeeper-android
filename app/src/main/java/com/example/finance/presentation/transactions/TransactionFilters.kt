package com.example.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.finance.R

/** Campo de búsqueda con botón para borrar el texto. */
@Composable
internal fun TransactionSearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.transactions_search)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier.fillMaxWidth()
    )
}

/** Opción de un filtro: [key] nulo significa "sin filtrar". */
internal class FilterOption<T>(val key: T?, val label: String)

/** Fila de filtros desplegables: cuenta, categoría, fuente de ingreso y periodo. */
@Composable
internal fun TransactionFilterRow(
    state: TransactionsUiState,
    onWallet: (Long?) -> Unit,
    onCategory: (Long?) -> Unit,
    onIncomeSource: (Long?) -> Unit,
    onPeriod: (TransactionPeriod) -> Unit
) {
    val criteria = state.criteria
    val all = stringResource(R.string.transactions_filter_all)
    val periodLabels = TransactionPeriod.entries.associateWith { stringResource(it.label) }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterDropdown(
                title = stringResource(R.string.transactions_filter_account),
                selected = criteria.walletId,
                options = listOf(FilterOption<Long>(null, all)) + state.wallets.map { FilterOption(it.id, it.name) },
                onSelected = onWallet
            )
        }
        item {
            FilterDropdown(
                title = stringResource(R.string.transactions_filter_category),
                selected = criteria.categoryId,
                options = listOf(FilterOption<Long>(null, all)) + state.expenseCategories.map { FilterOption(it.id, it.name) },
                onSelected = onCategory
            )
        }
        item {
            FilterDropdown(
                title = stringResource(R.string.transactions_filter_income_source),
                selected = criteria.incomeSourceId,
                options = listOf(FilterOption<Long>(null, all)) + state.incomeCategories.map { FilterOption(it.id, it.name) },
                onSelected = onIncomeSource
            )
        }
        item {
            FilterDropdown(
                title = stringResource(R.string.transactions_filter_period),
                selected = criteria.period.takeIf { it != TransactionPeriod.ALL },
                options = TransactionPeriod.entries.map {
                    FilterOption(it.takeIf { p -> p != TransactionPeriod.ALL }, if (it == TransactionPeriod.ALL) all else periodLabels.getValue(it))
                },
                onSelected = { onPeriod(it ?: TransactionPeriod.ALL) }
            )
        }
    }
}

/** Chip que muestra el título o la opción elegida y despliega la lista de opciones. */
@Composable
private fun <T> FilterDropdown(
    title: String,
    selected: T?,
    options: List<FilterOption<T>>,
    onSelected: (T?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.key != null && it.key == selected }?.label

    Box {
        FilterChip(
            selected = selected != null,
            onClick = { expanded = true },
            label = { Text(selectedLabel ?: title, maxLines = 1) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelected(option.key)
                        expanded = false
                    }
                )
            }
        }
    }
}
