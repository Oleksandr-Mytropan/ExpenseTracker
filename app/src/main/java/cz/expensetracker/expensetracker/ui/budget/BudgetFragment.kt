package cz.expensetracker.expensetracker.ui.budget

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import cz.expensetracker.expensetracker.R
import cz.expensetracker.expensetracker.model.Category
import cz.expensetracker.expensetracker.utils.AppPreferences
import cz.expensetracker.expensetracker.utils.CurrencyFormatter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BudgetFragment : Fragment(R.layout.fragment_budget) {

    private val viewModel: BudgetViewModel by viewModels()
    private var expenseCategories: List<Category> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnPrev = view.findViewById<Button>(R.id.btnPrevMonth)
        val btnNext = view.findViewById<Button>(R.id.btnNextMonth)
        val tvMonth = view.findViewById<TextView>(R.id.tvBudgetMonth)
        val btnAdd = view.findViewById<Button>(R.id.btnAddBudget)
        val container = view.findViewById<LinearLayout>(R.id.budgetListContainer)

        btnPrev.setOnClickListener { viewModel.shiftMonth(-1) }
        btnNext.setOnClickListener { viewModel.shiftMonth(1) }
        btnAdd.setOnClickListener { showAddBudgetDialog() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                expenseCategories = state.expenseCategories
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, state.year)
                    set(Calendar.MONTH, (state.month - 1).coerceIn(0, 11))
                }
                tvMonth.text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)

                container.removeAllViews()
                state.items.forEach { item ->
                    val card = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundResource(R.drawable.bg_card_rounded)
                        setPadding(36, 28, 36, 28)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = 20 }
                    }
                    val spentStr = CurrencyFormatter.format(item.spent, state.currency)
                    val limitStr = CurrencyFormatter.format(item.budget.limit, state.currency)
                    val isOver = item.spent > item.budget.limit
                    val title = TextView(requireContext()).apply {
                        text = "${item.categoryName}: $spentStr / $limitStr"
                        val col = if (isOver) R.color.expense_color else R.color.text_primary
                        setTextColor(ContextCompat.getColor(context, col))
                        textSize = 16f
                    }
                    val progress = ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply {
                        max = 100
                        progress = if (item.budget.limit > 0) {
                            ((item.spent / item.budget.limit) * 100).toInt().coerceIn(0, 100)
                        } else 0
                    }
                    card.addView(title)
                    card.addView(progress)
                    card.setOnLongClickListener {
                        viewModel.deleteBudget(item.budget)
                        true
                    }
                    container.addView(card)
                }
            }
        }
    }

    private fun showAddBudgetDialog() {
        if (expenseCategories.isEmpty()) return
        val ctx = requireContext()
        val activeCurrency = AppPreferences.currencyFlow.value
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val spinner = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, expenseCategories.map { it.name })
        }
        val etLimit = EditText(ctx).apply {
            hint = "Monthly limit (${activeCurrency.symbol})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        layout.addView(spinner)
        layout.addView(etLimit)

        AlertDialog.Builder(ctx)
            .setTitle("New Budget Limit")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val enteredLimit = etLimit.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0
                val cat = expenseCategories.getOrNull(spinner.selectedItemPosition)
                if (cat != null && enteredLimit > 0.0) {
                    val limitInCzk = CurrencyFormatter.toBaseCzk(enteredLimit, activeCurrency)
                    viewModel.saveBudget(cat.id, limitInCzk)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}