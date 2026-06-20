package com.example.bajeti.data

import com.google.gson.Gson
import retrofit2.HttpException

data class ApiErrorResponse(
    val error: String? = null,
    val message: String? = null,
    val detail: String? = null,
)

/** Extracts the server `error` field from API error responses, with a sensible fallback. */
fun Throwable.apiErrorMessage(fallback: String): String {
    val http = this as? HttpException
    if (http != null) {
        try {
            val body = http.response()?.errorBody()?.string().orEmpty()
            if (body.isNotBlank()) {
                val parsed = Gson().fromJson(body, ApiErrorResponse::class.java)
                sequenceOf(parsed.error, parsed.message, parsed.detail)
                    .filterNotNull()
                    .firstOrNull { it.isNotBlank() }
                    ?.let { return it }
            }
        } catch (_: Exception) { }
        return "$fallback (HTTP ${http.code()})"
    }
    return message?.takeIf { it.isNotBlank() } ?: fallback
}
