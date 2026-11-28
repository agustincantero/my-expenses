package com.agustincantero.myexpenses.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.agustincantero.myexpenses.MyExpensesApplication
import com.agustincantero.myexpenses.data.ExpensesApi
import com.agustincantero.myexpenses.data.MonthTotal
import com.agustincantero.myexpenses.data.Summary
import com.agustincantero.myexpenses.ui.components.LoadError
import com.agustincantero.myexpenses.ui.components.toLoadError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Year

data class SummaryUiState(
    val summary: Summary? = null,
    val selectedYear: Int? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: LoadError? = null,
) {
    val years: List<Int>
        get() = summary?.years?.map { it.year }.orEmpty()

    // If no year was picked, it opens on the current one; if that has no data yet, on the latest one available.
    val year: Int
        get() {
            val current = Year.now().value
            return selectedYear ?: if (current in years) current else years.lastOrNull() ?: current
        }

    val months: List<MonthTotal>
        get() = summary?.months?.filter { it.year == year }.orEmpty()

    val yearTotalCents: Long?
        get() = summary?.years?.find { it.year == year }?.totalCents
}

class SummaryViewModel(private val api: ExpensesApi) : ViewModel() {
    private val _uiState = MutableStateFlow(SummaryUiState())
    val uiState: StateFlow<SummaryUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    fun onResume() = load()

    fun refresh() = load(pulled = true)

    fun selectYear(year: Int) = _uiState.update { it.copy(selectedYear = year) }

    private fun load(pulled: Boolean = false) {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = it.summary == null, isRefreshing = pulled) }
        loadJob = viewModelScope.launch {
            try {
                val summary = api.getSummary()
                _uiState.update { it.copy(summary = summary, error = null, isLoading = false, isRefreshing = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.toLoadError(), isLoading = false, isRefreshing = false) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                SummaryViewModel((this[APPLICATION_KEY] as MyExpensesApplication).container.expensesApi)
            }
        }
    }
}
