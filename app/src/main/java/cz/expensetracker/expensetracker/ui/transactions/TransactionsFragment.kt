package cz.expensetracker.expensetracker.ui.transactions

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Spinner
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import cz.expensetracker.expensetracker.R
import cz.expensetracker.expensetracker.model.Category
import cz.expensetracker.expensetracker.model.Transaction
import cz.expensetracker.expensetracker.utils.AppPreferences
import cz.expensetracker.expensetracker.utils.CurrencyFormatter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TransactionsFragment : Fragment(R.layout.fragment_transactions) {

    private val viewModel: TransactionsViewModel by viewModels()
    private var currentCategories: List<Category> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val recycler = view.findViewById<RecyclerView>(R.id.recyclerTransactions)
        val fab = view.findViewById<FloatingActionButton>(R.id.fabAddTransaction)
        val etSearch = view.findViewById<EditText>(R.id.etSearchTransactions)
        val rgFilter = view.findViewById<RadioGroup>(R.id.rgTxTypeFilter)
        val btnCategories = view.findViewById<Button>(R.id.btnManageCategories)

        val adapter = TransactionAdapter(
            onEditClick = { tx -> showTransactionDialog(tx) },
            onDeleteClick = { tx -> viewModel.deleteTransaction(tx) }
        )
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                viewModel.setSearchQuery(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        rgFilter.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.rbFilterAll -> viewModel.setTypeFilter("ALL")
                R.id.rbFilterIncome -> viewModel.setTypeFilter("INCOME")
                R.id.rbFilterExpense -> viewModel.setTypeFilter("EXPENSE")
            }
        }

        btnCategories.setOnClickListener { showCategoryManagerDialog() }
        fab.setOnClickListener { showTransactionDialog(null) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                currentCategories = state.categories
                adapter.submitData(state.transactions, state.categories, state.currency)
            }
        }
    }

    private fun showTransactionDialog(existing: Transaction?) {
        val ctx = requireContext()
        val activeCurrency = AppPreferences.currencyFlow.value
        var selectedDate = existing?.date ?: System.currentTimeMillis()
        val dateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val etTitle = EditText(ctx).apply {
            hint = "Title"
            setText(existing?.title ?: "")
        }
        val etAmount = EditText(ctx).apply {
            hint = "Amount (${activeCurrency.symbol})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(
                existing?.amount?.let {
                    CurrencyFormatter.formatEditable(it, activeCurrency)
                } ?: ""
            )
        }

        var filteredCats: List<Category> = emptyList()
        val spinnerCategory = Spinner(ctx)
        val spinnerType = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, listOf("EXPENSE", "INCOME"))
            if (existing?.type == "INCOME") setSelection(1)
        }

        fun updateCategorySpinner(selectedType: String) {
            filteredCats = currentCategories.filter { it.type == selectedType }
            spinnerCategory.adapter = ArrayAdapter(
                ctx,
                android.R.layout.simple_spinner_dropdown_item,
                filteredCats.map { it.name }
            )
            val idx = filteredCats.indexOfFirst { it.id == existing?.categoryId }
            if (idx >= 0) spinnerCategory.setSelection(idx)
        }

        spinnerType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                updateCategorySpinner(spinnerType.selectedItem.toString())
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val btnDate = Button(ctx).apply {
            text = "Date: ${dateFmt.format(Date(selectedDate))}"
            setOnClickListener {
                val cal = Calendar.getInstance().apply { timeInMillis = selectedDate }
                DatePickerDialog(
                    ctx,
                    { _, y, m, d ->
                        cal.set(y, m, d)
                        selectedDate = cal.timeInMillis
                        text = "Date: ${dateFmt.format(Date(selectedDate))}"
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        }

        val etNote = EditText(ctx).apply {
            hint = "Note (optional)"
            setText(existing?.note ?: "")
        }

        container.addView(etTitle)
        container.addView(etAmount)
        container.addView(spinnerType)
        container.addView(spinnerCategory)
        container.addView(btnDate)
        container.addView(etNote)

        AlertDialog.Builder(ctx)
            .setTitle(if (existing == null) "Add Transaction" else "Edit Transaction")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val title = etTitle.text.toString().trim()
                val enteredAmount = etAmount.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0
                val type = spinnerType.selectedItem.toString()
                val catId = filteredCats.getOrNull(spinnerCategory.selectedItemPosition)?.id ?: 1
                val note = etNote.text.toString().trim().takeIf { it.isNotEmpty() }
                if (title.isNotEmpty() && enteredAmount > 0.0) {
                    val amountInCzk = CurrencyFormatter.toBaseCzk(enteredAmount, activeCurrency)
                    viewModel.saveTransaction(existing, title, amountInCzk, type, catId, selectedDate, note)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCategoryManagerDialog() {
        val ctx = requireContext()
        val names = currentCategories.map { "${it.name} (${it.type})" }.toTypedArray()
        AlertDialog.Builder(ctx)
            .setTitle("Categories (tap to delete)")
            .setItems(names) { _, which ->
                val target = currentCategories[which]
                if (currentCategories.count { it.type == target.type } > 1) {
                    viewModel.deleteCategory(target)
                }
            }
            .setPositiveButton("+ New Category") { _, _ -> showAddCategoryDialog() }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showAddCategoryDialog() {
        val ctx = requireContext()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val etName = EditText(ctx).apply { hint = "Category name" }
        val spinnerType = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, listOf("EXPENSE", "INCOME"))
        }
        layout.addView(etName)
        layout.addView(spinnerType)

        AlertDialog.Builder(ctx)
            .setTitle("New Category")
            .setView(layout)
            .setPositiveButton("Add") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.addCategory(name, spinnerType.selectedItem.toString())
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}