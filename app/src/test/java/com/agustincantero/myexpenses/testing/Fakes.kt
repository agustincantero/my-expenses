package com.agustincantero.myexpenses.testing

import com.agustincantero.myexpenses.data.Credentials
import com.agustincantero.myexpenses.data.CredentialsRepository
import com.agustincantero.myexpenses.data.ExpensesApi
import com.agustincantero.myexpenses.data.MonthData
import com.agustincantero.myexpenses.data.Movement
import com.agustincantero.myexpenses.data.Summary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.Dispatchers
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.YearMonth

// Replaces Dispatchers.Main, which viewModelScope uses and does not exist in JVM tests.
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)

    override fun finished(description: Description) = Dispatchers.resetMain()
}

class FakeExpensesApi : ExpensesApi {
    var categories = listOf("Comidas y bebidas", "Supermercado", "Otros")
    val months = mutableMapOf<YearMonth, MonthData>()
    var summary = Summary(years = emptyList(), months = emptyList())

    // If set, the next call throws it once and then works again.
    var nextFailure: Exception? = null

    val connectionTests = mutableListOf<Credentials>()
    val saveAttempts = mutableListOf<Movement>()
    val deleteAttempts = mutableListOf<String>()
    var monthRequests = mutableListOf<YearMonth>()

    private fun failIfNeeded() {
        nextFailure?.let {
            nextFailure = null
            throw it
        }
    }

    override suspend fun testConnection(credentials: Credentials) {
        connectionTests += credentials
        failIfNeeded()
    }

    override suspend fun getCategories(): List<String> {
        failIfNeeded()
        return categories
    }

    override suspend fun getMonth(year: Int, month: Int): MonthData {
        val period = YearMonth.of(year, month)
        monthRequests += period
        failIfNeeded()
        return months[period] ?: MonthData(movements = emptyList(), totalCents = 0)
    }

    override suspend fun getSummary(): Summary {
        failIfNeeded()
        return summary
    }

    override suspend fun saveMovement(movement: Movement) {
        saveAttempts += movement
        failIfNeeded()
    }

    override suspend fun deleteMovement(id: String) {
        deleteAttempts += id
        failIfNeeded()
    }
}

class FakeCredentials(var stored: Credentials? = null) : CredentialsRepository {
    val saves = mutableListOf<Credentials>()

    override suspend fun get(): Credentials? = stored

    override suspend fun save(credentials: Credentials) {
        saves += credentials
        stored = credentials
    }
}
