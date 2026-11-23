package com.example.bajeti.widget

import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

fun enqueueWidgetRefresh(context: Context) {
    WorkManager.getInstance(context.applicationContext).enqueue(
        OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build(),
    )
}
