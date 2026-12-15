package cz.expensetracker.expensetracker.ui.dashboard

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import cz.expensetracker.expensetracker.R
import cz.expensetracker.expensetracker.utils.CurrencyFormatter
import kotlinx.coroutines.launch

class DashboardFragment : Fragment(R.layout.fragment_dashboard) {

    private val viewModel: DashboardViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val tvBalance = view.findViewById<TextView>(R.id.tvBalance)
        val tvIncome = view.findViewById<TextView>(R.id.tvIncome)
        val tvExpense = view.findViewById<TextView>(R.id.tvExpense)
        val pieChart = view.findViewById<ExpensePieChartView>(R.id.pieChartExpenses)
        val tvPieLegend = view.findViewById<TextView>(R.id.tvPieLegend)
        val progress = view.findViewById<ProgressBar>(R.id.progressExpenseRatio)
        val tvSummary = view.findViewById<TextView>(R.id.tvChartSummary)
        val tvBudgetHealth = view.findViewById<TextView>(R.id.tvBudgetHealth)
        val rgPeriod = view.findViewById<RadioGroup>(R.id.rgPeriod)

        rgPeriod.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.rbWeek -> viewModel.setPeriod(PeriodFilter.WEEK)
                R.id.rbMonth -> viewModel.setPeriod(PeriodFilter.MONTH)
                R.id.rbYear -> viewModel.setPeriod(PeriodFilter.YEAR)
                R.id.rbAll -> viewModel.setPeriod(PeriodFilter.ALL)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                tvBalance.text = CurrencyFormatter.format(state.balance, state.currency)
                tvIncome.text = CurrencyFormatter.format(state.income, state.currency, showPlus = true)
                tvExpense.text = CurrencyFormatter.format(-state.expense, state.currency)

                pieChart.setData(state.pieSlices)
                tvPieLegend.text = if (state.pieSlices.isEmpty()) {
                    "No expenses in selected period"
                } else {
                    state.pieSlices.take(5).joinToString("\n") {
                        "${it.label}: ${CurrencyFormatter.format(it.amount, state.currency)}"
                    }
                }

                val percent = if (state.income > 0) {
                    ((state.expense / state.income) * 100).toInt().coerceIn(0, 100)
                } else if (state.expense > 0) 100 else 0
                progress.progress = percent
                tvSummary.text = "Spent $percent% of income in selected period"

                tvBudgetHealth.text = if (state.budgetSummaryLines.isEmpty()) {
                    "No budgets configured for this month"
                } else {
                    state.budgetSummaryLines.joinToString("\n")
                }
            }
        }
    }
}