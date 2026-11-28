package com.agustincantero.myexpenses.ui.month

import com.agustincantero.myexpenses.data.ApiException
import com.agustincantero.myexpenses.data.MonthData
import com.agustincantero.myexpenses.data.Movement
import com.agustincantero.myexpenses.data.MovementType
import com.agustincantero.myexpenses.testing.FakeExpensesApi
import com.agustincantero.myexpenses.testing.MainDispatcherRule
import com.agustincantero.myexpenses.ui.components.LoadError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val api = FakeExpensesApi()
    private val current = YearMonth.now()

    private fun monthWith(cents: Long) = MonthData(
        movements = listOf(Movement("m$cents", current.atDay(1), MovementType.EXPENSE, "Otros", cents)),
        totalCents = cents,
    )

    @Test
    fun startsOnCurrentMonthAndLoadsOnResume() {
        api.months[current] = monthWith(500)
        val viewModel = MonthViewModel(api)
        assertEquals(current, viewModel.uiState.value.period)

        viewModel.onResume()

        assertEquals(500L, viewModel.uiState.value.data?.totalCents)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun arrowsChangeMonthAndLoadIt() {
        val viewModel = MonthViewModel(api)
        viewModel.onResume()

        viewModel.previousMonth()
        viewModel.previousMonth()
        viewModel.nextMonth()

        assertEquals(current.minusMonths(1), viewModel.uiState.value.period)
        assertEquals(current.minusMonths(1), api.monthRequests.last())
    }

    @Test
    fun yearBoundaryWorks() {
        val viewModel = MonthViewModel(api)
        repeat(current.monthValue) { viewModel.previousMonth() }

        assertEquals(YearMonth.of(current.year - 1, 12), viewModel.uiState.value.period)
    }

    @Test
    fun goingBackShowsCachedDataWhileReloading() {
        api.months[current] = monthWith(500)
        val viewModel = MonthViewModel(api)
        viewModel.onResume()
        viewModel.nextMonth()
        api.nextFailure = ApiException.Network()

        viewModel.previousMonth()

        assertEquals(500L, viewModel.uiState.value.data?.totalCents)
        assertEquals(LoadError.Kind.OFFLINE, viewModel.uiState.value.error?.kind)
    }

    @Test
    fun failedRefreshKeepsDataAndMarksItStale() {
        api.months[current] = monthWith(500)
        val viewModel = MonthViewModel(api)
        viewModel.onResume()
        api.nextFailure = ApiException.Server("BUSY")

        viewModel.refresh()

        assertEquals(500L, viewModel.uiState.value.data?.totalCents)
        assertEquals(LoadError.Kind.OTHER, viewModel.uiState.value.error?.kind)
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun missingCredentialsIsItsOwnKind() {
        api.nextFailure = ApiException.MissingCredentials()
        val viewModel = MonthViewModel(api)

        viewModel.onResume()

        assertNull(viewModel.uiState.value.data)
        assertEquals(LoadError.Kind.MISSING_CREDENTIALS, viewModel.uiState.value.error?.kind)
    }

    @Test
    fun successAfterErrorClearsIt() {
        api.nextFailure = ApiException.Network()
        val viewModel = MonthViewModel(api)
        viewModel.onResume()
        assertTrue(viewModel.uiState.value.error != null)

        viewModel.refresh()

        assertNull(viewModel.uiState.value.error)
        assertEquals(0L, viewModel.uiState.value.data?.totalCents)
    }

    @Test
    fun newMonthWithoutCacheStartsEmpty() {
        api.months[current] = monthWith(500)
        val viewModel = MonthViewModel(api)
        viewModel.onResume()
        api.nextFailure = ApiException.Network()

        viewModel.nextMonth()

        assertNull(viewModel.uiState.value.data)
        assertEquals(LocalDate.now().let { YearMonth.from(it).plusMonths(1) }, viewModel.uiState.value.period)
    }
}
