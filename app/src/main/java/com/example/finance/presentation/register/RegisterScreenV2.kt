package com.example.finance.presentation.register

import com.example.finance.presentation.components.TranslatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.data.local.entity.WalletType
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.Wallet
import com.example.finance.presentation.components.AnimatedAmountText
import com.example.finance.presentation.components.bouncyClickable
import com.example.finance.presentation.components.walletBalanceText
import com.example.finance.presentation.home.HomeViewModel
import com.example.finance.presentation.theme.FinTheme
import com.example.finance.presentation.theme.MoneyMedium
import com.example.finance.util.categoryIncomeIcons
import com.example.finance.util.formatCompact
import com.example.finance.util.formatMoney
import com.example.finance.util.iconForName
import com.example.finance.util.categoryColors
import com.example.finance.util.categoryExpenseIcons
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

private data class PendingDropV2(
    val sourceType: String,
    val sourceId: Long,
    val sourceName: String,
    val targetId: Long,
    val targetName: String
)

@Composable
fun RegisterScreenV2(
    onCategoryLongPress: (Long) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var isDragging by remember { mutableStateOf(false) }
    var dragSource by remember { mutableStateOf<Pair<String, String>?>(null) } // type, icon
    var dragSourceData by remember { mutableStateOf<Triple<Long, String, String>?>(null) } // id, name, colorHex
    var dragPosition by remember { mutableStateOf(Offset.Zero) }

    val walletBounds = remember { mutableStateMapOf<Long, Rect>() }
    val expenseBounds = remember { mutableStateMapOf<Long, Rect>() }

    var hoveredWalletId by remember { mutableStateOf<Long?>(null) }
    var hoveredExpenseId by remember { mutableStateOf<Long?>(null) }

    var showAddIncomeDialog by remember { mutableStateOf(false) }
    var newIncomeName by remember { mutableStateOf("") }

    var editingIncomeId by remember { mutableStateOf<Long?>(null) }
    var editingWalletId by remember { mutableStateOf<Long?>(null) }

    var showAddWalletDialog by remember { mutableStateOf(false) }
    var newWalletName by remember { mutableStateOf("") }
    var newWalletBalance by remember { mutableStateOf("") }
    var newWalletIsCredit by remember { mutableStateOf(false) }

    var showAddExpenseCategoryDialog by remember { mutableStateOf(false) }
    var newExpenseName by remember { mutableStateOf("") }
    var newExpenseBudget by remember { mutableStateOf("") }
    var newExpenseIcon by remember { mutableStateOf(categoryExpenseIcons.first()) }
    var newExpenseColor by remember { mutableStateOf(categoryColors.first()) }

    var pendingDrop by remember { mutableStateOf<PendingDropV2?>(null) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { snackbarHostState.showSnackbar(it) }
    }

    fun updateHover(position: Offset) {
        hoveredWalletId = null
        hoveredExpenseId = null
        if (dragSource?.first == "INCOME") {
            walletBounds.forEach { (id, bounds) ->
                if (bounds.contains(position)) hoveredWalletId = id
            }
        } else if (dragSource?.first == "WALLET") {
            walletBounds.forEach { (id, bounds) ->
                if (id != dragSourceData?.first && bounds.contains(position)) hoveredWalletId = id
            }
            expenseBounds.forEach { (id, bounds) ->
                if (bounds.contains(position)) hoveredExpenseId = id
            }
        }
    }

    fun onItemDragStart(type: String, id: Long, name: String, icon: String, colorHex: String, center: Offset) {
        dragSource = Pair(type, icon)
        dragSourceData = Triple(id, name, colorHex)
        dragPosition = center
        isDragging = true
    }

    fun onItemDragDelta(delta: Offset) {
        dragPosition += delta
        updateHover(dragPosition)
    }

    fun onItemDragEnd() {
        val source = dragSourceData
        if (source != null && dragSource?.first == "INCOME") {
            val targetWalletId = hoveredWalletId
            if (targetWalletId != null) {
                val wallet = state.wallets.find { it.id == targetWalletId }
                if (wallet != null) {
                    pendingDrop = PendingDropV2(
                        sourceType = "INCOME",
                        sourceId = source.first,
                        sourceName = source.second,
                        targetId = wallet.id,
                        targetName = wallet.name
                    )
                }
            }
        } else if (source != null && dragSource?.first == "WALLET") {
            val targetExpenseId = hoveredExpenseId
            val targetWallet = state.wallets.find { it.id == hoveredWalletId }
            if (targetWallet != null) {
                pendingDrop = PendingDropV2(
                    sourceType = "TRANSFER",
                    sourceId = source.first,
                    sourceName = source.second,
                    targetId = targetWallet.id,
                    targetName = targetWallet.name
                )
            } else if (targetExpenseId != null) {
                val category = state.expenseCategories.find { it.id == targetExpenseId }
                if (category != null) {
                    pendingDrop = PendingDropV2(
                        sourceType = "WALLET",
                        sourceId = source.first,
                        sourceName = source.second,
                        targetId = category.id,
                        targetName = category.name
                    )
                }
            }
        }

        isDragging = false
        dragSource = null
        dragSourceData = null
        hoveredWalletId = null
        hoveredExpenseId = null
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                userScrollEnabled = !isDragging
            ) {
                // Top App Bar
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.home_total_balance),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            )
                            AnimatedAmountText(
                                amount = state.totalBalance,
                                style = MoneyMedium.copy(fontSize = 28.sp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Income Sources
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.home_section_income),
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        TranslatedContent(state.incomeCategories.map { it.name }) { incomeNames ->
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    count = state.incomeCategories.size + 1,
                                    key = { index -> state.incomeCategories.getOrNull(index)?.id ?: -1L }
                                ) { index ->
                                    if (index < state.incomeCategories.size) {
                                        val cat = state.incomeCategories[index]
                                        DraggableCircleItemV2(
                                            name = cat.name,
                                            displayName = incomeNames[index],
                                            iconName = cat.iconName,
                                            colorHex = cat.colorHex,
                                            received = state.receivedByCategory[cat.id] ?: 0.0,
                                            onClick = { editingIncomeId = cat.id },
                                            onDragStart = { center ->
                                                onItemDragStart(
                                                    "INCOME",
                                                    cat.id,
                                                    cat.name,
                                                    cat.iconName,
                                                    cat.colorHex,
                                                    center
                                                )
                                            },
                                            onDragDelta = ::onItemDragDelta,
                                            onDragEnd = ::onItemDragEnd
                                        )
                                    } else {
                                        AddCircleButtonV2(onClick = { showAddIncomeDialog = true })
                                    }
                                }
                            }
                        }
                    }
                }

                // Wallets
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.register_wallets_banks),
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val walletCountWithAdd = state.wallets.size + 1
                            (0 until walletCountWithAdd).toList().chunked(2).forEach { rowIndices ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowIndices.forEach { index ->
                                        if (index < state.wallets.size) {
                                            val wallet = state.wallets[index]
                                            key(wallet.id) {
                                                DisposableEffect(Unit) { onDispose { walletBounds.remove(wallet.id) } }
                                                WalletCardV2(
                                                    wallet = wallet,
                                                    onClick = { editingWalletId = wallet.id },
                                                    isHovered = hoveredWalletId == wallet.id,
                                                    onBoundsChanged = { walletBounds[wallet.id] = it },
                                                    onDragStart = { center ->
                                                        onItemDragStart(
                                                            "WALLET",
                                                            wallet.id,
                                                            wallet.name,
                                                            wallet.iconName,
                                                            wallet.colorHex,
                                                            center
                                                        )
                                                    },
                                                    onDragDelta = ::onItemDragDelta,
                                                    onDragEnd = ::onItemDragEnd,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        } else {
                                            AddWalletButtonV2(
                                                onClick = { showAddWalletDialog = true },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    repeat(2 - rowIndices.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Expenses
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.register_spending_categories),
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        TranslatedContent(state.expenseCategories.map { it.name }) { expenseNames ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val expenseCountWithAdd = state.expenseCategories.size + 1
                                (0 until expenseCountWithAdd).toList().chunked(4).forEach { rowIndices ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowIndices.forEach { index ->
                                            if (index < state.expenseCategories.size) {
                                                val cat = state.expenseCategories[index]
                                                ExpenseCircleV2(
                                                    category = cat,
                                                    displayName = expenseNames[index],
                                                    spent = state.spentByCategory[cat.id] ?: 0.0,
                                                    isHovered = hoveredExpenseId == cat.id,
                                                    onBoundsChanged = { expenseBounds[cat.id] = it },
                                                    onLongPress = { onCategoryLongPress(cat.id) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    AddCircleButtonV2(onClick = { showAddExpenseCategoryDialog = true })
                                                }
                                            }
                                        }
                                        repeat(4 - rowIndices.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(32.dp)) }
            }

            // Drag overlay
            if (isDragging && dragSource != null) {
                DragOverlayV2(
                    iconName = dragSource!!.second,
                    colorHex = dragSourceData?.third ?: "#006E1C",
                    offset = dragPosition
                )
            }

            if (showAddExpenseCategoryDialog) {
                AlertDialog(
                    onDismissRequest = { showAddExpenseCategoryDialog = false },
                    shape = MaterialTheme.shapes.extraLarge,
                    title = { Text(stringResource(R.string.register_add_expense_category)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = newExpenseName,
                                onValueChange = { newExpenseName = it },
                                label = { Text(stringResource(R.string.register_category_name)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newExpenseBudget,
                                onValueChange = { newExpenseBudget = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text(stringResource(R.string.categories_monthly_budget)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(stringResource(R.string.label_icon), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(categoryExpenseIcons) { icon ->
                                    val selected = newExpenseIcon == icon
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            .bouncyClickable(scaleDown = 0.85f) { newExpenseIcon = icon },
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
                            Text(stringResource(R.string.label_color), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(categoryColors) { hex ->
                                    val selected = newExpenseColor == hex
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(
                                                try {
                                                    Color(android.graphics.Color.parseColor(hex))
                                                } catch (_: Exception) {
                                                    MaterialTheme.colorScheme.primary
                                                }
                                            )
                                            .bouncyClickable(scaleDown = 0.85f) { newExpenseColor = hex },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val name = newExpenseName.trim()
                                if (name.isNotEmpty()) {
                                    viewModel.createOutcome(
                                        name = name,
                                        colorHex = newExpenseColor,
                                        iconName = newExpenseIcon,
                                        budgetLimit = newExpenseBudget.toDoubleOrNull() ?: 0.0
                                    )
                                    newExpenseName = ""
                                    newExpenseBudget = ""
                                    newExpenseIcon = categoryExpenseIcons.first()
                                    newExpenseColor = categoryColors.first()
                                    showAddExpenseCategoryDialog = false
                                }
                            },
                            enabled = newExpenseName.isNotBlank()
                        ) { Text(stringResource(R.string.action_save)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddExpenseCategoryDialog = false }) { Text(stringResource(R.string.action_cancel)) }
                    }
                )
            }

            if (showAddIncomeDialog) {
                AlertDialog(
                    onDismissRequest = { showAddIncomeDialog = false },
                    shape = MaterialTheme.shapes.extraLarge,
                    title = { Text(stringResource(R.string.register_add_income_source)) },
                    text = {
                        OutlinedTextField(
                            value = newIncomeName,
                            onValueChange = { newIncomeName = it },
                            label = { Text(stringResource(R.string.register_income_source_name)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val name = newIncomeName.trim()
                                if (name.isNotEmpty()) {
                                    viewModel.createIncomeSource(
                                        name = name,
                                        colorHex = categoryColors[7],
                                        iconName = categoryIncomeIcons.first(),
                                        budgetLimit = 0.0
                                    )
                                    newIncomeName = ""
                                    showAddIncomeDialog = false
                                }
                            },
                            enabled = newIncomeName.isNotBlank()
                        ) { Text(stringResource(R.string.action_save)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddIncomeDialog = false }) { Text(stringResource(R.string.action_cancel)) }
                    }
                )
            }

            if (showAddWalletDialog) {
                AlertDialog(
                    onDismissRequest = { showAddWalletDialog = false },
                    shape = MaterialTheme.shapes.extraLarge,
                    title = { Text(stringResource(R.string.register_add_wallet_bank)) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = newWalletName,
                                onValueChange = { newWalletName = it },
                                label = { Text(stringResource(R.string.wallets_wallet_name)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newWalletBalance,
                                onValueChange = { newWalletBalance = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = {
                                    Text(
                                        stringResource(
                                            if (newWalletIsCredit) R.string.wallets_current_debt
                                            else R.string.wallets_initial_balance
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            CreditCardSwitch(checked = newWalletIsCredit, onCheckedChange = { newWalletIsCredit = it })
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val name = newWalletName.trim()
                                if (name.isNotEmpty()) {
                                    viewModel.createWallet(
                                        name = name,
                                        type = if (newWalletIsCredit) WalletType.CREDIT else WalletType.CASH,
                                        balance = newWalletBalance.toDoubleOrNull() ?: 0.0,
                                        currency = "USD",
                                        colorHex = categoryColors[7],
                                        iconName = if (newWalletIsCredit) "credit_card" else "account_balance_wallet"
                                    )
                                    newWalletName = ""
                                    newWalletBalance = ""
                                    newWalletIsCredit = false
                                    showAddWalletDialog = false
                                }
                            },
                            enabled = newWalletName.isNotBlank()
                        ) { Text(stringResource(R.string.action_save)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddWalletDialog = false }) { Text(stringResource(R.string.action_cancel)) }
                    }
                )
            }

            state.incomeCategories.find { it.id == editingIncomeId }?.let { source ->
                EditIncomeSourceDialog(
                    source = source,
                    onDismiss = { editingIncomeId = null },
                    onSave = { updated ->
                        viewModel.updateCategory(
                            id = updated.id,
                            name = updated.name,
                            type = updated.type,
                            colorHex = updated.colorHex,
                            iconName = updated.iconName,
                            budgetLimit = updated.budgetLimit
                        )
                        editingIncomeId = null
                    },
                    onDelete = {
                        viewModel.deleteCategory(source)
                        editingIncomeId = null
                    }
                )
            }

            state.wallets.find { it.id == editingWalletId }?.let { wallet ->
                EditWalletDialog(
                    wallet = wallet,
                    onDismiss = { editingWalletId = null },
                    onSave = { updated ->
                        viewModel.updateWallet(updated)
                        editingWalletId = null
                    },
                    onDelete = {
                        viewModel.deleteWallet(wallet)
                        editingWalletId = null
                    }
                )
            }

            pendingDrop?.let { drop ->
                if (drop.sourceType == "TRANSFER") {
                    val source = state.wallets.find { it.id == drop.sourceId }
                    val target = state.wallets.find { it.id == drop.targetId }
                    if (source != null && target != null) {
                        MovementEntryScreen(
                            wallet = source,
                            targetName = target.name,
                            targetIconName = target.iconName,
                            targetColorHex = target.colorHex,
                            showExpenseMode = false,
                            onDismiss = { pendingDrop = null },
                            onConfirm = { amount, note, _, date ->
                                viewModel.addTransfer(source.id, target.id, amount, note, date)
                                pendingDrop = null
                            }
                        )
                    }
                } else if (drop.sourceType == "INCOME") {
                    TransactionDropDialogV2(
                        drop = drop,
                        onDismiss = { pendingDrop = null },
                        onConfirm = { amount, note ->
                            viewModel.addIncomeTransaction(
                                walletId = drop.targetId,
                                categoryId = drop.sourceId,
                                amount = amount,
                                note = note
                            )
                            pendingDrop = null
                        }
                    )
                } else {
                    val wallet = state.wallets.find { it.id == drop.sourceId }
                    val category = state.expenseCategories.find { it.id == drop.targetId }
                    if (wallet != null && category != null) {
                        MovementEntryScreen(
                            wallet = wallet,
                            targetName = category.name,
                            targetIconName = category.iconName,
                            targetColorHex = category.colorHex,
                            showExpenseMode = true,
                            onDismiss = { pendingDrop = null },
                            onConfirm = { amount, note, expenseMode, date ->
                                viewModel.addExpenseTransaction(
                                    walletId = wallet.id,
                                    categoryId = category.id,
                                    amount = amount,
                                    note = note,
                                    expenseMode = expenseMode,
                                    date = date
                                )
                                pendingDrop = null
                            }
                        )
                    }
                }
            }

        }
    }
}

@Composable
private fun TransactionDropDialogV2(
    drop: PendingDropV2,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, note: String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.register_transaction_title, drop.sourceName, drop.targetName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.home_add_income_to_wallet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(stringResource(R.string.label_amount)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.label_note_optional)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount.toDoubleOrNull() ?: 0.0, note) },
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun DraggableCircleItemV2(
    name: String,
    displayName: String,
    iconName: String,
    colorHex: String,
    received: Double,
    onClick: () -> Unit,
    onDragStart: (center: Offset) -> Unit,
    onDragDelta: (delta: Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    val bgColor = try {
        Color(android.graphics.Color.parseColor(colorHex))
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }
    var itemBounds by remember { mutableStateOf(Rect.Zero) }
    // pointerInput(Unit) no se reinicia: sin esto usaría los datos anteriores a una edición.
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(bgColor.copy(alpha = 0.15f))
                .onGloballyPositioned { itemBounds = it.boundsInRoot() }
                .pointerInput(Unit) { detectTapGestures(onTap = { currentOnClick() }) }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { touchOffset -> currentOnDragStart(itemBounds.topLeft + touchOffset) },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            currentOnDragDelta(dragAmount)
                        },
                        onDragEnd = { currentOnDragEnd() },
                        onDragCancel = { currentOnDragEnd() }
                    )
                }
        ) {
            Icon(
                iconForName(iconName),
                contentDescription = name,
                tint = bgColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            displayName,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            formatCompact(received),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            ),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun WalletCardV2(
    wallet: Wallet,
    isHovered: Boolean,
    onClick: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    onDragStart: (center: Offset) -> Unit,
    onDragDelta: (delta: Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = try {
        Color(android.graphics.Color.parseColor(wallet.colorHex))
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }
    var itemBounds by remember { mutableStateOf(Rect.Zero) }
    // pointerInput(Unit) no se reinicia: sin esto usaría los datos anteriores a una edición.
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val hoverScale by animateFloatAsState(
        targetValue = if (isHovered) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "walletHoverScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isHovered) bgColor.copy(alpha = 0.32f) else bgColor.copy(alpha = 0.10f),
        label = "walletHoverColor"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(hoverScale)
            .onGloballyPositioned { itemBounds = it.boundsInRoot(); onBoundsChanged(itemBounds) }
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnClick() }) }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { touchOffset -> currentOnDragStart(itemBounds.topLeft + touchOffset) },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentOnDragDelta(dragAmount)
                    },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() }
                )
            },
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    iconForName(wallet.iconName),
                    contentDescription = wallet.name,
                    tint = bgColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    wallet.name,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                )
                Text(
                    walletBalanceText(wallet),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun ExpenseCircleV2(
    category: Category,
    displayName: String,
    spent: Double,
    isHovered: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseColor = try {
        Color(android.graphics.Color.parseColor(category.colorHex))
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }
    val budget = category.budgetLimit
    val hasBudget = budget > 0.0
    val isOverBudget = hasBudget && spent > budget
    val progress = if (hasBudget) (spent / budget).toFloat().coerceAtMost(1f) else 0f
    val activeColor = if (isOverBudget) FinTheme.colors.expense else baseColor
    val scale by animateFloatAsState(
        targetValue = if (isHovered) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "expenseHoverScale"
    )
    val circleColor by animateColorAsState(
        targetValue = if (isHovered) activeColor.copy(alpha = 0.32f) else activeColor.copy(alpha = 0.15f),
        label = "expenseHoverColor"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
            .pointerInput(category.id) {
                detectTapGestures(onLongPress = { onLongPress() })
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .scale(scale)
        ) {
            if (hasBudget) {
                CircularProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier.fillMaxSize(),
                    color = activeColor.copy(alpha = 0.15f),
                    strokeWidth = 2.dp,
                    trackColor = Color.Transparent
                )
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    color = activeColor,
                    strokeWidth = 2.dp,
                    trackColor = Color.Transparent
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (hasBudget) 44.dp else 56.dp)
                    .clip(CircleShape)
                    .background(circleColor)
            ) {
                Icon(
                    iconForName(category.iconName),
                    contentDescription = category.name,
                    tint = activeColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            displayName,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (spent > 0.0 || hasBudget) {
            Text(
                text = if (hasBudget) "${formatCompact(spent)}/${formatCompact(budget)}" else formatCompact(spent),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    color = if (isOverBudget) FinTheme.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DragOverlayV2(iconName: String, colorHex: String, offset: Offset) {
    val bgColor = try {
        Color(android.graphics.Color.parseColor(colorHex))
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }
    val density = LocalDensity.current
    val liftY = with(density) { 50.dp.toPx() }
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val overlayScale by animateFloatAsState(
        targetValue = if (appeared) 1.1f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "overlayScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    (offset.x - with(density) { 28.dp.toPx() }).roundToInt(),
                    (offset.y - with(density) { 28.dp.toPx() } - liftY).roundToInt()
                )
            }
            .scale(overlayScale)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .size(56.dp)
            .clip(CircleShape)
            .background(bgColor.copy(alpha = 0.9f))
    ) {
        Icon(
            iconForName(iconName),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.95f),
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun AddCircleButtonV2(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .bouncyClickable(scaleDown = 0.9f, onClick = onClick)
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            stringResource(R.string.action_add),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AddWalletButtonV2(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                stringResource(R.string.register_add_wallet_bank),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            )
        }
    }
}
