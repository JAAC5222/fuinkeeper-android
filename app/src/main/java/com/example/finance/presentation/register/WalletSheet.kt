package com.example.finance.presentation.register

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.RoundingMode
import com.example.finance.R
import com.example.finance.data.local.entity.WalletType
import com.example.finance.domain.model.Wallet
import com.example.finance.util.iconForName
import com.example.finance.util.walletColors
import com.example.finance.util.walletIcons

/**
 * Panel inferior para crear o editar una billetera o banco, con color e ícono a la vista.
 * Con [wallet] edita esa billetera y, si hay [onDelete], ofrece eliminarla.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletSheet(
    wallet: Wallet? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (name: String, type: WalletType, balance: Double, colorHex: String, iconName: String) -> Unit
) {
    val editing = wallet != null
    val initialBalance = remember(wallet?.id) {
        wallet?.balance?.toBigDecimal()?.setScale(2, RoundingMode.HALF_UP)?.toPlainString().orEmpty()
    }
    var name by rememberSaveable(wallet?.id) { mutableStateOf(wallet?.name.orEmpty()) }
    var balance by rememberSaveable(wallet?.id) { mutableStateOf(initialBalance) }
    var icon by rememberSaveable(wallet?.id) { mutableStateOf<String?>(null) }
    var colorHex by rememberSaveable(wallet?.id) { mutableStateOf(wallet?.colorHex ?: walletColors.first()) }
    var isCredit by rememberSaveable(wallet?.id) { mutableStateOf(wallet?.isCredit ?: false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    // Conserva el color actual como opción aunque no esté en la paleta.
    val colors = remember(wallet?.id) {
        if (wallet == null) walletColors else (listOf(wallet.colorHex) + walletColors).distinctBy { it.uppercase() }
    }
    val amount = if (balance.isBlank()) 0.0 else balance.toDoubleOrNull()
    val color = Color(android.graphics.Color.parseColor(colorHex))
    val shownIcon = icon ?: wallet?.iconName ?: if (isCredit) "credit_card" else "account_balance_wallet"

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
                    stringResource(if (editing) R.string.register_edit_wallet_bank else R.string.wallets_new_account),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                AccountCard(
                    color = color,
                    icon = shownIcon,
                    name = name,
                    onNameChange = { name = it },
                    balance = balance,
                    // Al editar se admite saldo negativo (un débito sobregirado).
                    onBalanceChange = { balance = sanitizeMoneyInput(it, allowNegative = editing) },
                    balanceLabel = when {
                        isCredit -> R.string.wallets_current_debt
                        editing -> R.string.register_wallet_balance
                        else -> R.string.wallets_initial_balance
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.wallets_decoration), Modifier.padding(horizontal = 16.dp))
                    ColorRow(colors, colorHex) { colorHex = it }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.label_icon))
                    IconGrid(walletIcons, selected = shownIcon, color = color) { icon = it }
                    CreditCardSwitch(checked = isCredit) { checked ->
                        isCredit = checked
                        // Un saldo usado como débito pasa a ser deuda, y viceversa.
                        if (wallet != null) {
                            val value = initialBalance.toBigDecimal()
                            balance = when {
                                checked == wallet.isCredit -> initialBalance
                                checked -> value.abs().toPlainString()
                                else -> value.negate().toPlainString()
                            }
                        }
                    }
                    if (onDelete != null) {
                        TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    saved = true
                    // Si no se tocó el saldo, se respeta el actual (pudo cambiar con el panel abierto).
                    val untouched = wallet != null && isCredit == wallet.isCredit && balance == initialBalance
                    val type = when {
                        wallet == null -> if (isCredit) WalletType.CREDIT else WalletType.CASH
                        isCredit == wallet.isCredit -> wallet.type
                        isCredit -> WalletType.CREDIT
                        else -> WalletType.CARD
                    }
                    onSave(
                        name.trim(),
                        type,
                        if (untouched) wallet!!.balance else amount ?: 0.0,
                        colorHex,
                        shownIcon
                    )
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

    if (confirmingDelete && wallet != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.register_delete_wallet_bank)) },
            text = { Text(stringResource(R.string.register_delete_wallet_bank_message, wallet.name)) },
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
private fun AccountCard(
    color: Color,
    icon: String,
    name: String,
    onNameChange: (String) -> Unit,
    balance: String,
    onBalanceChange: (String) -> Unit,
    @StringRes balanceLabel: Int
) {
    val shade = Color.Black.copy(alpha = 0.15f)

    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(color)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(shade)
                    .drawBehind {
                        val width = 2.dp.toPx()
                        drawCircle(
                            Color.White,
                            radius = (size.minDimension - width) / 2,
                            style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
                        )
                    }
            ) {
                Icon(iconForName(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            UnderlinedField(
                value = name,
                onValueChange = onNameChange,
                placeholder = stringResource(R.string.wallets_enter_title),
                textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            UnderlinedField(
                value = balance,
                onValueChange = onBalanceChange,
                placeholder = "0",
                textStyle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = MoneyVisualTransformation,
                modifier = Modifier.weight(1f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(shade)
            ) {
                Text("$", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
        }

        Text(
            stringResource(balanceLabel),
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

/** Deja solo dígitos, un punto con hasta 2 decimales y, si se permite, un "-" al inicio. */
private fun sanitizeMoneyInput(input: String, allowNegative: Boolean): String {
    val negative = allowNegative && input.startsWith("-")
    val whole = input.substringBefore('.').filter { it.isDigit() }
    val decimals = if ('.' in input) input.substringAfter('.').filter { it.isDigit() }.take(2) else null
    return (if (negative) "-" else "") + whole + (decimals?.let { ".$it" } ?: "")
}

