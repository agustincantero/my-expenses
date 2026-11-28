package com.agustincantero.myexpenses

import android.content.Context
import com.agustincantero.myexpenses.data.ApiClient
import com.agustincantero.myexpenses.data.CredentialsRepository
import com.agustincantero.myexpenses.data.CredentialsStore
import com.agustincantero.myexpenses.data.ExpensesApi
import com.agustincantero.myexpenses.data.ScriptExpensesApi
import com.agustincantero.myexpenses.util.observeOnline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

// Creates the shared pieces once so every screen uses the same client.
class AppContainer(context: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val credentialsStore: CredentialsRepository = CredentialsStore(context)
    val expensesApi: ExpensesApi = ScriptExpensesApi(ApiClient(credentialsStore))

    // Starts assuming a connection so Save is not blocked in the instant before the first reading.
    val isOnline: StateFlow<Boolean> = context.observeOnline()
        .stateIn(appScope, SharingStarted.WhileSubscribed(5_000), initialValue = true)
}
