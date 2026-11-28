package com.agustincantero.myexpenses.ui.movement

import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.data.ApiException
import com.agustincantero.myexpenses.data.Movement
import com.agustincantero.myexpenses.data.MovementType
import com.agustincantero.myexpenses.testing.FakeExpensesApi
import com.agustincantero.myexpenses.testing.MainDispatcherRule
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class MovementViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val api = FakeExpensesApi()
    private val online = MutableStateFlow(true)
    private val existing = Movement("id-7", LocalDate.of(2026, 11, 26), MovementType.EXPENSE, "Supermercado", 18500)

    private fun newViewModel(movement: Movement? = null) = MovementViewModel(api, online, movement)

    @Test
    fun newMovementStartsWithDefaults() {
        val state = newViewModel().uiState.value

        assertTrue(state.isNew)
        assertEquals(LocalDate.now(), state.date)
        assertEquals(MovementType.EXPENSE, state.type)
        assertNull(state.category)
        assertEquals(api.categories, state.categories)
    }

    @Test
    fun editingStartsWithMovementValues() {
        val state = newViewModel(existing).uiState.value

        assertFalse(state.isNew)
        assertEquals(existing.date, state.date)
        assertEquals("Supermercado", state.category)
    }

    @Test
    fun categoriesFailureCanBeRetried() {
        api.nextFailure = ApiException.Network()
        val viewModel = newViewModel()
        assertTrue(viewModel.uiState.value.categoriesFailed)

        viewModel.loadCategories()

        assertFalse(viewModel.uiState.value.categoriesFailed)
        assertEquals(api.categories, viewModel.uiState.value.categories)
    }

    @Test
    fun savesTheFilledMovement() {
        val viewModel = newViewModel()
        viewModel.onDateChange(LocalDate.of(2026, 11, 2))
        viewModel.onTypeChange(MovementType.ADJUSTMENT)
        viewModel.onCategoryChange("Otros")

        viewModel.save(12345)

        val saved = api.saveAttempts.single()
        assertEquals(LocalDate.of(2026, 11, 2), saved.date)
        assertEquals(MovementType.ADJUSTMENT, saved.type)
        assertEquals("Otros", saved.category)
        assertEquals(12345L, saved.amountCents)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun doesNotSaveWithoutCategoryOrAmount() {
        val viewModel = newViewModel()
        viewModel.save(100)
        viewModel.onCategoryChange("Otros")
        viewModel.save(null)

        assertTrue(api.saveAttempts.isEmpty())
        assertFalse(viewModel.uiState.value.isDone)
    }

    @Test
    fun doesNotSaveOffline() {
        val viewModel = newViewModel()
        viewModel.onCategoryChange("Otros")
        online.value = false

        viewModel.save(100)

        assertFalse(viewModel.uiState.value.isOnline)
        assertTrue(api.saveAttempts.isEmpty())
    }

    @Test
    fun retryAfterFailureKeepsTheSameId() {
        val viewModel = newViewModel()
        viewModel.onCategoryChange("Otros")
        api.nextFailure = ApiException.Network()

        viewModel.save(100)
        assertEquals(R.string.error_network, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSaving)

        viewModel.save(100)

        assertEquals(2, api.saveAttempts.size)
        assertEquals(api.saveAttempts[0].id, api.saveAttempts[1].id)
        assertNull(viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun editingKeepsTheOriginalId() {
        val viewModel = newViewModel(existing)

        viewModel.save(20000)

        assertEquals("id-7", api.saveAttempts.single().id)
        assertEquals(20000L, api.saveAttempts.single().amountCents)
    }

    @Test
    fun scriptRejectionShowsItsMessage() {
        val viewModel = newViewModel(existing)
        api.nextFailure = ApiException.Server("UNKNOWN_CATEGORY")

        viewModel.save(100)

        assertEquals(R.string.error_unknown_category, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isDone)
    }

    @Test
    fun deleteAsksFirstThenDeletesById() {
        val viewModel = newViewModel(existing)

        viewModel.askDelete()
        assertTrue(viewModel.uiState.value.showDeleteConfirm)
        viewModel.delete()

        assertEquals(listOf("id-7"), api.deleteAttempts)
        assertFalse(viewModel.uiState.value.showDeleteConfirm)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun cancelDeleteDoesNothing() {
        val viewModel = newViewModel(existing)

        viewModel.askDelete()
        viewModel.dismissDelete()

        assertFalse(viewModel.uiState.value.showDeleteConfirm)
        assertTrue(api.deleteAttempts.isEmpty())
    }

    @Test
    fun newMovementCannotBeDeleted() {
        val viewModel = newViewModel()

        viewModel.delete()

        assertTrue(api.deleteAttempts.isEmpty())
    }

    @Test
    fun deleteFailureShowsErrorAndStays() {
        val viewModel = newViewModel(existing)
        api.nextFailure = ApiException.Server("BUSY")

        viewModel.delete()

        assertEquals(R.string.error_busy, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isDone)
        assertFalse(viewModel.uiState.value.isDeleting)
    }
}
