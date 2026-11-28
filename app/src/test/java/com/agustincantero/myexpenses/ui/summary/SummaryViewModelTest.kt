package com.agustincantero.myexpenses.ui.summary

import com.agustincantero.myexpenses.data.ApiException
import com.agustincantero.myexpenses.data.MonthTotal
import com.agustincantero.myexpenses.data.Summary
import com.agustincantero.myexpenses.data.YearTotal
import com.agustincantero.myexpenses.testing.FakeExpensesApi
import com.agustincantero.myexpenses.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Year

class SummaryViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val api = FakeExpensesApi()
    private val thisYear = Year.now().value

    @Test
    fun opensOnCurrentYearWhenItHasData() {
        api.summary = Summary(
            years = listOf(YearTotal(thisYear - 1, 100), YearTotal(thisYear, 200)),
            months = listOf(MonthTotal(thisYear - 1, 12, 100), MonthTotal(thisYear, 1, 150), MonthTotal(thisYear, 2, 50)),
        )
        val viewModel = SummaryViewModel(api)

        viewModel.onResume()

        val state = viewModel.uiState.value
        assertEquals(thisYear, state.year)
        assertEquals(200L, state.yearTotalCents)
        assertEquals(listOf(1, 2), state.months.map { it.month })
    }

    @Test
    fun opensOnLastYearWhenCurrentHasNoData() {
        api.summary = Summary(
            years = listOf(YearTotal(thisYear - 2, 100), YearTotal(thisYear - 1, 300)),
            months = listOf(MonthTotal(thisYear - 1, 5, 300)),
        )
        val viewModel = SummaryViewModel(api)

        viewModel.onResume()

        assertEquals(thisYear - 1, viewModel.uiState.value.year)
    }

    @Test
    fun selectingAYearFiltersMonths() {
        api.summary = Summary(
            years = listOf(YearTotal(thisYear - 1, 100), YearTotal(thisYear, 200)),
            months = listOf(MonthTotal(thisYear - 1, 12, 100), MonthTotal(thisYear, 1, 200)),
        )
        val viewModel = SummaryViewModel(api)
        viewModel.onResume()

        viewModel.selectYear(thisYear - 1)

        assertEquals(listOf(12), viewModel.uiState.value.months.map { it.month })
        assertEquals(100L, viewModel.uiState.value.yearTotalCents)
    }

    @Test
    fun emptySpreadsheetHasNoYears() {
        val viewModel = SummaryViewModel(api)

        viewModel.onResume()

        assertTrue(viewModel.uiState.value.years.isEmpty())
        assertTrue(viewModel.uiState.value.months.isEmpty())
        assertNull(viewModel.uiState.value.yearTotalCents)
    }

    @Test
    fun errorWithoutDataShowsError() {
        api.nextFailure = ApiException.Network()
        val viewModel = SummaryViewModel(api)

        viewModel.onResume()

        assertNull(viewModel.uiState.value.summary)
        assertTrue(viewModel.uiState.value.error != null)
    }
}
