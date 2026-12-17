package com.sorobanquest.android

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import com.sorobanquest.mobile.QuestApp
import com.sorobanquest.mobile.QuestController

class MainActivity : ComponentActivity() {
    private val holder by viewModels<QuestViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BackHandler(enabled = holder.quest.canGoBack, onBack = holder.quest::back)
            QuestApp(holder.quest)
        }
    }
}

class QuestViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = application.getSharedPreferences("quest_settings", 0)
    val quest = QuestController(
        defaultUrl = "http://10.0.2.2:8080/api/v1",
        savedUrl = settings.getString("server", null),
        saveUrl = { settings.edit().putString("server", it).apply() },
    )

    override fun onCleared() = quest.close()
}
