package com.agustincantero.myexpenses.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun decodesMonthFromScript() {
        val text = """
            {"movements":[{"id":"a1","date":"2026-11-25","type":"adjustment","category":"Comida","amountCents":15000}],"totalCents":879159}
        """.trimIndent()

        val month = json.decodeFromString(MonthData.serializer(), text)

        assertEquals(879159L, month.totalCents)
        assertEquals(Movement("a1", LocalDate.of(2026, 11, 25), MovementType.ADJUSTMENT, "Comida", 15000), month.movements.single())
    }

    @Test
    fun encodesMovementForScript() {
        val movement = Movement("b2", LocalDate.of(2026, 11, 28), MovementType.EXPENSE, "Servicios", 14755)

        val text = json.encodeToString(Movement.serializer(), movement)

        assertEquals("""{"id":"b2","date":"2026-11-28","type":"expense","category":"Servicios","amountCents":14755}""", text)
    }

    @Test
    fun decodesSummaryFromScript() {
        val text = """{"years":[{"year":2026,"totalCents":16974506}],"months":[{"year":2026,"month":11,"totalCents":879159}]}"""

        val summary = json.decodeFromString(Summary.serializer(), text)

        assertEquals(YearTotal(2026, 16974506), summary.years.single())
        assertEquals(MonthTotal(2026, 11, 879159), summary.months.single())
    }
}
