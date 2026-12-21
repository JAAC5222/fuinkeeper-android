package com.example.finance.presentation.register

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.finance.R
import com.example.finance.domain.model.Category
import com.example.finance.util.iconForName

/** Eliminación ofrecida al editar: [title] y [message] de la confirmación, y [onConfirm] al aceptar. */
class CategoryDeletion(@StringRes val title: Int, val message: String, val onConfirm: () -> Unit)

/**
 * Alta o edición de una categoría en un panel inferior, para gastos e ingresos. Con [category]
 * se editan sus datos y el botón guarda en lugar de crear. Arriba va una vista previa
 * del círculo tal como se verá en Registrar; debajo, nombre, color e ícono, y el presupuesto
 * mensual opcional si [showBudget] (solo tiene sentido en gastos).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySheet(
    @StringRes title: Int,
    @StringRes nameLabel: Int,
    icons: List<String>,
    colors: List<String>,
    defaultColor: String,
    showBudget: Boolean,
    onDismiss: () -> Unit,
    category: Category? = null,
    deletion: CategoryDeletion? = null,
    onSave: (name: String, budgetLimit: Double, colorHex: String, iconName: String) -> Unit
) {
    val editing = category != null
    var name by rememberSaveable(category?.id) { mutableStateOf(category?.name.orEmpty()) }
    var budget by rememberSaveable(category?.id) {
        mutableStateOf(
            category?.budgetLimit?.takeIf { it > 0.0 }?.toBigDecimal()?.stripTrailingZeros()?.toPlainString().orEmpty()
        )
    }
    var icon by rememberSaveable(category?.id) { mutableStateOf(category?.iconName ?: icons.first()) }
    var colorHex by rememberSaveable(category?.id) { mutableStateOf(category?.colorHex ?: defaultColor) }
    var saved by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    // Conserva el color actual como opción aunque no esté en la paleta.
    val colorOptions = remember(category?.id, colors) {
        if (category == null) colors else (listOf(category.colorHex) + colors).distinctBy { it.uppercase() }
    }

    val amount = if (budget.isBlank()) 0.0 else budget.toDoubleOrNull()
    val target = Color(android.graphics.Color.parseColor(colorHex))
    val color by animateColorAsState(target, label = "categoryColor")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.imePadding()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                CategoryPreview(icon = icon, color = color, showBudgetRing = (amount ?: 0.0) > 0.0)

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(nameLabel)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showBudget) OutlinedTextField(
                        value = budget,
                        onValueChange = { budget = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.categories_monthly_budget)) },
                        prefix = { Text("$") },
                        singleLine = true,
                        isError = amount == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.label_color), Modifier.padding(horizontal = 16.dp))
                    ColorRow(colorOptions, colorHex) { colorHex = it }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.label_icon))
                    IconGrid(icons, selected = icon, color = color) { icon = it }
                    if (deletion != null) {
                        TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    saved = true
                    onSave(name.trim(), amount ?: 0.0, colorHex, icon)
                },
                enabled = name.isNotBlank() && amount != null && !saved,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(16.dp)
                    .widthIn(min = 160.dp)
            ) { Text(stringResource(if (editing) R.string.action_save else R.string.action_create).uppercase()) }
        }
    }

    if (confirmingDelete && deletion != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(deletion.title)) },
            text = { Text(deletion.message) },
            confirmButton = {
                TextButton(onClick = deletion.onConfirm) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun CategoryPreview(icon: String, color: Color, showBudgetRing: Boolean) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
            if (showBudgetRing) {
                CircularProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier.fillMaxSize(),
                    color = color.copy(alpha = 0.3f),
                    strokeWidth = 3.dp,
                    trackColor = Color.Transparent
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (showBudgetRing) 80.dp else 96.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.18f))
            ) {
                Icon(iconForName(icon), contentDescription = null, tint = color, modifier = Modifier.size(40.dp))
            }
        }
    }
}
