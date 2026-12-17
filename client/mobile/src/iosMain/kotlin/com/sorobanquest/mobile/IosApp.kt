package com.sorobanquest.mobile

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

internal actual fun platformClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(Darwin) { configure() }

fun MainViewController(): UIViewController = ComposeUIViewController {
    val model = remember {
        val settings = NSUserDefaults.standardUserDefaults
        QuestController(
            defaultUrl = "http://localhost:8080/api/v1",
            savedUrl = settings.stringForKey("soroban_server"),
            saveUrl = { settings.setObject(it, forKey = "soroban_server") },
        )
    }
    DisposableEffect(model) {
        onDispose { model.close() }
    }
    QuestApp(model)
}
