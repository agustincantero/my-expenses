package com.agustincantero.myexpenses.data

import com.agustincantero.myexpenses.R
import com.agustincantero.myexpenses.testing.FakeCredentials
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class ApiClientTest {
    private val server = MockWebServer()
    private lateinit var credentials: FakeCredentials
    private lateinit var api: ScriptExpensesApi

    @Before
    fun setUp() {
        server.start()
        credentials = FakeCredentials(Credentials(server.url("/exec").toString(), "test-key"))
        api = ScriptExpensesApi(ApiClient(credentials))
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun respond(body: String, code: Int = 200) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    private suspend fun expectFailure(block: suspend () -> Unit): Throwable {
        try {
            block()
        } catch (e: Throwable) {
            return e
        }
        fail("Se esperaba un error")
        throw IllegalStateException()
    }

    @Test
    fun sendsPostWithKeyActionAndParams() = runTest {
        respond("""{"ok":true,"data":{"movements":[],"totalCents":0}}""")

        api.getMonth(2026, 11)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertTrue(request.headers["Content-Type"]!!.startsWith("text/plain"))
        val body = Json.parseToJsonElement(request.body!!.utf8()).jsonObject
        assertEquals("test-key", body["key"]!!.jsonPrimitive.content)
        assertEquals("getMonth", body["action"]!!.jsonPrimitive.content)
        assertEquals(2026, body["params"]!!.jsonObject["year"]!!.jsonPrimitive.int)
        assertEquals(11, body["params"]!!.jsonObject["month"]!!.jsonPrimitive.int)
    }

    @Test
    fun parsesMonthResponse() = runTest {
        respond("""{"ok":true,"data":{"movements":[{"id":"a","date":"2026-11-26","type":"expense","category":"Comidas y bebidas","amountCents":18500,"extra":1}],"totalCents":18500}}""")

        val month = api.getMonth(2026, 11)

        assertEquals(18500L, month.totalCents)
        assertEquals(LocalDate.of(2026, 11, 26), month.movements.single().date)
    }

    @Test
    fun sendsMovementWithScriptFormat() = runTest {
        respond("""{"ok":true,"data":null}""")

        api.saveMovement(Movement("id-1", LocalDate.of(2026, 11, 28), MovementType.ADJUSTMENT, "Otros", 123))

        val params = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject["params"]!!.jsonObject
        assertEquals("id-1", params["id"]!!.jsonPrimitive.content)
        assertEquals("2026-11-28", params["date"]!!.jsonPrimitive.content)
        assertEquals("adjustment", params["type"]!!.jsonPrimitive.content)
        assertEquals(123, params["amountCents"]!!.jsonPrimitive.int)
    }

    @Test
    fun followsAppsScriptRedirectAsGet() = runTest {
        server.enqueue(MockResponse.Builder().code(302).setHeader("Location", server.url("/echo").toString()).build())
        respond("""{"ok":true,"data":["Otros"]}""")

        val categories = api.getCategories()

        assertEquals(listOf("Otros"), categories)
        assertEquals("POST", server.takeRequest().method)
        assertEquals("GET", server.takeRequest().method)
    }

    @Test
    fun mapsScriptErrorCode() = runTest {
        respond("""{"ok":false,"error":{"code":"UNAUTHORIZED","message":"La clave no es correcta."}}""")

        val error = expectFailure { api.getSummary() }

        assertTrue(error is ApiException.Server)
        assertEquals("UNAUTHORIZED", (error as ApiException.Server).code)
        assertEquals(R.string.error_unauthorized, error.messageRes())
    }

    @Test
    fun unknownScriptCodeUsesGenericMessage() = runTest {
        respond("""{"ok":false,"error":{"code":"INVALID_PARAMS","message":"x"}}""")

        assertEquals(R.string.error_server, expectFailure { api.getSummary() }.messageRes())
    }

    @Test
    fun htmlResponseIsInvalidResponse() = runTest {
        respond("<html><body>Google Drive: Sign-in</body></html>")

        assertTrue(expectFailure { api.getCategories() } is ApiException.InvalidResponse)
    }

    @Test
    fun wrongDataShapeIsInvalidResponse() = runTest {
        respond("""{"ok":true,"data":{"unexpected":true}}""")

        assertTrue(expectFailure { api.getMonth(2026, 11) } is ApiException.InvalidResponse)
    }

    @Test
    fun serverDownIsNetworkError() = runTest {
        server.close()

        val error = expectFailure { api.getCategories() }

        assertTrue(error is ApiException.Network)
        assertEquals(R.string.error_network, error.messageRes())
    }

    @Test
    fun invalidUrlIsReported() = runTest {
        credentials.stored = Credentials("not a url", "test-key")

        assertTrue(expectFailure { api.getCategories() } is ApiException.InvalidUrl)
    }

    @Test
    fun missingCredentialsFailsWithoutCallingServer() = runTest {
        credentials.stored = null

        val error = expectFailure { api.getCategories() }

        assertTrue(error is ApiException.MissingCredentials)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun testConnectionUsesGivenCredentialsNotStoredOnes() = runTest {
        credentials.stored = null
        respond("""{"ok":true,"data":{"pong":true}}""")

        api.testConnection(Credentials(server.url("/exec").toString(), "new-key"))

        val body = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
        assertEquals("new-key", body["key"]!!.jsonPrimitive.content)
        assertEquals("ping", body["action"]!!.jsonPrimitive.content)
    }
}
