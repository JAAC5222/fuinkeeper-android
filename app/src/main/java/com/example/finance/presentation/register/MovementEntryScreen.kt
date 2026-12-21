package com.example.finance.presentation.register

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.finance.R
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.Wallet
import com.example.finance.util.AmountExpression
import com.example.finance.util.formatMoney
import com.example.finance.util.iconForName
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Valores con los que se abre la pantalla al editar un movimiento. */
data class MovementInitial(
    val amountExpression: String,
    val note: String,
    val expenseMode: ExpenseMode,
    val dateMillis: Long,
    /** Importe que el saldo de la billetera ya tiene aplicado (el original, si era un egreso). */
    val countedAmount: Double
)

private const val DAYS_BEFORE = 30L
private const val DAYS_AFTER = 1L

/**
 * Captura a pantalla completa de un egreso o una transferencia, con calculadora y selector de fecha.
 * [showExpenseMode] en false (transferencias) oculta el modo de egreso y se entrega PERSONAL.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementEntryScreen(
    wallet: Wallet,
    targetName: String,
    targetIconName: String,
    targetColorHex: String,
    showExpenseMode: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, note: String, expenseMode: ExpenseMode, dateMillis: Long) -> Unit,
    sourceName: String = wallet.name,
    /** En false (ingresos) no se revisa que la billetera tenga saldo. */
    requireFunds: Boolean = true,
    /** Al editar: valores iniciales y botón para eliminar. */
    initial: MovementInitial? = null,
    onDelete: (() -> Unit)? = null
) {
    val today = remember { LocalDate.now() }
    var expression by rememberSaveable { mutableStateOf(initial?.amountExpression.orEmpty()) }
    var epochDay by rememberSaveable {
        mutableLongStateOf(
            initial?.dateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
                ?: today.toEpochDay()
        )
    }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var expenseMode by rememberSaveable { mutableStateOf(initial?.expenseMode ?: ExpenseMode.PERSONAL) }
    var showKeypad by rememberSaveable { mutableStateOf(true) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(epochDay)
    val amount = AmountExpression.evaluate(expression)?.toDouble()
    // Al editar, el saldo ya descuenta el importe original.
    val insufficient = requireFunds && amount != null && !wallet.canCover(amount - (initial?.countedAmount ?: 0.0))
    val canSave = amount != null && amount > 0.0 && !insufficient && !saved

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // Se obtiene dentro del diálogo: tiene su propia ventana y foco.
        val focusManager = LocalFocusManager.current
        val noteFocus = remember { FocusRequester() }

        fun openKeypad() {
            focusManager.clearFocus()
            showKeypad = true
        }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Header(sourceName, targetName, targetIconName, targetColorHex, date, today, onDismiss)

                    SectionTitle(R.string.label_amount)
                    AmountBox(expression, active = showKeypad, onClick = ::openKeypad)
                    if (insufficient) {
                        Text(
                            stringResource(R.string.err_insufficient_balance, formatMoney(wallet.balance)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    SectionTitle(R.string.expense_date)
                    DateSelector(date, today, onSelected = { epochDay = it.toEpochDay() }) {
                        focusManager.clearFocus()
                        showCalendar = true
                    }

                    SectionTitle(R.string.label_note_optional)
                    TextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text(stringResource(R.string.expense_note_hint)) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(noteFocus)
                            .onFocusChanged { if (it.isFocused) showKeypad = false }
                    )

                    if (showExpenseMode) {
                        SectionTitle(R.string.label_expense_mode)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                ExpenseMode.PERSONAL to R.string.expense_mode_personal,
                                ExpenseMode.PERCENTAGES to R.string.expense_mode_percentages,
                                ExpenseMode.FIFTY_FIFTY to R.string.expense_mode_5050,
                                ExpenseMode.ZERO_PERCENT to R.string.expense_mode_zero
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = expenseMode == mode,
                                    onClick = { expenseMode = mode },
                                    label = { Text(stringResource(label)) }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (amount != null) {
                            saved = true // Evita registrar dos veces con un doble toque.
                            val original = initial?.dateMillis
                            val sameDay = original != null &&
                                Instant.ofEpochMilli(original).atZone(ZoneId.systemDefault()).toLocalDate() == date
                            onConfirm(amount, note, expenseMode, if (sameDay) original!! else dateToMillis(date))
                        }
                    },
                    enabled = canSave,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 8.dp)
                        .widthIn(min = 160.dp)
                        .height(52.dp)
                ) {
                    Text(stringResource(R.string.action_done).uppercase(), fontWeight = FontWeight.Bold)
                }

                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                    }
                }

                if (showKeypad) {
                    Keypad(
                        onKey = { expression = AmountExpression.press(expression, it) },
                        onEquals = { expression = AmountExpression.resolve(expression) },
                        onBackspace = { expression = expression.dropLast(1) },
                        onClear = { expression = "" },
                        onNext = {
                            expression = AmountExpression.resolve(expression)
                            noteFocus.requestFocus()
                        }
                    )
                }
            }
        }
    }

    if (showCalendar) {
        // El calendario de Material trabaja con fechas a medianoche UTC.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showCalendar = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        epochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    showCalendar = false
                }) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = {
                TextButton(onClick = { showCalendar = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) { DatePicker(state = pickerState) }
    }
}