/** Muestra "-$1,234.50" a partir del texto plano "-1234.50", sin alterar lo que se guarda. */
private object MoneyVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

        val negative = raw.startsWith("-")
        val body = raw.removePrefix("-")
        val whole = body.substringBefore('.')
        val out = StringBuilder()
        // map[i] = posición en el texto mostrado del carácter i del texto plano.
        val map = IntArray(raw.length + 1)
        if (negative) {
            out.append('-')
            map[0] = 0
        }
        out.append('$')
        val offset = if (negative) 1 else 0
        for (i in body.indices) {
            if (i < whole.length && i > 0 && (whole.length - i) % 3 == 0) out.append(',')
            map[offset + i] = out.length
            out.append(body[i])
        }
        map[raw.length] = out.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = map[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int): Int {
                val index = map.indexOfFirst { it >= offset }
                return if (index == -1) raw.length else index.coerceAtMost(raw.length)
            }
        }
        return TransformedText(AnnotatedString(out.toString()), mapping)
    }
}

@Composable
private fun UnderlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val style = textStyle.copy(color = Color.White)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(Color.White),
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        modifier = modifier,
        decorationBox = { field ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(
                            Color.Black.copy(alpha = 0.6f),
                            Offset(0f, size.height),
                            Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .padding(vertical = 6.dp)
            ) {
                if (value.isEmpty()) {
                    Text(placeholder, style = style.copy(color = Color.White.copy(alpha = 0.6f)), modifier = Modifier.fillMaxWidth())
                }
                field()
            }
        }
    )
}

@Composable
internal fun ColorRow(options: List<String>, selected: String, onSelected: (String) -> Unit) {
    // Arranca desplazada para que el color elegido de inicio quede a la vista.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (options.indexOf(selected) - 2).coerceAtLeast(0))
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(options) { hex ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(android.graphics.Color.parseColor(hex)))
                    .clickable(role = Role.RadioButton) { onSelected(hex) }
            ) {
                if (hex == selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
            }
        }
    }
}

@Composable
internal fun IconGrid(options: List<String>, selected: String, color: Color, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { name ->
                    val isSelected = name == selected
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) color else MaterialTheme.colorScheme.surfaceVariant)
                                .selectable(selected = isSelected, role = Role.RadioButton) { onSelected(name) }
                        ) {
                            Icon(
                                iconForName(name),
                                contentDescription = name,
                                tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
