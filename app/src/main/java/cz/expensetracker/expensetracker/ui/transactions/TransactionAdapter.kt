package cz.expensetracker.expensetracker.ui.transactions

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import cz.expensetracker.expensetracker.R
import cz.expensetracker.expensetracker.model.Category
import cz.expensetracker.expensetracker.model.Transaction
import cz.expensetracker.expensetracker.utils.CurrencyFormatter
import cz.expensetracker.expensetracker.utils.CurrencyOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionAdapter(
    private val onEditClick: (Transaction) -> Unit,
    private val onDeleteClick: (Transaction) -> Unit
) : RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    private var items: List<Transaction> = emptyList()
    private var categoriesById: Map<Int, Category> = emptyMap()
    private var currency: CurrencyOption = CurrencyOption.CZK
    private val dateFormatter = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

    fun submitData(
        transactions: List<Transaction>,
        categories: List<Category>,
        currencyOption: CurrencyOption
    ) {
        items = transactions
        categoriesById = categories.associateBy { it.id }
        currency = currencyOption
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val tx = items[position]
        val categoryName = categoriesById[tx.categoryId]?.name ?: "Other"
        holder.bind(tx, categoryName)
    }

    override fun getItemCount(): Int = items.size

    inner class TransactionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvTitle: TextView = itemView.findViewById(R.id.tvTxTitle)
        private val tvDetails: TextView = itemView.findViewById(R.id.tvTxDetails)
        private val tvAmount: TextView = itemView.findViewById(R.id.tvTxAmount)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btnDeleteTx)

        fun bind(tx: Transaction, categoryName: String) {
            tvTitle.text = tx.title
            val dateStr = dateFormatter.format(Date(tx.date))
            tvDetails.text = if (tx.note.isNullOrBlank()) {
                "$categoryName • $dateStr"
            } else {
                "$categoryName • $dateStr • ${tx.note}"
            }

            val isIncome = tx.type == "INCOME"
            val signed = if (isIncome) tx.amount else -tx.amount
            tvAmount.text = CurrencyFormatter.format(signed, currency, showPlus = true)
            val colorRes = if (isIncome) R.color.income_color else R.color.expense_color
            tvAmount.setTextColor(ContextCompat.getColor(itemView.context, colorRes))

            itemView.setOnClickListener { onEditClick(tx) }
            btnDelete.setOnClickListener { onDeleteClick(tx) }
        }
    }
}