/** Fecha elegida con la hora actual, para conservar el orden de los movimientos. */
private fun dateToMillis(date: LocalDate): Long =
    date.atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

@Composable
private fun Header(
    sourceName: String,
    targetName: String,
    targetIconName: String,
    targetColorHex: String,
    date: LocalDate,
    today: LocalDate,
    onClose: () -> Unit
) {
    val color = try {
        Color(android.graphics.Color.parseColor(targetColorHex))
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (date == today) {
                stringResource(R.string.expense_today).replaceFirstChar { it.titlecase(Locale.getDefault()) }
            } else {
                date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(64.dp).clip(CircleShape).background(color.copy(alpha = 0.18f))
        ) {
            Icon(iconForName(targetIconName), contentDescription = null, tint = color, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            sourceName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            targetName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun SectionTitle(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun AmountBox(expression: String, active: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (active) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            AmountExpression.display(expression).ifEmpty { "0" },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text("$", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DateSelector(selected: LocalDate, today: LocalDate, onSelected: (LocalDate) -> Unit, onCalendar: () -> Unit) {
    // Si se eligió en el calendario una fecha fuera del rango, se agrega a la lista.
    val days = remember(selected, today) {
        val range = (-DAYS_BEFORE..DAYS_AFTER).map { today.plusDays(it) }
        (range + selected).distinct().sorted()
    }
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        listState.scrollToItem((days.indexOf(selected) - 2).coerceAtLeast(0))
    }
    val formatter = remember { DateTimeFormatter.ofPattern("MMM, EEE", Locale.getDefault()) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onCalendar) {
            Icon(
                Icons.Filled.CalendarMonth,
                contentDescription = stringResource(R.string.expense_pick_date),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            items(days, key = { it.toEpochDay() }) { day ->
                val isSelected = day == selected
                Surface(
                    onClick = { onSelected(day) },
                    shape = MaterialTheme.shapes.medium,
                    color = Color.Transparent,
                    border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(min = 88.dp).padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (day == today) stringResource(R.string.expense_today) else day.format(formatter),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Keypad(
    onKey: (Char) -> Unit,
    onEquals: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onNext: () -> Unit
) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer)) {
            AmountExpression.OPERATORS.forEach { operator ->
                Key(height = 48, onClick = { onKey(operator) }) { KeyLabel(operator.toString()) }
            }
            Key(height = 48, onClick = onEquals) { KeyLabel("=") }
        }
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                listOf("123", "456", "789").forEach { digits ->
                    Row { digits.forEach { digit -> Key(onClick = { onKey(digit) }) { KeyLabel(digit.toString()) } } }
                }
                Row {
                    Key(onClick = { onKey('.') }) { KeyLabel(".") }
                    Key(onClick = { onKey('0') }) { KeyLabel("0") }
                    Key(onClick = onBackspace, onLongClick = onClear) {
                        Icon(
                            Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = stringResource(R.string.action_delete)
                        )
                    }
                }
            }
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier.width(64.dp).height(224.dp).padding(bottom = 4.dp)
            ) {
                FilledIconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.expense_next_field)
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RowScope.Key(
    height: Int = 56,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(1f)
            .height(height.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) { content() }
}

@Composable
private fun KeyLabel(text: String) {
    Text(text, fontSize = 26.sp)
}
