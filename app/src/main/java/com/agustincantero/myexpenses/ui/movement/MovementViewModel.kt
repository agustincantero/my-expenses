package com.agustincantero.myexpenses.ui.movement

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.agustincantero.myexpenses.MyExpensesApplication
import com.agustincantero.myexpenses.data.ExpensesApi
import com.agustincantero.myexpenses.data.Movement
import com.agustincantero.myexpenses.data.MovementType
import com.agustincantero.myexpenses.data.messageRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class MovementUiState(
    val isNew: Boolean,
    val date: LocalDate,
    val type: MovementType,
    val category: String?,
    val categories: List<String> = emptyList(),
    val categoriesFailed: Boolean = false,
    val isOnline: Boolean = true,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    @StringRes val error: Int? = null,
    val isDone: Boolean = false,
) {
    val isBusy: Boolean
        get() = isSaving || isDeleting
}

class MovementViewModel(
    private val api: ExpensesApi,
    private val isOnline: StateFlow<Boolean>,
    existing: Movement?,
) : ViewModel() {
    // The id is created once per screen; if a save is retried, the script updates instead of duplicating.
    private val id = existing?.id ?: UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(
        MovementUiState(
            isNew = existing == null,
            date = existing?.date ?: LocalDate.now(),
            type = existing?.type ?: MovementType.EXPENSE,
            category = existing?.category,
        ),
    )
    val uiState: StateFlow<MovementUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            isOnline.collect { online -> _uiState.update { it.copy(isOnline = online) } }
        }
        loadCategories()
    }

    fun onDateChange(date: LocalDate) = _uiState.update { it.copy(date = date) }

    fun onTypeChange(type: MovementType) = _uiState.update { it.copy(type = type) }

    fun onCategoryChange(category: String) = _uiState.update { it.copy(category = category) }

    fun clearError() = _uiState.update { it.copy(error = null) }

    fun askDelete() = _uiState.update { it.copy(showDeleteConfirm = true) }

    fun dismissDelete() = _uiState.update { it.copy(showDeleteConfirm = false) }

    fun loadCategories() {
        _uiState.update { it.copy(categoriesFailed = false) }
        viewModelScope.launch {
            try {
                val categories = api.getCategories()
                _uiState.update { it.copy(categories = categories) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(categoriesFailed = true) }
            }
        }
    }

    fun save(amountCents: Long?) {
        val state = _uiState.value
        val category = state.category
        if (category == null || amountCents == null || !state.isOnline || state.isBusy) return
        _uiState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            try {
                api.saveMovement(Movement(id, state.date, state.type, category, amountCents))
                _uiState.update { it.copy(isSaving = false, isDone = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, error = e.messageRes()) }
            }
        }
    }

    fun delete() {
        val state = _uiState.value
        if (state.isNew || !state.isOnline || state.isBusy) return
        _uiState.update { it.copy(showDeleteConfirm = false, isDeleting = true, error = null) }
        viewModelScope.launch {
            try {
                api.deleteMovement(id)
                _uiState.update { it.copy(isDeleting = false, isDone = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isDeleting = false, error = e.messageRes()) }
            }
        }
    }

    companion object {
        fun factory(movement: Movement?) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyExpensesApplication).container
                MovementViewModel(container.expensesApi, container.isOnline, movement)
            }
        }
    }
}
