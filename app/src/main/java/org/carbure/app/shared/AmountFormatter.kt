package org.carbure.app.shared

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Centralized money and percentage formatting. Amounts from the API are euros, so the
 * currency is fixed while separators and symbol placement follow the user's locale.
 */
object AmountFormatter {

    private val euro: Currency = Currency.getInstance("EUR")
    private const val THOUSAND = 1_000.0
    private const val MILLION = 1_000_000.0
    private const val PERCENT = 100.0

    /** Pins the locale, e.g. in tests; the system locale is used when null. */
    var localeOverride: Locale? = null

    private val locale: Locale get() = localeOverride ?: Locale.getDefault()

    private fun currencyFormat(fractionDigits: Int): NumberFormat = NumberFormat.getCurrencyInstance(locale).apply {
        currency = euro
        minimumFractionDigits = fractionDigits
        maximumFractionDigits = fractionDigits
    }

    /** Amount with two decimals, e.g. "12,34 €" (fr) or "€12.34" (en). */
    fun currency(value: Double): String = currencyFormat(2).format(value)

    /** Amount rounded to whole units, e.g. "500 €". */
    fun wholeCurrency(value: Double): String = currencyFormat(0).format(value)

    /** Amount carrying an explicit sign, e.g. "+12,34 €" / "-12,34 €". */
    fun signedCurrency(value: Double): String = withSign(value, currencyFormat(2).format(abs(value)))

    /** Amount rounded to whole units with an explicit sign, none once rounded to zero, e.g. "-350 €". */
    fun signedWholeCurrency(value: Double): String {
        val rounded = value.roundToLong().toDouble()
        return withSign(rounded, wholeCurrency(abs(rounded)))
    }

    /** Whole number with an explicit sign, none for zero, e.g. "-350": for a text that names the currency. */
    fun signedWholeNumber(value: Double): String {
        val rounded = value.roundToLong()
        return withSign(rounded.toDouble(), abs(rounded).toString())
    }

    private fun withSign(value: Double, magnitude: String): String = when {
        value > 0 -> "+$magnitude"
        value < 0 -> "-$magnitude"
        else -> magnitude
    }

    /** Shortened amount for dense places such as chart axes, e.g. "1 k€". */
    fun compactCurrency(value: Double): String {
        val magnitude = abs(value)
        val (scaled, suffix) = when {
            magnitude >= MILLION -> value / MILLION to "M"
            magnitude >= THOUSAND -> value / THOUSAND to "k"
            else -> return wholeCurrency(value)
        }
        val number = NumberFormat.getIntegerInstance(locale).format(scaled)
        return "$number $suffix${euro.getSymbol(locale)}"
    }

    /** Percentage from a value already on a 0...100 scale, e.g. "86 %". */
    fun percent(value: Double): String =
        NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 0 }.format(value / PERCENT)
}
