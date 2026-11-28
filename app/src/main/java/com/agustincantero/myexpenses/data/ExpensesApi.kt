package com.agustincantero.myexpenses.data

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

// Interface so ViewModels can be tested with a fake version, without network.
interface ExpensesApi {
    suspend fun testConnection(credentials: Credentials)
    suspend fun getCategories(): List<String>
    suspend fun getMonth(year: Int, month: Int): MonthData
    suspend fun getSummary(): Summary
    suspend fun saveMovement(movement: Movement)
    suspend fun deleteMovement(id: String)
}

class ScriptExpensesApi(private val client: ApiClient) : ExpensesApi {
    override suspend fun testConnection(credentials: Credentials) {
        client.request(credentials, "ping", NO_PARAMS, JsonElement.serializer())
    }

    override suspend fun getCategories(): List<String> =
        client.call("getCategories", NO_PARAMS, ListSerializer(String.serializer()))

    override suspend fun getMonth(year: Int, month: Int): MonthData =
        client.call("getMonth", buildJsonObject { put("year", year); put("month", month) }, MonthData.serializer())

    override suspend fun getSummary(): Summary =
        client.call("getSummary", NO_PARAMS, Summary.serializer())

    override suspend fun saveMovement(movement: Movement) {
        client.call("saveMovement", Json.encodeToJsonElement(Movement.serializer(), movement).jsonObject, JsonElement.serializer())
    }

    override suspend fun deleteMovement(id: String) {
        client.call("deleteMovement", buildJsonObject { put("id", id) }, JsonElement.serializer())
    }

    private companion object {
        val NO_PARAMS = JsonObject(emptyMap())
    }
}
