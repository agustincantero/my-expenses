package com.agustincantero.myexpenses.ui.month

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.agustincantero.myexpenses.MyExpensesApplication
import com.agustincantero.myexpenses.data.ExpensesApi
import com.agustincantero.myexpenses.data.MonthData
import com.agustincantero.myexpenses.ui.components.LoadError
import com.agustincantero.myexpenses.ui.components.toLoadError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

data class MonthUiState(
    val period: YearMonth = YearMonth.now(),
    val data: MonthData? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: LoadError? = null,
)

class MonthViewModel(private val api: ExpensesApi) : ViewModel() {
    private val _uiState = MutableStateFlow(MonthUiState())
    val uiState: StateFlow<MonthUiState> = _uiState.asStateFlow()

    // Keeps what was already loaded for each month so moving back and forth with the arrows does not leave the screen empty.
    private val cache = mutableMapOf<YearMonth, MonthData>()
    private var loadJob: Job? = null

    fun onResume() = load()

    fun refresh() = load(pulled = true)

    fun previousMonth() = changePeriod(_uiState.value.period.minusMonths(1))

    fun nextMonth() = changePeriod(_uiState.value.period.plusMonths(1))

    private fun changePeriod(period: YearMonth) {
        _uiState.update { it.copy(period = period, data = cache[period], error = null) }
        load()
    }

    private fun load(pulled: Boolean = false) {
        loadJob?.cancel()
        val period = _uiState.value.period
        _uiState.update { it.copy(isLoading = it.data == null, isRefreshing = pulled) }
        loadJob = viewModelScope.launch {
            try {
                val data = api.getMonth(period.year, period.monthValue)
                cache[period] = data
                _uiState.update { it.copy(data = data, error = null, isLoading = false, isRefreshing = false) }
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
                MonthViewModel((this[APPLICATION_KEY] as MyExpensesApplication).container.expensesApi)
            }
        }
    }
}
