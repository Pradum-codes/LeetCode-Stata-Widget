package com.example.leetcodewidgetapp

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.concurrent.TimeUnit

class LeetcodeWidget : AppWidgetProvider() {
    companion object {
        const val ACTION_REFRESH = "com.example.leetcodewidgetapp.ACTION_REFRESH"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            scheduleDataFetch(context, true)
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(
                android.content.ComponentName(context, LeetcodeWidget::class.java)
            )
            for (appWidgetId in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }
    }

    override fun onEnabled(context: Context) {
        scheduleDataFetch(context, false)
    }

    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag("LeetcodeDataFetch")
    }
}

internal fun updateAppWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int
) {
    val views = RemoteViews(context.packageName, R.layout.leetcode_widget)
    val prefs = context.getSharedPreferences(LeetcodeDataWorker.PREFS_NAME, Context.MODE_PRIVATE)
    val json = prefs.getString(LeetcodeDataWorker.KEY_SUBMISSION_CALENDAR, null)
    val activityData: List<Int> = if (json != null) {
        Gson().fromJson(json, object : TypeToken<List<Int>>() {}.type)
    } else {
        List(30) { 0 } // Fallback to no activity
    }
    Log.d("LeetcodeWidge", "Widget data: $activityData")

    val colorMap = mapOf(
        0 to R.color.no_activity,
        1 to R.color.activity_level_1,
        2 to R.color.activity_level_2,
        3 to R.color.activity_level_3,
        4 to R.color.activity_level_4,
        5 to R.color.activity_level_5
    )

    for (row in 0 until 5) {
        for (col in 0 until 6) {
            val index = row * 6 + col
            val activityLevel = if (index < activityData.size) activityData[index] else 0
            val cellId = context.resources.getIdentifier(
                "cell_${row}_${col}", "id", context.packageName
            )
            if (cellId != 0) {
                views.setInt(cellId, "setBackgroundResource", colorMap[activityLevel] ?: R.color.no_activity)
            }
        }
    }

    // Add click action to refresh
    val intent = Intent(context, LeetcodeWidget::class.java).apply {
        action = LeetcodeWidget.ACTION_REFRESH
    }
    val pendingIntent = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.cell_0_0, pendingIntent)

    appWidgetManager.updateAppWidget(appWidgetId, views)
}

private fun scheduleDataFetch(context: Context, force: Boolean = false) {
    val workRequest = PeriodicWorkRequestBuilder<LeetcodeDataWorker>(1, TimeUnit.HOURS)
        .addTag("LeetcodeDataFetch")
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "LeetcodeDataFetch",
        if (force) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
        workRequest
    )
}