package cz.expensetracker.expensetracker.ui.transactions

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.expensetracker.expensetracker.data.database.AppDatabase
import cz.expensetracker.expensetracker.data.repository.TransactionRepository
import cz.expensetracker.expensetracker.model.Category
import cz.expensetracker.expensetracker.model.Transaction
import cz.expensetracker.expensetracker.utils.AppPreferences
import cz.expensetracker.expensetracker.utils.CurrencyOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionsUiState(
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val currency: CurrencyOption = CurrencyOption.CZK
)

class TransactionsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TransactionRepository(
        AppDatabase.getInstance(application).transactionDao()
    )

    private val searchQuery = MutableStateFlow("")
    private val typeFilter = MutableStateFlow("ALL")

    val uiState: StateFlow<TransactionsUiState> = combine(
        repository.allTransactions,
        repository.allCategories,
        AppPreferences.currencyFlow,
        searchQuery,
        typeFilter
    ) { txList, cats, currency, query, filter ->
        val filtered = txList.filter { tx ->
            val matchType = filter == "ALL" || tx.type == filter
            val matchQuery = query.isBlank() ||
                    tx.title.contains(query, ignoreCase = true) ||
                    (tx.note?.contains(query, ignoreCase = true) == true)
            matchType && matchQuery
        }
        TransactionsUiState(transactions = filtered, categories = cats, currency = currency)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionsUiState())

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setTypeFilter(type: String) {
        typeFilter.value = type
    }

    fun saveTransaction(
        existing: Transaction?,
        title: String,
        amount: Double,
        type: String,
        categoryId: Int,
        dateMillis: Long,
        note: String?
    ) {
        viewModelScope.launch {
            if (existing == null) {
                repository.insertTransaction(
                    Transaction(
                        amount = amount,
                        title = title,
                        type = type,
                        categoryId = categoryId,
                        date = dateMillis,
                        note = note
                    )
                )
            } else {
                repository.updateTransaction(
                    existing.copy(
                        amount = amount,
                        title = title,
                        type = type,
                        categoryId = categoryId,
                        date = dateMillis,
                        note = note
                    )
                )
            }
        }
    }

    fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch { repository.deleteTransaction(transaction) }
    }

    fun addCategory(name: String, type: String) {
        viewModelScope.launch {
            repository.insertCategory(Category(name = name.trim(), icon = "category", type = type))
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch { repository.deleteCategorySafely(category) }
    }
}
