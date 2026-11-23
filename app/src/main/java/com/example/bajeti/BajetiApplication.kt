package com.example.bajeti

import android.app.Application
import com.clerk.api.Clerk
import com.example.bajeti.data.ApiClient
import io.sentry.android.core.SentryAndroid

class BajetiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SentryAndroid.init(this) { options ->
            options.dsn = BuildConfig.SENTRY_DSN
            options.isEnabled = BuildConfig.SENTRY_DSN.isNotBlank()
            options.environment = BuildConfig.SENTRY_ENVIRONMENT
            options.release = "${BuildConfig.APPLICATION_ID}@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
            options.tracesSampleRate = BuildConfig.SENTRY_TRACES_SAMPLE_RATE
            options.isSendDefaultPii = false
        }
        ApiClient.initialize(this)
        Clerk.initialize(
            this,
            publishableKey = BuildConfig.CLERK_PUBLISHABLE_KEY,
        )
    }
}
