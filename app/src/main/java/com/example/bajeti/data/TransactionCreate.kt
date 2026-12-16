package com.example.bajeti.data

import java.util.UUID

/**
 * Request header that marks a non-GET request as safe to resend. [RetryInterceptor] only
 * retries POST/DELETE requests that carry it.
 */
const val IDEMPOTENCY_KEY_HEADER = "Idempotency-Key"

/** Prefix for keys generated on this device (SMS keys from the server start with "sms|"). */
private const val CLIENT_IDEMPOTENCY_PREFIX = "android|"

fun newClientIdempotencyKey(): String = CLIENT_IDEMPOTENCY_PREFIX + UUID.randomUUID()

/**
 * Creates a transaction exactly once, even if the request is retried after a lost response.
 *
 * Every create carries an idempotency key: the caller's (SMS key, or one held by a form) or a
 * fresh one. The server returns the existing row with status "duplicate" when it has already
 * seen the key. For keys generated on this device that means an earlier attempt of this same
 * save went through, so it is reported as "created". SMS duplicates keep their status, since
 * they mean the message was saved before.
 */
suspend fun SmsApiService.createTransactionOnce(
    authorization: String,
    request: CreateTransactionRequest,
): CreateTransactionResponse {
    val key = request.idempotencyKey?.takeIf { it.isNotBlank() } ?: newClientIdempotencyKey()
    val response = createTransaction(authorization, key, request.copy(idempotencyKey = key))
    return if (response.status == "duplicate" && key.startsWith(CLIENT_IDEMPOTENCY_PREFIX)) {
        response.copy(status = "created", message = null)
    } else {
        response
    }
}
