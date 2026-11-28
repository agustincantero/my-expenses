package com.agustincantero.myexpenses.util

import android.text.format.DateFormat
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object Format {
    // Up to 6 integer digits and 2 decimals: $ 999.999,99.
    const val MAX_AMOUNT_CENTS = 99_999_999L
    const val MAX_AMOUNT_INPUT_LENGTH = 10

    // Creating formatters is expensive and the Month list uses them on every row, so they are cached per locale. DecimalFormat is not thread-safe, so it is cached per thread.
    private val dateFormatters = ConcurrentHashMap<String, DateTimeFormatter>()
    private val decimalFormats = ThreadLocal.withInitial { HashMap<String, DecimalFormat>() }

    private val AMOUNT = Regex("^\\d{1,6}(\\.\\d{1,2})?$")
    private val SHORT_DECIMAL_WITH_DOT = Regex("^\\d+\\.\\d{1,2}$")
    private val SHORT_DECIMAL_WITH_COMMA = Regex("^\\d+,\\d{1,2}$")

    private fun decimalFormat(pattern: String, locale: Locale): DecimalFormat =
        decimalFormats.get()!!.getOrPut("$pattern|${locale.toLanguageTag()}") {
            DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale))
        }

    private fun dateFormatter(skeleton: String, locale: Locale): DateTimeFormatter =
        dateFormatters.getOrPut("$skeleton|${locale.toLanguageTag()}") {
            DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        }

    // Fixed pattern so thousands are always grouped; in Spanish Android sometimes does not separate 4-digit numbers.
    fun money(cents: Long, locale: Locale): String {
        val text = "$ " + decimalFormat("#,##0.00", locale).format(BigDecimal.valueOf(abs(cents), 2))
        return if (cents < 0) "- $text" else text
    }

    fun monthTitle(period: YearMonth, locale: Locale): String =
        period.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) }

    fun monthName(month: Int, locale: Locale): String =
        Month.of(month).getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }

    // Day and month in the locale order: 26/11 in Spanish, 11/26 in US English.
    fun dayMonth(date: LocalDate, locale: Locale): String = date.format(dateFormatter("ddMM", locale))

    fun fullDate(date: LocalDate, locale: Locale): String = date.format(dateFormatter("ddMMyyyy", locale))

    // Amount to prefill the field when editing, without a thousands separator: "1234,50" in Spanish.
    fun amountInput(cents: Long, locale: Locale): String =
        decimalFormat("0.00", locale).format(BigDecimal.valueOf(cents, 2))

    // Allows typing only digits and separators, no longer than "999.999,99"; parseAmountToCents validates the rest.
    fun sanitizeAmountInput(text: String): String =
        text.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_AMOUNT_INPUT_LENGTH)

    // What stays in the field after a key press: if the change leaves more than two decimals or a second decimal separator, it is ignored and the previous text stays.
    fun nextAmountInput(current: String, typed: String, locale: Locale): String {
        val text = sanitizeAmountInput(typed)
        return if (hasAtMostTwoDecimals(text, locale)) text else current
    }

    private fun hasAtMostTwoDecimals(text: String, locale: Locale): Boolean {
        val decimal = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        val group = if (decimal == ',') '.' else ','
        val separatorIndex = when (text.count { it == decimal }) {
            0 -> if (text.count { it == group } == 1) text.indexOf(group) else -1
            1 -> text.indexOf(decimal)
            else -> return false
        }
        if (separatorIndex < 0) return true
        // A lone thousands separator counts too, because parseAmountToCents reads "185.5" as a decimal.
        val after = text.substring(separatorIndex + 1)
        return after.length <= 2 && after.all { it.isDigit() }
    }

    // Accepts "185", "185,5", "1.234,56" or "185.50" in Spanish; null if it is not an amount between 0,01 and 999.999,99 with up to two decimals.
    fun parseAmountToCents(text: String, locale: Locale): Long? {
        val compact = text.filterNot { it.isWhitespace() }
        if (compact.isEmpty()) return null
        val decimal = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        val group = if (decimal == ',') '.' else ','
        val shortDecimalWithGroup = if (group == '.') SHORT_DECIMAL_WITH_DOT else SHORT_DECIMAL_WITH_COMMA
        val normalized = when {
            decimal in compact -> compact.replace(group.toString(), "").replace(decimal, '.')
            // A single thousands separator followed by 1 or 2 digits is taken as a decimal, because nobody types "185.5" meaning 1855.
            shortDecimalWithGroup.matches(compact) -> compact.replace(group, '.')
            else -> compact.replace(group.toString(), "")
        }
        if (!AMOUNT.matches(normalized)) return null
        val cents = BigDecimal(normalized).movePointRight(2).longValueExact()
        return cents.takeIf { it in 1..MAX_AMOUNT_CENTS }
    }
}
