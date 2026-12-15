package cz.expensetracker.expensetracker.ui.settings

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import cz.expensetracker.expensetracker.R
import cz.expensetracker.expensetracker.data.database.AppDatabase
import cz.expensetracker.expensetracker.data.repository.TransactionRepository
import cz.expensetracker.expensetracker.model.Budget
import cz.expensetracker.expensetracker.model.Category
import cz.expensetracker.expensetracker.model.Transaction
import cz.expensetracker.expensetracker.utils.AppPreferences
import cz.expensetracker.expensetracker.utils.CurrencyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private lateinit var repository: TransactionRepository

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val categories = repository.getAllCategoriesOnce()
            val transactions = repository.getAllTransactionsOnce()
            val budgets = repository.getAllBudgetsOnce()

            val root = JSONObject().apply {
                put("categories", JSONArray().apply {
                    categories.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("icon", c.icon)
                            put("type", c.type)
                        })
                    }
                })
                put("transactions", JSONArray().apply {
                    transactions.forEach { tx ->
                        put(JSONObject().apply {
                            put("id", tx.id)
                            put("amount", tx.amount)
                            put("title", tx.title)
                            put("type", tx.type)
                            put("categoryId", tx.categoryId)
                            put("date", tx.date)
                            put("note", tx.note ?: "")
                        })
                    }
                })
                put("budgets", JSONArray().apply {
                    budgets.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("categoryId", b.categoryId)
                            put("limit", b.limit)
                            put("month", b.month)
                            put("year", b.year)
                        })
                    }
                })
            }

            requireContext().contentResolver.openOutputStream(uri)?.use {
                it.write(root.toString(2).toByteArray())
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(requireContext(), "Backup exported to JSON", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val raw = requireContext().contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                ?: return@launch
            val root = JSONObject(raw)

            val cats = mutableListOf<Category>()
            val catArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArr.length()) {
                val o = catArr.getJSONObject(i)
                cats.add(Category(o.getInt("id"), o.getString("name"), o.optString("icon", "category"), o.getString("type")))
            }

            val txs = mutableListOf<Transaction>()
            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until txArr.length()) {
                val o = txArr.getJSONObject(i)
                txs.add(
                    Transaction(
                        id = o.optInt("id", 0),
                        amount = o.getDouble("amount"),
                        title = o.getString("title"),
                        type = o.getString("type"),
                        categoryId = o.getInt("categoryId"),
                        date = o.getLong("date"),
                        note = o.optString("note").takeIf { it.isNotBlank() }
                    )
                )
            }

            val buds = mutableListOf<Budget>()
            val budArr = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until budArr.length()) {
                val o = budArr.getJSONObject(i)
                buds.add(Budget(o.optInt("id", 0), o.getInt("categoryId"), o.getDouble("limit"), o.getInt("month"), o.getInt("year")))
            }

            repository.restoreBackup(cats, txs, buds)
            withContext(Dispatchers.Main) {
                Toast.makeText(requireContext(), "Backup restored from JSON", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val ctx = requireContext()
        repository = TransactionRepository(AppDatabase.getInstance(ctx).transactionDao())

        val rgTheme = view.findViewById<RadioGroup>(R.id.rgThemeMode)
        when (AppPreferences.getThemeMode(ctx)) {
            AppCompatDelegate.MODE_NIGHT_NO -> rgTheme.check(R.id.rbThemeLight)
            AppCompatDelegate.MODE_NIGHT_YES -> rgTheme.check(R.id.rbThemeDark)
            else -> rgTheme.check(R.id.rbThemeSystem)
        }
        rgTheme.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.rbThemeLight -> AppCompatDelegate.MODE_NIGHT_NO
                R.id.rbThemeDark -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            AppPreferences.setThemeMode(ctx, mode)
        }

        val spinnerCurrency = view.findViewById<Spinner>(R.id.spinnerCurrency)
        val currencies = CurrencyOption.entries
        spinnerCurrency.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, currencies.map { it.label })
        spinnerCurrency.setSelection(currencies.indexOf(AppPreferences.currencyFlow.value).coerceAtLeast(0))
        spinnerCurrency.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                AppPreferences.setCurrency(ctx, currencies[pos])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        view.findViewById<Button>(R.id.btnExportJson).setOnClickListener {
            exportLauncher.launch("expensetracker_backup.json")
        }
        view.findViewById<Button>(R.id.btnImportJson).setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "*/*"))
        }
        view.findViewById<Button>(R.id.btnClearAllData).setOnClickListener {
            AlertDialog.Builder(ctx)
                .setTitle("Clear all data?")
                .setMessage("This deletes all transactions and budgets while keeping categories.")
                .setPositiveButton("Delete") { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        repository.clearTransactionsAndBudgets()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
}