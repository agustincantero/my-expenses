package com.agustincantero.myexpenses.ui.settings

import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.data.ApiException
import com.agustincantero.myexpenses.data.Credentials
import com.agustincantero.myexpenses.testing.FakeCredentials
import com.agustincantero.myexpenses.testing.FakeExpensesApi
import com.agustincantero.myexpenses.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val api = FakeExpensesApi()
    private val url = "https://script.google.com/macros/s/example/exec"
    private val saved = Credentials(url, "secret")

    @Test
    fun loadsSavedConnection() {
        val state = SettingsViewModel(FakeCredentials(saved), api).uiState.value

        assertEquals(saved, state.saved)
        assertEquals(ConnectionStatus.Saved, state.status)
        assertFalse(state.isLoading)
        assertNull(state.editor)
    }

    @Test
    fun startsNotConfiguredWithoutConnection() {
        val state = SettingsViewModel(FakeCredentials(), api).uiState.value

        assertNull(state.saved)
        assertEquals(ConnectionStatus.NotConfigured, state.status)
    }

    @Test
    fun editorStartsWithSavedValues() {
        val viewModel = SettingsViewModel(FakeCredentials(saved), api)

        viewModel.openEditor()

        assertEquals(url, viewModel.uiState.value.editor?.url)
        assertEquals("secret", viewModel.uiState.value.editor?.key)
    }

    @Test
    fun canSaveNeedsHttpsAndKey() {
        val viewModel = SettingsViewModel(FakeCredentials(), api)
        viewModel.openEditor()

        viewModel.onUrlChange("http://script.google.com/exec")
        viewModel.onKeyChange("secret")
        assertFalse(viewModel.uiState.value.editor!!.canSave)

        viewModel.onUrlChange(url)
        viewModel.onKeyChange("   ")
        assertFalse(viewModel.uiState.value.editor!!.canSave)

        viewModel.onKeyChange("secret")
        assertTrue(viewModel.uiState.value.editor!!.canSave)
    }

    @Test
    fun savingTestsThenSavesTrimmedValuesAndClosesEditor() {
        val credentials = FakeCredentials()
        val viewModel = SettingsViewModel(credentials, api)
        viewModel.openEditor()
        viewModel.onUrlChange("  $url  ")
        viewModel.onKeyChange(" secret ")

        viewModel.saveEditor()

        assertEquals(saved, api.connectionTests.single())
        assertEquals(saved, credentials.saves.single())
        val state = viewModel.uiState.value
        assertEquals(saved, state.saved)
        assertEquals(ConnectionStatus.Connected, state.status)
        assertNull(state.editor)
    }

    @Test
    fun wrongKeyKeepsEditorOpenWithErrorAndDoesNotSave() {
        val credentials = FakeCredentials(saved)
        val viewModel = SettingsViewModel(credentials, api)
        viewModel.openEditor()
        viewModel.onKeyChange("wrong")
        api.nextFailure = ApiException.Server("UNAUTHORIZED")

        viewModel.saveEditor()

        assertTrue(credentials.saves.isEmpty())
        val state = viewModel.uiState.value
        assertEquals(R.string.error_unauthorized, state.editor?.error)
        assertFalse(state.editor!!.isTesting)
        assertEquals(saved, state.saved)
    }

    @Test
    fun cancellingKeepsSavedConnection() {
        val viewModel = SettingsViewModel(FakeCredentials(saved), api)
        viewModel.openEditor()
        viewModel.onUrlChange("https://other.example.com/exec")

        viewModel.closeEditor()

        assertNull(viewModel.uiState.value.editor)
        assertEquals(saved, viewModel.uiState.value.saved)
    }

    @Test
    fun testConnectionUsesSavedCredentials() {
        val viewModel = SettingsViewModel(FakeCredentials(saved), api)

        viewModel.testConnection()

        assertEquals(saved, api.connectionTests.single())
        assertEquals(ConnectionStatus.Connected, viewModel.uiState.value.status)
    }

    @Test
    fun failedTestShowsReason() {
        val viewModel = SettingsViewModel(FakeCredentials(saved), api)
        api.nextFailure = ApiException.Network()

        viewModel.testConnection()

        assertEquals(ConnectionStatus.Failed(R.string.error_network), viewModel.uiState.value.status)
    }

    @Test
    fun testConnectionWithoutSavedDoesNothing() {
        val viewModel = SettingsViewModel(FakeCredentials(), api)

        viewModel.testConnection()

        assertTrue(api.connectionTests.isEmpty())
        assertEquals(ConnectionStatus.NotConfigured, viewModel.uiState.value.status)
    }
}
