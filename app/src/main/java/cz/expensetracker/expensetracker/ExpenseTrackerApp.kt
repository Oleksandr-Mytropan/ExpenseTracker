package cz.expensetracker.expensetracker

import android.app.Application
import cz.expensetracker.expensetracker.data.database.AppDatabase
import cz.expensetracker.expensetracker.data.repository.TransactionRepository
import cz.expensetracker.expensetracker.utils.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ExpenseTrackerApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppPreferences.init(this)
        val repository = TransactionRepository(AppDatabase.getInstance(this).transactionDao())
        appScope.launch {
            repository.ensureDefaultCategories()
        }
    }
}
