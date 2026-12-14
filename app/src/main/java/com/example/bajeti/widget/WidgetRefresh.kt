package com.example.bajeti.widget

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Coalesces refresh requests that arrive close together into one widget refresh. */
fun enqueueWidgetRefresh(context: Context) {
    WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
        "bajeti_widget_refresh_now",
        ExistingWorkPolicy.REPLACE,
        OneTimeWorkRequestBuilder<WidgetRefreshWorker>().setInitialDelay(3, TimeUnit.SECONDS).build(),
    )
}
