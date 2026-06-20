package com.example.bajeti.data

import android.util.Log
import com.google.gson.Gson

private const val TAG = "SmsPreview"

/** Android truncates log lines longer than this (see Log.println native limit). */
private const val MAX_LOG_CHUNK = 3500

private val gson = Gson()

fun logSmsPreviewRequest(request: SmsPreviewRequest) {
    logLong(TAG, "request: ${gson.toJson(request)}")
}

fun logSmsPreviewResponse(response: SmsPreviewResponse) {
    logLong(TAG, "response: ${gson.toJson(response)}")
}

fun logSmsPreviewError(message: String, error: Throwable? = null) {
    if (error != null) {
        Log.e(TAG, message, error)
    } else {
        logLong(TAG, message, level = Log.ERROR)
    }
}

private fun logLong(tag: String, message: String, level: Int = Log.DEBUG) {
    if (message.length <= MAX_LOG_CHUNK) {
        Log.println(level, tag, message)
        return
    }
    val total = chunkCount(message.length)
    var offset = 0
    var part = 0
    while (offset < message.length) {
        val end = (offset + MAX_LOG_CHUNK).coerceAtMost(message.length)
        Log.println(level, tag, "${message.substring(offset, end)} ($part/$total)")
        offset = end
        part++
    }
}

private fun chunkCount(length: Int): Int =
    (length + MAX_LOG_CHUNK - 1) / MAX_LOG_CHUNK
