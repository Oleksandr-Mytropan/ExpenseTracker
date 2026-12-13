package cz.expensetracker.expensetracker.data.repository

import cz.expensetracker.expensetracker.data.database.TransactionDao
import cz.expensetracker.expensetracker.model.Budget
import cz.expensetracker.expensetracker.model.Category
import cz.expensetracker.expensetracker.model.Transaction
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {

    val allTransactions: Flow<List<Transaction>> = dao.getAllTransactions()
    val allCategories: Flow<List<Category>> = dao.getAllCategories()

    fun getBudgetsForMonth(month: Int, year: Int): Flow<List<Budget>> =
        dao.getBudgetsForMonth(month, year)

    suspend fun ensureDefaultCategories() {
        if (dao.getCategoryCount() == 0) {
            dao.insertCategories(
                listOf(
                    Category(name = "Salary", icon = "work", type = "INCOME"),
                    Category(name = "Freelance", icon = "laptop", type = "INCOME"),
                    Category(name = "Food", icon = "restaurant", type = "EXPENSE"),
                    Category(name = "Transport", icon = "bus", type = "EXPENSE"),
                    Category(name = "Housing", icon = "home", type = "EXPENSE"),
                    Category(name = "Shopping", icon = "bag", type = "EXPENSE")
                )
            )
        }
    }

    suspend fun insertTransaction(transaction: Transaction) = dao.insertTransaction(transaction)
    suspend fun updateTransaction(transaction: Transaction) = dao.updateTransaction(transaction)
    suspend fun deleteTransaction(transaction: Transaction) = dao.deleteTransaction(transaction)
    suspend fun getAllTransactionsOnce(): List<Transaction> = dao.getAllTransactionsOnce()

    suspend fun insertCategory(category: Category) = dao.insertCategory(category)
    suspend fun getAllCategoriesOnce(): List<Category> = dao.getAllCategoriesOnce()

    suspend fun deleteCategorySafely(category: Category) {
        val all = dao.getAllCategoriesOnce()
        val fallback = all.firstOrNull { it.id != category.id && it.type == category.type }
            ?: all.firstOrNull { it.id != category.id }
        if (fallback != null) {
            dao.reassignCategory(category.id, fallback.id)
        }
        dao.deleteBudgetsForCategory(category.id)
        dao.deleteCategory(category)
    }

    suspend fun insertBudget(budget: Budget) = dao.insertBudget(budget)
    suspend fun deleteBudget(budget: Budget) = dao.deleteBudget(budget)
    suspend fun getAllBudgetsOnce(): List<Budget> = dao.getAllBudgetsOnce()

    suspend fun restoreBackup(
        categories: List<Category>,
        transactions: List<Transaction>,
        budgets: List<Budget>
    ) {
        dao.deleteAllTransactions()
        dao.deleteAllBudgets()
        dao.deleteAllCategories()
        if (categories.isNotEmpty()) dao.insertCategories(categories) else ensureDefaultCategories()
        if (transactions.isNotEmpty()) dao.insertTransactions(transactions)
        if (budgets.isNotEmpty()) dao.insertBudgets(budgets)
    }

    suspend fun clearTransactionsAndBudgets() {
        dao.deleteAllTransactions()
        dao.deleteAllBudgets()
    }
}
