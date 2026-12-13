package cz.expensetracker.expensetracker.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val amount: Double,
    val title: String,
    val type: String, // "INCOME" nebo "EXPENSE"
    val categoryId: Int,
    val date: Long,
    val note: String? = null
)
