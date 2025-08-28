package com.example.leetcodewidgetapp

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import android.appwidget.AppWidgetManager
import java.util.Locale

class LeetcodeDataWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    companion object {
        const val PREFS_NAME = "LeetcodeWidgetPrefs"
        const val KEY_SUBMISSION_CALENDAR = "submission_calendar"
        const val USERNAME = "itz_pmk"
        private const val MAX_RETRIES = 3
    }

    override suspend fun doWork(): Result {
        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        var attempt = 0
        while (attempt < MAX_RETRIES) {
            try {
                val request = Request.Builder()
                    .url("https://leetcode-stats-api.herokuapp.com/$USERNAME")
                    .build()

                Log.d("LeetcodeDataWorker", "Fetching data for $USERNAME, attempt ${attempt + 1}")
                val response = client.newCall(request).execute()
                if (!response.isSuccessful) {
                    Log.e("LeetcodeDataWorker", "HTTP error: ${response.code}")
                    attempt++
                    continue
                }

                val json = response.body?.string() ?: run {
                    Log.e("LeetcodeDataWorker", "Empty response body")
                    attempt++
                    continue
                }

                val data = Gson().fromJson<Map<String, Any>>(json, object : TypeToken<Map<String, Any>>() {}.type)
                if (data["status"] != "success") {
                    Log.e("LeetcodeDataWorker", "API error: ${data["message"]}")
                    attempt++
                    continue
                }

                val submissionCalendar = data["submissionCalendar"] as? Map<String, Double> ?: emptyMap()
                val processedData = processSubmissionCalendar(submissionCalendar)
                Log.d("LeetcodeDataWorker", "Processed data: $processedData")

                // Save to SharedPreferences
                val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString(KEY_SUBMISSION_CALENDAR, Gson().toJson(processedData)).apply()

                // Update widget
                updateWidget(applicationContext)
                Log.d("LeetcodeDataWorker", "Data saved and widget updated")
                return Result.success()
            } catch (e: Exception) {
                Log.e("LeetcodeDataWorker", "Fetch failed (attempt ${attempt + 1}/$MAX_RETRIES): ${e.message}")
                attempt++
                if (attempt == MAX_RETRIES) {
                    Log.e("LeetcodeDataWorker", "Max retries reached, using cached data")
                    return Result.success()
                }
            }
        }
        return Result.retry()
    }

    private fun processSubmissionCalendar(
        calendar: Map<String, Double>,
        days: Int = 30,
        baseDateUtc: Calendar? = null // optional: provide a fixed base for testing
    ): List<Int> {
        // Result list: index 0 = oldest day, index (days-1) = most recent (today)
        val result = MutableList(days) { 0 }

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC") // ensure we use UTC midnights
        }

        // Build a UTC base date at midnight. If baseDateUtc provided, use it; otherwise use "today" in UTC.
        val base = (baseDateUtc ?: Calendar.getInstance(TimeZone.getTimeZone("UTC"))).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Fill result chronologically (oldest -> newest)
        for (i in 0 until days) {
            // clone the base so we don't mutate it
            val day = base.clone() as Calendar
            // We want index 0 to be base - (days-1), index days-1 to be base - 0 (today)
            val offset = days - 1 - i
            day.add(Calendar.DAY_OF_YEAR, -offset)

            val dateStr = sdf.format(day.time)                        // readable date
            val tsKey = (day.timeInMillis / 1000L).toString()         // epoch seconds string

            val count = calendar[tsKey]?.toInt() ?: 0                 // submissions for that day

            result[i] = when {
                count == 0 -> 0
                count <= 2 -> 1
                count <= 4 -> 2
                count <= 6 -> 3
                count <= 8 -> 4
                else -> 5
            }

            Log.d("LeetcodeDataWorker", "Idx=$i Date=$dateStr ts=$tsKey count=$count level=${result[i]}")
        }

        return result
    }

    private fun updateWidget(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(
            android.content.ComponentName(context, LeetcodeWidget::class.java)
        )
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }
}