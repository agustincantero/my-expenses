package com.agustincantero.myexpenses.data

import androidx.annotation.StringRes
import com.agustincantero.myexpenses.R

sealed class ApiException : Exception() {
    class Network : ApiException()
    class MissingCredentials : ApiException()
    class InvalidUrl : ApiException()
    class InvalidResponse : ApiException()
    class Server(val code: String) : ApiException()
}

// The script message comes in Spanish; a local text is shown based on the code so it follows the app language.
@StringRes
fun Throwable.messageRes(): Int = when (this) {
    is ApiException.Network -> R.string.error_network
    is ApiException.MissingCredentials -> R.string.error_missing_credentials
    is ApiException.InvalidUrl -> R.string.error_invalid_url
    is ApiException.InvalidResponse -> R.string.error_invalid_response
    is ApiException.Server -> when (code) {
        "UNAUTHORIZED" -> R.string.error_unauthorized
        "BUSY" -> R.string.error_busy
        "UNKNOWN_CATEGORY" -> R.string.error_unknown_category
        else -> R.string.error_server
    }
    else -> R.string.error_unexpected
}
