package com.example.bajeti.monitoring

import io.sentry.Sentry
import io.sentry.SentryLevel

private val sensitiveContextKeyPattern =
    Regex("authorization|cookie|token|secret|password|session|jwt|message|transcript|note|sms|amount|balance|account|phone|email", RegexOption.IGNORE_CASE)

object Monitoring {
    fun captureException(
        throwable: Throwable,
        feature: String,
        context: Map<String, Any?> = emptyMap(),
    ) {
        Sentry.withScope { scope ->
            scope.setTag("feature", feature)
            context.forEach { (key, value) ->
                if (value != null && !sensitiveContextKeyPattern.containsMatchIn(key)) {
                    scope.setTag(key, value.toString())
                }
            }
            Sentry.captureException(throwable)
        }
    }

    fun captureMessage(
        message: String,
        feature: String,
        context: Map<String, Any?> = emptyMap(),
        level: SentryLevel = SentryLevel.WARNING,
    ) {
        Sentry.withScope { scope ->
            scope.level = level
            scope.setTag("feature", feature)
            context.forEach { (key, value) ->
                if (value != null && !sensitiveContextKeyPattern.containsMatchIn(key)) {
                    scope.setTag(key, value.toString())
                }
            }
            Sentry.captureMessage(message)
        }
    }
}
