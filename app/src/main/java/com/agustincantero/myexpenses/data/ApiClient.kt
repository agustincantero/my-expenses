package com.agustincantero.myexpenses.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiClient(
    private val credentialsStore: CredentialsRepository,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun <T> call(action: String, params: JsonObject, serializer: KSerializer<T>): T {
        val credentials = credentialsStore.get() ?: throw ApiException.MissingCredentials()
        return request(credentials, action, params, serializer)
    }

    suspend fun <T> request(
        credentials: Credentials,
        action: String,
        params: JsonObject,
        serializer: KSerializer<T>,
    ): T = withContext(Dispatchers.IO) {
        val httpRequest = try {
            Request.Builder()
                .url(credentials.url)
                .post(json.encodeToString(ApiRequest(credentials.key, action, params)).toRequestBody(TEXT_PLAIN))
                .build()
        } catch (e: IllegalArgumentException) {
            throw ApiException.InvalidUrl()
        }

        // Apps Script answers with a 302 redirect to googleusercontent.com; OkHttp follows it and repeats the request as a GET, which is what Google expects.
        val responseText = try {
            httpClient.newCall(httpRequest).execute().use { it.body.string() }
        } catch (e: IOException) {
            throw ApiException.Network()
        }

        val response = try {
            json.decodeFromString<ApiResponse>(responseText)
        } catch (e: SerializationException) {
            throw ApiException.InvalidResponse()
        }
        if (!response.ok) throw ApiException.Server(response.error?.code ?: "INTERNAL")

        try {
            json.decodeFromJsonElement(serializer, response.data ?: JsonNull)
        } catch (e: SerializationException) {
            throw ApiException.InvalidResponse()
        }
    }

    private companion object {
        val TEXT_PLAIN = "text/plain".toMediaType()
        val json = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
private data class ApiRequest(val key: String, val action: String, val params: JsonObject)

@Serializable
private data class ApiResponse(val ok: Boolean, val data: JsonElement? = null, val error: ApiErrorBody? = null)

@Serializable
private data class ApiErrorBody(val code: String, val message: String? = null)
