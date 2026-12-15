package cz.expensetracker.expensetracker

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import cz.expensetracker.expensetracker.ui.budget.BudgetFragment
import cz.expensetracker.expensetracker.ui.dashboard.DashboardFragment
import cz.expensetracker.expensetracker.ui.settings.SettingsFragment
import cz.expensetracker.expensetracker.ui.transactions.TransactionsFragment

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigation)

        if (savedInstanceState == null) {
            openFragment(DashboardFragment())
        }

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_dashboard -> openFragment(DashboardFragment())
                R.id.nav_transactions -> openFragment(TransactionsFragment())
                R.id.nav_budget -> openFragment(BudgetFragment())
                R.id.nav_settings -> openFragment(SettingsFragment())
                else -> return@setOnItemSelectedListener false
            }
            true
        }
    }

    private fun openFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}