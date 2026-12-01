package com.example.finance.presentation.register

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.finance.R
import com.example.finance.data.local.entity.WalletType
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.Wallet
import com.example.finance.presentation.components.bouncyClickable
import com.example.finance.util.categoryColors
import com.example.finance.util.categoryIncomeIcons
import com.example.finance.util.iconForName
import com.example.finance.util.walletIcons
import java.math.RoundingMode

@Composable
fun EditIncomeSourceDialog(
    source: Category,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember(source.id) { mutableStateOf(source.name) }
    var icon by remember(source.id) { mutableStateOf(source.iconName) }
    var color by remember(source.id) { mutableStateOf(source.colorHex) }

    EditItemDialog(
        title = R.string.register_edit_income_source,
        deleteTitle = R.string.register_delete_income_source,
        deleteMessage = stringResource(R.string.register_delete_income_source_message, source.name),
        canSave = name.isNotBlank(),
        onDismiss = onDismiss,
        onSave = { onSave(source.copy(name = name.trim(), iconName = icon, colorHex = color)) },
        onDelete = onDelete
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.register_income_source_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        IconPicker(categoryIncomeIcons, icon) { icon = it }
        ColorPicker(color) { color = it }
    }
}

@Composable
fun EditWalletDialog(
    wallet: Wallet,
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit,
    onDelete: () -> Unit
) {
    val initialBalance = remember(wallet.id) {
        wallet.balance.toBigDecimal().setScale(2, RoundingMode.HALF_UP).toPlainString()
    }
    var name by remember(wallet.id) { mutableStateOf(wallet.name) }
    var balance by remember(wallet.id) { mutableStateOf(initialBalance) }
    var icon by remember(wallet.id) { mutableStateOf(wallet.iconName) }
    var color by remember(wallet.id) { mutableStateOf(wallet.colorHex) }
    var isCredit by remember(wallet.id) { mutableStateOf(wallet.isCredit) }

    EditItemDialog(
        title = R.string.register_edit_wallet_bank,
        deleteTitle = R.string.register_delete_wallet_bank,
        deleteMessage = stringResource(R.string.register_delete_wallet_bank_message, wallet.name),
        canSave = name.isNotBlank() && balance.toDoubleOrNull() != null,
        onDismiss = onDismiss,
        onSave = {
            // Si no se tocó el saldo, se respeta el actual (pudo cambiar con el diálogo abierto).
            val untouched = isCredit == wallet.isCredit && balance == initialBalance
            val newBalance = if (untouched) wallet.balance else balance.toDouble()
            val type = when {
                isCredit == wallet.isCredit -> wallet.type
                isCredit -> WalletType.CREDIT
                else -> WalletType.CARD
            }
            onSave(wallet.copy(name = name.trim(), type = type, balance = newBalance, iconName = icon, colorHex = color))
        },
        onDelete = onDelete
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.wallets_wallet_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = balance,
            onValueChange = { balance = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
            label = {
                Text(stringResource(if (isCredit) R.string.wallets_current_debt else R.string.register_wallet_balance))
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        CreditCardSwitch(checked = isCredit) { checked ->
            isCredit = checked
            // Un saldo usado como débito pasa a ser deuda, y viceversa.
            val value = initialBalance.toBigDecimal()
            balance = when {
                checked == wallet.isCredit -> initialBalance
                checked -> value.abs().toPlainString()
                else -> value.negate().toPlainString()
            }
        }
        IconPicker(walletIcons, icon) { icon = it }
        ColorPicker(color) { color = it }
    }
}

@Composable
internal fun CreditCardSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.wallets_is_credit_card))
            Switch(checked = checked, onCheckedChange = null)
        }
        if (checked) {
            Text(
                stringResource(R.string.wallets_credit_card_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Diálogo de edición con botón de eliminar y su confirmación. */
@Composable
private fun EditItemDialog(
    @StringRes title: Int,
    @StringRes deleteTitle: Int,
    deleteMessage: String,
    canSave: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    fields: @Composable () -> Unit
) {
    var confirmingDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                fields()
                TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = onSave, enabled = canSave) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(deleteTitle)) },
            text = { Text(deleteMessage) },
            confirmButton = {
                TextButton(onClick = onDelete) {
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
private fun IconPicker(options: List<String>, selectedIcon: String, onSelected: (String) -> Unit) {
    Text(stringResource(R.string.label_icon), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { icon ->
            val selected = selectedIcon == icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .bouncyClickable(scaleDown = 0.85f) { onSelected(icon) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    iconForName(icon),
                    contentDescription = icon,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ColorPicker(selectedColor: String, onSelected: (String) -> Unit) {
    Text(stringResource(R.string.label_color), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(categoryColors) { hex ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(android.graphics.Color.parseColor(hex)))
                    .padding(4.dp)
                    .bouncyClickable(scaleDown = 0.85f) { onSelected(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (selectedColor.equals(hex, ignoreCase = true)) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
