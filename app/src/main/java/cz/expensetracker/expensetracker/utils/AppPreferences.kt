package cz.expensetracker.expensetracker.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val label: String,
    val symbolAfter: Boolean
) {
    CZK("CZK", "Kč", "Czech Koruna (Kč)", true),
    UAH("UAH", "₴", "Ukrainian Hryvnia (₴)", true),
    EUR("EUR", "€", "Euro (€)", false),
    USD("USD", "$", "US Dollar ($)", false)
}

object AppPreferences {
    private const val PREFS_NAME = "expense_tracker_prefs"
    private const val KEY_CURRENCY = "currency"
    private const val KEY_THEME_MODE = "theme_mode"

    private val _currencyFlow = MutableStateFlow(CurrencyOption.CZK)
    val currencyFlow: StateFlow<CurrencyOption> = _currencyFlow.asStateFlow()

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedCode = prefs.getString(KEY_CURRENCY, CurrencyOption.CZK.code)
        _currencyFlow.value = CurrencyOption.entries.firstOrNull { it.code == savedCode }
            ?: CurrencyOption.CZK

        val savedMode = prefs.getInt(KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(savedMode)
    }

    fun setCurrency(context: Context, option: CurrencyOption) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CURRENCY, option.code)
            .apply()
        _currencyFlow.value = option
    }

    fun setThemeMode(context: Context, nightMode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_THEME_MODE, nightMode)
            .apply()
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    fun getThemeMode(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
    }
}

object CurrencyFormatter {
    fun format(amount: Double, currency: CurrencyOption, showPlus: Boolean = false): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ' '
            decimalSeparator = '.'
        }
        val absVal = kotlin.math.abs(amount)
        val hasDecimals = (absVal * 100).toLong() % 100 != 0L
        val pattern = if (hasDecimals) "#,##0.00" else "#,##0"
        val numberStr = DecimalFormat(pattern, symbols).format(absVal)
        val sign = when {
            amount < 0 -> "-"
            showPlus && amount > 0 -> "+"
            else -> ""
        }
        return if (currency.symbolAfter) "$sign$numberStr ${currency.symbol}" else "$sign${currency.symbol}$numberStr"
    }
}
