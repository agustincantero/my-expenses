package com.agustincantero.myexpenses.ui.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.agustincantero.myexpenses.MyExpensesApplication
import com.agustincantero.myexpenses.data.Credentials
import com.agustincantero.myexpenses.data.CredentialsRepository
import com.agustincantero.myexpenses.data.ExpensesApi
import com.agustincantero.myexpenses.data.messageRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ConnectionStatus {
    data object NotConfigured : ConnectionStatus
    data object Saved : ConnectionStatus
    data object Testing : ConnectionStatus
    data object Connected : ConnectionStatus
    data class Failed(@StringRes val message: Int) : ConnectionStatus
}

// What is being typed in the dialog; the saved connection does not change until the test succeeds.
data class ConnectionEditor(
    val url: String,
    val key: String,
    val isTesting: Boolean = false,
    @StringRes val error: Int? = null,
) {
    val canSave: Boolean
        get() = !isTesting && url.trim().startsWith("https://") && key.isNotBlank()
}

data class SettingsUiState(
    val saved: Credentials? = null,
    val isLoading: Boolean = true,
    val status: ConnectionStatus = ConnectionStatus.NotConfigured,
    val editor: ConnectionEditor? = null,
)

class SettingsViewModel(
    private val credentialsStore: CredentialsRepository,
    private val api: ExpensesApi,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = credentialsStore.get()
            _uiState.update {
                it.copy(
                    saved = saved,
                    isLoading = false,
                    status = if (saved != null) ConnectionStatus.Saved else ConnectionStatus.NotConfigured,
                )
            }
        }
    }

    fun openEditor() = _uiState.update {
        it.copy(editor = ConnectionEditor(url = it.saved?.url.orEmpty(), key = it.saved?.key.orEmpty()))
    }

    fun closeEditor() = _uiState.update { if (it.editor?.isTesting == true) it else it.copy(editor = null) }

    fun onUrlChange(value: String) = updateEditor { it.copy(url = value, error = null) }

    fun onKeyChange(value: String) = updateEditor { it.copy(key = value, error = null) }

    // Tests the new connection with ping and only saves it and closes the dialog if it answers correctly.
    fun saveEditor() {
        val editor = _uiState.value.editor ?: return
        if (!editor.canSave) return
        val credentials = Credentials(editor.url.trim(), editor.key.trim())
        updateEditor { it.copy(isTesting = true, error = null) }
        viewModelScope.launch {
            try {
                api.testConnection(credentials)
                credentialsStore.save(credentials)
                _uiState.update { it.copy(saved = credentials, status = ConnectionStatus.Connected, editor = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateEditor { it.copy(isTesting = false, error = e.messageRes()) }
            }
        }
    }

    fun testConnection() {
        val saved = _uiState.value.saved ?: return
        if (_uiState.value.status == ConnectionStatus.Testing) return
        _uiState.update { it.copy(status = ConnectionStatus.Testing) }
        viewModelScope.launch {
            val status = try {
                api.testConnection(saved)
                ConnectionStatus.Connected
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ConnectionStatus.Failed(e.messageRes())
            }
            _uiState.update { it.copy(status = status) }
        }
    }

    private fun updateEditor(change: (ConnectionEditor) -> ConnectionEditor) =
        _uiState.update { state -> state.editor?.let { state.copy(editor = change(it)) } ?: state }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyExpensesApplication).container
                SettingsViewModel(container.credentialsStore, container.expensesApi)
            }
        }
    }
}
