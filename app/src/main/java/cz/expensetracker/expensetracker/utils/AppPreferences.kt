package cz.expensetracker.expensetracker.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

enum class CurrencyOption(
    val code: String,
    val symbol: String,
    val label: String,
    val symbolAfter: Boolean,
    val rateFromCzk: Double
) {
    CZK("CZK", "Kč", "Czech Koruna (Kč)", true, 1.0),
    UAH("UAH", "₴", "Ukrainian Hryvnia (₴) — 1 Kč = 1.98 ₴", true, 1.98),
    EUR("EUR", "€", "Euro (€) — 1 € ≈ 24.50 Kč", false, 0.0408),
    USD("USD", "$", "US Dollar ($) — 1 $ ≈ 22.75 Kč", false, 0.0439)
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
    fun fromBaseCzk(amountInCzk: Double, currency: CurrencyOption): Double =
        amountInCzk * currency.rateFromCzk

    fun toBaseCzk(amountInDisplay: Double, currency: CurrencyOption): Double =
        amountInDisplay / currency.rateFromCzk

    fun formatEditable(amountInCzk: Double, currency: CurrencyOption): String {
        val converted = round(fromBaseCzk(amountInCzk, currency) * 100.0) / 100.0
        return if (converted % 1.0 == 0.0) {
            converted.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", converted)
        }
    }

    fun format(amountInCzk: Double, currency: CurrencyOption, showPlus: Boolean = false): String {
        val converted = round(fromBaseCzk(amountInCzk, currency) * 100.0) / 100.0
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ' '
            decimalSeparator = '.'
        }
        val absVal = abs(converted)
        val hasDecimals = round(absVal * 100.0).toLong() % 100L != 0L
        val pattern = if (hasDecimals) "#,##0.00" else "#,##0"
        val numberStr = DecimalFormat(pattern, symbols).format(absVal)
        val sign = when {
            converted < 0 -> "-"
            showPlus && converted > 0 -> "+"
            else -> ""
        }
        return if (currency.symbolAfter) "$sign$numberStr ${currency.symbol}" else "$sign${currency.symbol}$numberStr"
    }
}