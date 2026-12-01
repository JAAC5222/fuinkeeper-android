package com.example.finance.presentation.setup

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.R
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.WalletType
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.sync.SyncManager
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.repository.CategoryRepository
import com.example.finance.domain.repository.WalletRepository
import android.util.Log
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SetupCategorySuggestion(
    val id: String,
    @param:StringRes val nameResId: Int? = null,
    val customName: String? = null,
    val colorHex: String,
    val iconName: String,
    val selected: Boolean
) {
    fun resolvedName(context: Context): String = customName ?: context.getString(nameResId!!)
}

data class SetupWalletSuggestion(
    val id: String,
    @param:StringRes val nameResId: Int? = null,
    val customName: String? = null,
    val type: WalletType,
    val colorHex: String,
    val iconName: String,
    val selected: Boolean
) {
    fun resolvedName(context: Context): String = customName ?: context.getString(nameResId!!)
}

data class SetupUiState(
    val step: Int = 0,
    val isSaving: Boolean = false,
    val incomeSuggestions: List<SetupCategorySuggestion> = emptyList(),
    val expenseSuggestions: List<SetupCategorySuggestion> = emptyList(),
    val walletSuggestions: List<SetupWalletSuggestion> = emptyList()
) {
    val selectedIncomeCount: Int get() = incomeSuggestions.count { it.selected }
    val selectedExpenseCount: Int get() = expenseSuggestions.count { it.selected }
    val selectedWalletCount: Int get() = walletSuggestions.count { it.selected }

    fun canProceedCurrentStep(): Boolean = when (step) {
        0 -> selectedIncomeCount > 0
        1 -> selectedWalletCount > 0
        else -> selectedExpenseCount > 0
    }

    fun canFinish(): Boolean =
        selectedIncomeCount > 0 && selectedWalletCount > 0 && selectedExpenseCount > 0
}

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val categoryRepo: CategoryRepository,
    private val walletRepo: WalletRepository,
    private val appPreferences: AppPreferences,
    private val syncManager: SyncManager,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SetupUiState(
            incomeSuggestions = defaultIncomeSuggestions(),
            expenseSuggestions = defaultExpenseSuggestions(),
            walletSuggestions = defaultWalletSuggestions()
        )
    )
    val uiState: StateFlow<SetupUiState> =
        _uiState.asStateFlow().stateIn(viewModelScope, SharingStarted.Eagerly, _uiState.value)

    private val _uiEvent = Channel<String>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        // Check if the user already has data from a previous installation.
        // If so, skip setup entirely — this handles the case where login saves
        // the JWT and MainActivity navigates here before continueToApp() can run.
        viewModelScope.launch {
            try {
                syncManager.sync()
                val categoryCount = categoryRepo.getCategoryCount()
                Log.d("SetupVM", "Existing category count after sync: $categoryCount")
                if (categoryCount > 0) {
                    appPreferences.setSetupComplete(true)
                }
            } catch (e: Exception) {
                Log.d("SetupVM", "Auto-skip check failed: ${e.message}")
            }
        }
    }

    fun nextStep() {
        val state = _uiState.value
        if (!state.canProceedCurrentStep()) {
            viewModelScope.launch { _uiEvent.send(context.getString(R.string.setup_select_at_least_one)) }
            return
        }
        _uiState.value = state.copy(step = (state.step + 1).coerceAtMost(2))
    }

    fun previousStep() {
        _uiState.value = _uiState.value.copy(step = (_uiState.value.step - 1).coerceAtLeast(0))
    }

    fun toggleIncome(id: String) {
        _uiState.value = _uiState.value.copy(
            incomeSuggestions = _uiState.value.incomeSuggestions.map {
                if (it.id == id) it.copy(selected = !it.selected) else it
            }
        )
    }

    fun toggleExpense(id: String) {
        _uiState.value = _uiState.value.copy(
            expenseSuggestions = _uiState.value.expenseSuggestions.map {
                if (it.id == id) it.copy(selected = !it.selected) else it
            }
        )
    }

    fun toggleWallet(id: String) {
        _uiState.value = _uiState.value.copy(
            walletSuggestions = _uiState.value.walletSuggestions.map {
                if (it.id == id) it.copy(selected = !it.selected) else it
            }
        )
    }

    fun addCustomIncome(name: String, colorHex: String, iconName: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val existing = _uiState.value.incomeSuggestions.any {
            it.resolvedName(context).equals(trimmed, ignoreCase = true)
        }
        if (existing) return
        _uiState.value = _uiState.value.copy(
            incomeSuggestions = _uiState.value.incomeSuggestions + SetupCategorySuggestion(
                id = "income_custom_${trimmed.lowercase()}",
                customName = trimmed,
                colorHex = colorHex,
                iconName = iconName,
                selected = true
            )
        )
    }

    fun addCustomExpense(name: String, colorHex: String, iconName: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val existing = _uiState.value.expenseSuggestions.any {
            it.resolvedName(context).equals(trimmed, ignoreCase = true)
        }
        if (existing) return
        _uiState.value = _uiState.value.copy(
            expenseSuggestions = _uiState.value.expenseSuggestions + SetupCategorySuggestion(
                id = "expense_custom_${trimmed.lowercase()}",
                customName = trimmed,
                colorHex = colorHex,
                iconName = iconName,
                selected = true
            )
        )
    }

    fun addCustomWallet(name: String, type: WalletType, colorHex: String, iconName: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val existing = _uiState.value.walletSuggestions.any {
            it.resolvedName(context).equals(trimmed, ignoreCase = true)
        }
        if (existing) return
        _uiState.value = _uiState.value.copy(
            walletSuggestions = _uiState.value.walletSuggestions + SetupWalletSuggestion(
                id = "wallet_custom_${trimmed.lowercase()}",
                customName = trimmed,
                type = type,
                colorHex = colorHex,
                iconName = iconName,
                selected = true
            )
        )
    }

    fun removeIncome(id: String) {
        _uiState.value = _uiState.value.copy(
            incomeSuggestions = _uiState.value.incomeSuggestions.filter { it.id != id }
        )
    }

    fun removeExpense(id: String) {
        _uiState.value = _uiState.value.copy(
            expenseSuggestions = _uiState.value.expenseSuggestions.filter { it.id != id }
        )
    }

    fun removeWallet(id: String) {
        _uiState.value = _uiState.value.copy(
            walletSuggestions = _uiState.value.walletSuggestions.filter { it.id != id }
        )
    }

    fun updateIncome(id: String, name: String, colorHex: String, iconName: String) {
        _uiState.value = _uiState.value.copy(
            incomeSuggestions = _uiState.value.incomeSuggestions.map {
                if (it.id == id) it.copy(customName = name, colorHex = colorHex, iconName = iconName) else it
            }
        )
    }

    fun updateExpense(id: String, name: String, colorHex: String, iconName: String) {
        _uiState.value = _uiState.value.copy(
            expenseSuggestions = _uiState.value.expenseSuggestions.map {
                if (it.id == id) it.copy(customName = name, colorHex = colorHex, iconName = iconName) else it
            }
        )
    }

    fun updateWallet(id: String, name: String, type: WalletType, colorHex: String, iconName: String) {
        _uiState.value = _uiState.value.copy(
            walletSuggestions = _uiState.value.walletSuggestions.map {
                if (it.id == id) it.copy(customName = name, type = type, colorHex = colorHex, iconName = iconName) else it
            }
        )
    }

    fun completeSetup() = viewModelScope.launch {
        val state = _uiState.value
        if (!state.canFinish()) {
            _uiEvent.send(context.getString(R.string.setup_select_required))
            return@launch
        }

        _uiState.value = state.copy(isSaving = true)

        val existingIncome = categoryRepo.getCategoriesByType(CategoryType.INCOME).first()
            .map { it.name.lowercase() }
            .toSet()
        val existingExpense = categoryRepo.getCategoriesByType(CategoryType.EXPENSE).first()
            .map { it.name.lowercase() }
            .toSet()
        val existingWallets = walletRepo.getAllWallets().first()
            .map { it.name.lowercase() }
            .toSet()

        state.incomeSuggestions.filter { it.selected }.forEach { item ->
            val name = item.resolvedName(context)
            if (!existingIncome.contains(name.lowercase())) {
                categoryRepo.upsertCategory(
                    Category(
                        name = name,
                        type = CategoryType.INCOME,
                        colorHex = item.colorHex,
                        iconName = item.iconName,
                        isDefault = false
                    )
                )
            }
        }

        state.expenseSuggestions.filter { it.selected }.forEach { item ->
            val name = item.resolvedName(context)
            if (!existingExpense.contains(name.lowercase())) {
                categoryRepo.upsertCategory(
                    Category(
                        name = name,
                        type = CategoryType.EXPENSE,
                        colorHex = item.colorHex,
                        iconName = item.iconName,
                        isDefault = false
                    )
                )
            }
        }

        state.walletSuggestions.filter { it.selected }.forEach { item ->
            val name = item.resolvedName(context)
            if (!existingWallets.contains(name.lowercase())) {
                walletRepo.upsertWallet(
                    Wallet(
                        name = name,
                        type = item.type,
                        balance = 0.0,
                        currency = "USD",
                        colorHex = item.colorHex,
                        iconName = item.iconName
                    )
                )
            }
        }

        // Push newly created data to backend so returning logins can detect it
        syncManager.sync()
        _uiState.value = _uiState.value.copy(isSaving = false)
        // Set setupComplete last – this triggers recomposition that replaces SetupScreen
        // with MainNavigation, destroying this ViewModel's scope.
        appPreferences.setSetupComplete(true)
    }

    fun skipSetup() = viewModelScope.launch {
        appPreferences.setSetupComplete(true)
    }

    private fun defaultIncomeSuggestions() = listOf(
        SetupCategorySuggestion("income_salary", R.string.setup_option_income_salary, colorHex = "#4CAF50", iconName = "work", selected = true),
        SetupCategorySuggestion("income_freelance", R.string.setup_option_income_freelance, colorHex = "#8BC34A", iconName = "computer", selected = false),
        SetupCategorySuggestion("income_investment", R.string.setup_option_income_investment, colorHex = "#CDDC39", iconName = "trending_up", selected = false),
        SetupCategorySuggestion("income_business", R.string.setup_option_income_business, colorHex = "#00BCD4", iconName = "attach_money", selected = false)
    )

    private fun defaultExpenseSuggestions() = listOf(
        SetupCategorySuggestion("expense_housing", R.string.setup_option_expense_housing, colorHex = "#9C27B0", iconName = "home", selected = true),
        SetupCategorySuggestion("expense_food", R.string.setup_option_expense_food, colorHex = "#F44336", iconName = "restaurant", selected = true),
        SetupCategorySuggestion("expense_transport", R.string.setup_option_expense_transport, colorHex = "#FF9800", iconName = "directions_car", selected = false),
        SetupCategorySuggestion("expense_health", R.string.setup_option_expense_health, colorHex = "#E91E63", iconName = "favorite", selected = false),
        SetupCategorySuggestion("expense_shopping", R.string.setup_option_expense_shopping, colorHex = "#3F51B5", iconName = "shopping_cart", selected = false),
        SetupCategorySuggestion("expense_entertainment", R.string.setup_option_expense_entertainment, colorHex = "#00BCD4", iconName = "movie", selected = false)
    )

    private fun defaultWalletSuggestions() = listOf(
        SetupWalletSuggestion("wallet_cash", R.string.setup_option_wallet_cash, type = WalletType.CASH, colorHex = "#4CAF50", iconName = "attach_money", selected = true),
        SetupWalletSuggestion("wallet_debit", R.string.setup_option_wallet_debit, type = WalletType.CARD, colorHex = "#3F51B5", iconName = "account_balance", selected = false),
        SetupWalletSuggestion("wallet_credit", R.string.setup_option_wallet_credit, type = WalletType.CREDIT, colorHex = "#673AB7", iconName = "credit_card", selected = false)
    )
}






