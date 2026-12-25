package com.example.finance.presentation.bank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.PendingMovementEntity
import com.example.finance.data.repository.BankCaptureRepository
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.repository.CategoryRepository
import com.example.finance.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PendingItem(
    val movement: PendingMovementEntity,
    val suggestedWalletId: Long?,
    val suggestedCategoryId: Long?,
    val possibleDuplicate: Boolean
)

data class PendingUiState(
    val items: List<PendingItem> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList()
)

@HiltViewModel
class PendingMovementsViewModel @Inject constructor(
    private val repository: BankCaptureRepository,
    walletRepository: WalletRepository,
    categoryRepository: CategoryRepository
) : ViewModel() {

    val uiState: StateFlow<PendingUiState> = combine(
        repository.observePending(),
        walletRepository.getAllWallets(),
        categoryRepository.getCategoriesByType(CategoryType.EXPENSE),
        categoryRepository.getCategoriesByType(CategoryType.INCOME)
    ) { pending, wallets, expenseCategories, incomeCategories ->
        PendingUiState(
            items = pending.map {
                PendingItem(
                    movement = it,
                    suggestedWalletId = repository.suggestedWalletId(it)?.takeIf { id -> wallets.any { w -> w.id == id } },
                    suggestedCategoryId = repository.suggestedCategoryId(it),
                    possibleDuplicate = repository.hasSimilarTransaction(it)
                )
            },
            wallets = wallets,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PendingUiState())

    fun confirm(
        movement: PendingMovementEntity,
        walletId: Long,
        categoryId: Long?,
        expenseMode: ExpenseMode,
        note: String
    ) {
        viewModelScope.launch { repository.confirm(movement, walletId, categoryId, expenseMode, note) }
    }

    fun dismiss(movement: PendingMovementEntity) {
        viewModelScope.launch { repository.dismiss(movement) }
    }
}
