package cz.expensetracker.expensetracker.ui.budget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.expensetracker.expensetracker.data.database.AppDatabase
import cz.expensetracker.expensetracker.data.repository.TransactionRepository
import cz.expensetracker.expensetracker.model.Budget
import cz.expensetracker.expensetracker.model.Category
import cz.expensetracker.expensetracker.utils.AppPreferences
import cz.expensetracker.expensetracker.utils.CurrencyOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class BudgetDisplayItem(
    val budget: Budget,
    val categoryName: String,
    val spent: Double
)

data class BudgetUiState(
    val month: Int = 1,
    val year: Int = 2026,
    val items: List<BudgetDisplayItem> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val currency: CurrencyOption = CurrencyOption.CZK
)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TransactionRepository(
        AppDatabase.getInstance(application).transactionDao()
    )

    private val currentCal = Calendar.getInstance()
    private val selectedMonthYear = MutableStateFlow(
        (currentCal.get(Calendar.MONTH) + 1) to currentCal.get(Calendar.YEAR)
    )

    private val monthBudgetsFlow = selectedMonthYear.flatMapLatest { (m, y) ->
        repository.getBudgetsForMonth(m, y)
    }

    val uiState: StateFlow<BudgetUiState> = combine(
        selectedMonthYear,
        monthBudgetsFlow,
        repository.allTransactions,
        repository.allCategories,
        AppPreferences.currencyFlow
    ) { (month, year), budgets, transactions, cats, currency ->
        val catMap = cats.associateBy { it.id }
        val items = budgets.map { budget ->
            val spent = transactions.filter { tx ->
                if (tx.type != "EXPENSE" || tx.categoryId != budget.categoryId) return@filter false
                val cal = Calendar.getInstance().apply { timeInMillis = tx.date }
                (cal.get(Calendar.MONTH) + 1) == month && cal.get(Calendar.YEAR) == year
            }.sumOf { it.amount }

            BudgetDisplayItem(
                budget = budget,
                categoryName = catMap[budget.categoryId]?.name ?: "Category",
                spent = spent
            )
        }
        BudgetUiState(
            month = month,
            year = year,
            items = items,
            expenseCategories = cats.filter { it.type == "EXPENSE" },
            currency = currency
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetUiState())

    fun shiftMonth(delta: Int) {
        val (m, y) = selectedMonthYear.value
        val total = (y * 12 + (m - 1)) + delta
        selectedMonthYear.value = ((total % 12) + 1) to (total / 12)
    }

    fun saveBudget(categoryId: Int, limit: Double) {
        val (month, year) = selectedMonthYear.value
        viewModelScope.launch {
            repository.insertBudget(
                Budget(categoryId = categoryId, limit = limit, month = month, year = year)
            )
        }
    }

    fun deleteBudget(budget: Budget) {
        viewModelScope.launch { repository.deleteBudget(budget) }
    }
}
