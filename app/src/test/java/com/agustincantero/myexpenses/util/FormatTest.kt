package com.agustincantero.myexpenses.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth
import java.util.Locale

class FormatTest {
    private val spanish = Locale.forLanguageTag("es-UY")
    private val english = Locale.forLanguageTag("en-US")

    @Test
    fun moneyInSpanish() {
        assertEquals("$ 8.791,59", Format.money(879159, spanish))
        assertEquals("$ 0,05", Format.money(5, spanish))
        assertEquals("$ 169.745,06", Format.money(16974506, spanish))
    }

    @Test
    fun typingStopsAtTwoDecimals() {
        assertEquals("185,5", Format.nextAmountInput("185,", "185,5", spanish))
        assertEquals("185,50", Format.nextAmountInput("185,5", "185,50", spanish))
        assertEquals("185,50", Format.nextAmountInput("185,50", "185,505", spanish))
        assertEquals("185,5", Format.nextAmountInput("185,5", "185,5,", spanish))
        assertEquals("185.50", Format.nextAmountInput("185.50", "185.505", spanish))
        assertEquals("1.234,56", Format.nextAmountInput("", "1.234,56", spanish))
        assertEquals("185.50", Format.nextAmountInput("185.50", "185.501", english))
        assertEquals("123456", Format.nextAmountInput("12345", "123456", spanish))
        assertEquals("1", Format.nextAmountInput("12", "1", spanish))
    }

    @Test
    fun moneyInEnglish() {
        assertEquals("$ 8,791.59", Format.money(879159, english))
    }

    @Test
    fun negativeMoney() {
        assertEquals("- $ 150,00", Format.money(-15000, spanish))
    }

    @Test
    fun monthTitleStartsWithCapital() {
        assertEquals("Noviembre 2026", Format.monthTitle(YearMonth.of(2026, 11), spanish))
        assertEquals("November 2026", Format.monthTitle(YearMonth.of(2026, 11), english))
    }

    @Test
    fun parsesSpanishAmounts() {
        assertEquals(18500L, Format.parseAmountToCents("185", spanish))
        assertEquals(18550L, Format.parseAmountToCents("185,5", spanish))
        assertEquals(123456L, Format.parseAmountToCents("1.234,56", spanish))
        assertEquals(18550L, Format.parseAmountToCents("185.50", spanish))
        assertEquals(123400L, Format.parseAmountToCents("1.234", spanish))
        assertEquals(5L, Format.parseAmountToCents(" 0,05 ", spanish))
    }

    @Test
    fun parsesEnglishAmounts() {
        assertEquals(123456L, Format.parseAmountToCents("1,234.56", english))
        assertEquals(18550L, Format.parseAmountToCents("185.5", english))
    }

    @Test
    fun rejectsInvalidAmounts() {
        assertNull(Format.parseAmountToCents("", spanish))
        assertNull(Format.parseAmountToCents("0", spanish))
        assertNull(Format.parseAmountToCents("0,00", spanish))
        assertNull(Format.parseAmountToCents("1,234", spanish))
        assertNull(Format.parseAmountToCents("abc", spanish))
        assertNull(Format.parseAmountToCents("-5", spanish))
    }

    @Test
    fun acceptsUpToSixIntegerDigits() {
        assertEquals(99_999_999L, Format.parseAmountToCents("999.999,99", spanish))
        assertEquals(99_999_999L, Format.parseAmountToCents("999999,99", spanish))
        assertEquals(99_999_900L, Format.parseAmountToCents("999999", spanish))
        assertEquals(99_999_999L, Format.parseAmountToCents("999,999.99", english))
    }

    @Test
    fun rejectsMoreThanSixIntegerDigitsOrTwoDecimals() {
        assertNull(Format.parseAmountToCents("1.000.000", spanish))
        assertNull(Format.parseAmountToCents("1000000", spanish))
        assertNull(Format.parseAmountToCents("1000000,00", spanish))
        assertNull(Format.parseAmountToCents("10,999", spanish))
        assertNull(Format.parseAmountToCents("1,2,3", spanish))
        assertNull(Format.parseAmountToCents(",50", spanish))
    }

    @Test
    fun sanitizeKeepsOnlyDigitsAndSeparatorsUpToMaxLength() {
        assertEquals("1.234,5", Format.sanitizeAmountInput("$ 1.234,5"))
        assertEquals("12", Format.sanitizeAmountInput("1a2-"))
        assertEquals("1234567890", Format.sanitizeAmountInput("12345678901234"))
    }

    @Test
    fun maxAmountFormatsAsExpected() {
        assertEquals("$ 999.999,99", Format.money(Format.MAX_AMOUNT_CENTS, spanish))
    }

    @Test
    fun amountInputForEditing() {
        assertEquals("1234,50", Format.amountInput(123450, spanish))
        assertEquals("185.00", Format.amountInput(18500, english))
    }

    @Test
    fun monthNameStartsWithCapital() {
        assertEquals("Setiembre", Format.monthName(9, spanish))
        assertEquals("September", Format.monthName(9, english))
    }
}
