package cz.expensetracker.expensetracker.ui.dashboard

import android.app.Application
import android.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.expensetracker.expensetracker.data.database.AppDatabase
import cz.expensetracker.expensetracker.data.repository.TransactionRepository
import cz.expensetracker.expensetracker.utils.AppPreferences
import cz.expensetracker.expensetracker.utils.CurrencyOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

enum class PeriodFilter { WEEK, MONTH, YEAR, ALL }

data class DashboardUiState(
    val balance: Double = 0.0,
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val period: PeriodFilter = PeriodFilter.MONTH,
    val currency: CurrencyOption = CurrencyOption.CZK,
    val pieSlices: List<PieSlice> = emptyList(),
    val budgetSummaryLines: List<String> = emptyList()
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = TransactionRepository(
        AppDatabase.getInstance(application).transactionDao()
    )
    private val selectedPeriod = MutableStateFlow(PeriodFilter.MONTH)
    private val palette = listOf(
        Color.parseColor("#0F766E"),
        Color.parseColor("#D97706"),
        Color.parseColor("#2563EB"),
        Color.parseColor("#E11D48"),
        Color.parseColor("#7C3AED"),
        Color.parseColor("#0891B2")
    )

    private val cal = Calendar.getInstance()
    private val curMonth = cal.get(Calendar.MONTH) + 1
    private val curYear = cal.get(Calendar.YEAR)

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.allTransactions,
        repository.allCategories,
        repository.getBudgetsForMonth(curMonth, curYear),
        selectedPeriod,
        AppPreferences.currencyFlow
    ) { transactions, categories, budgets, period, currency ->
        val totalBalance = transactions.sumOf {
            if (it.type == "INCOME") it.amount else -it.amount
        }
        val startTime = getStartTimeForPeriod(period)
        val filtered = if (startTime == 0L) transactions else transactions.filter { it.date >= startTime }
        val periodIncome = filtered.filter { it.type == "INCOME" }.sumOf { it.amount }
        val periodExpenses = filtered.filter { it.type == "EXPENSE" }
        val periodExpenseTotal = periodExpenses.sumOf { it.amount }

        val catMap = categories.associateBy { it.id }
        val slices = periodExpenses
            .groupBy { it.categoryId }
            .entries
            .mapIndexed { idx, (catId, list) ->
                PieSlice(
                    label = catMap[catId]?.name ?: "Other",
                    amount = list.sumOf { it.amount },
                    color = palette[idx % palette.size]
                )
            }
            .sortedByDescending { it.amount }

        val budgetLines = budgets.map { b ->
            val spent = transactions.filter { tx ->
                if (tx.type != "EXPENSE" || tx.categoryId != b.categoryId) return@filter false
                val c = Calendar.getInstance().apply { timeInMillis = tx.date }
                (c.get(Calendar.MONTH) + 1) == curMonth && c.get(Calendar.YEAR) == curYear
            }.sumOf { it.amount }
            val pct = if (b.limit > 0) ((spent / b.limit) * 100).toInt() else 0
            val name = catMap[b.categoryId]?.name ?: "Category"
            "$name: $pct% used"
        }

        DashboardUiState(
            balance = totalBalance,
            income = periodIncome,
            expense = periodExpenseTotal,
            period = period,
            currency = currency,
            pieSlices = slices,
            budgetSummaryLines = budgetLines
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun setPeriod(period: PeriodFilter) {
        selectedPeriod.value = period
    }

    private fun getStartTimeForPeriod(period: PeriodFilter): Long {
        if (period == PeriodFilter.ALL) return 0L
        val cal = Calendar.getInstance()
        when (period) {
            PeriodFilter.WEEK -> cal.add(Calendar.DAY_OF_YEAR, -7)
            PeriodFilter.MONTH -> cal.set(Calendar.DAY_OF_MONTH, 1)
            PeriodFilter.YEAR -> cal.set(Calendar.DAY_OF_YEAR, 1)
            PeriodFilter.ALL -> Unit
        }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        return cal.timeInMillis
    }
}