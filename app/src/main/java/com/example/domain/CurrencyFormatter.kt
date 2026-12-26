package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val label: String
)

/**
 * Supports Indian numbering format (₹1,00,000 / ₹1,23,45,678.50) by default,
 * plus optional USD, EUR, GBP, and AED formatting.
 */
object CurrencyFormatter {

    val supportedCurrencies = listOf(
        CurrencyOption("INR", "₹", "Indian Rupee (₹)"),
        CurrencyOption("USD", "$", "US Dollar ($)"),
        CurrencyOption("EUR", "€", "Euro (€)"),
        CurrencyOption("GBP", "£", "British Pound (£)"),
        CurrencyOption("AED", "AED ", "UAE Dirham (AED)"),
    )

    fun symbolFor(currencyCode: String): String {
        return supportedCurrencies.firstOrNull { it.code == currencyCode }?.symbol ?: "₹"
    }

    fun format(amount: Double, currencyCode: String = "INR", showDecimalsIfNeeded: Boolean = true): String {
        val isNegative = amount < -0.0001
        val absAmount = abs(amount)
        val symbol = symbolFor(currencyCode)
        val numberStr = if (currencyCode == "INR") {
            formatIndianNumber(absAmount, showDecimalsIfNeeded)
        } else {
            formatInternationalNumber(absAmount, showDecimalsIfNeeded)
        }
        return if (isNegative) "-$symbol$numberStr" else "$symbol$numberStr"
    }

    fun formatCompact(amount: Double, currencyCode: String = "INR"): String {
        val absAmount = abs(amount)
        val symbol = symbolFor(currencyCode)
        val sign = if (amount < -0.0001) "-" else ""
        return if (currencyCode == "INR") {
            when {
                absAmount >= 1_00_00_000 -> String.format(Locale.US, "%s%s%.1fCr", sign, symbol, absAmount / 1_00_00_000)
                absAmount >= 1_00_000 -> String.format(Locale.US, "%s%s%.1fL", sign, symbol, absAmount / 1_00_000)
                absAmount >= 1_000 -> String.format(Locale.US, "%s%s%.1fK", sign, symbol, absAmount / 1_000)
                else -> "$sign$symbol${absAmount.roundToLong()}"
            }
        } else {
            when {
                absAmount >= 1_000_000 -> String.format(Locale.US, "%s%s%.1fM", sign, symbol, absAmount / 1_000_000)
                absAmount >= 1_000 -> String.format(Locale.US, "%s%s%.1fK", sign, symbol, absAmount / 1_000)
                else -> "$sign$symbol${absAmount.roundToLong()}"
            }
        }
    }

    /** Formats a positive double using Indian grouping: 1,00,000 or 12,34,567.50 */
    fun formatIndianNumber(value: Double, showDecimalsIfNeeded: Boolean = true): String {
        val roundedCents = (value * 100.0).roundToLong()
        val whole = roundedCents / 100L
        val cents = (roundedCents % 100L).toInt()
        val wholeStr = whole.toString()

        val grouped = if (wholeStr.length <= 3) {
            wholeStr
        } else {
            val lastThree = wholeStr.takeLast(3)
            val rest = wholeStr.dropLast(3)
            val sb = StringBuilder()
            var count = 0
            for (i in rest.length - 1 downTo 0) {
                sb.append(rest[i])
                count++
                if (count == 2 && i != 0) {
                    sb.append(',')
                    count = 0
                }
            }
            sb.reverse().toString() + "," + lastThree
        }

        return if (showDecimalsIfNeeded && cents != 0) {
            val dec = String.format(Locale.US, "%02d", cents).trimEnd('0')
            "$grouped.$dec"
        } else {
            grouped
        }
    }

    private fun formatInternationalNumber(value: Double, showDecimalsIfNeeded: Boolean): String {
        val roundedCents = (value * 100.0).roundToLong()
        val hasDecimals = showDecimalsIfNeeded && (roundedCents % 100L != 0L)
        val pattern = if (hasDecimals) "#,##0.##" else "#,##0"
        return DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(value)
    }
}
