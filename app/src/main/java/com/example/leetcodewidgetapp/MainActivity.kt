package com.example.leetcodewidgetapp

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import androidx.compose.ui.platform.LocalContext // Add this import

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LeetcodeDataScreen()
                }
            }
        }
    }
}

@Composable
fun LeetcodeDataScreen() {
    val context = LocalContext.current
    var submissionData by remember { mutableStateOf<List<Int>>(emptyList()) }

    // Load from SharedPreferences when screen is composed
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences(
            LeetcodeDataWorker.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val json = prefs.getString(LeetcodeDataWorker.KEY_SUBMISSION_CALENDAR, null)
        if (json != null) {
            val type = object : TypeToken<List<Int>>() {}.type
            submissionData = Gson().fromJson(json, type)
        }
    }

    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            text = "LeetCode Activity (Last 30 days)",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (submissionData.isEmpty()) {
            Text("No data available yet. Please wait for worker to fetch.")
        } else {
            LazyColumn {
                items(submissionData.size) { index ->
                    Text("Day ${index + 1}: Level ${submissionData[index]}")
                }
            }
        }
    }
}
