package com.sorobanquest.mobile

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSArgumentDomain
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

private const val SERVER_KEY = "soroban_server"

internal actual fun platformClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(Darwin) { configure() }

fun MainViewController(): UIViewController = ComposeUIViewController {
    val model = remember {
        val settings = NSUserDefaults.standardUserDefaults
        // Xcode launch arguments are volatile. Keep the new tunnel URL even if
        // iOS restarts the app while the user is fetching their password.
        val launchUrl = (settings.volatileDomainForName(NSArgumentDomain)[SERVER_KEY] as? String)
            ?.let(::serverUrl)
        if (launchUrl != null) {
            discardOutdatedTunnelHost(launchUrl)
            settings.setObject(launchUrl, forKey = SERVER_KEY)
        }
        QuestController(
            defaultUrl = "http://localhost:8080/api/v1",
            savedUrl = launchUrl ?: settings.stringForKey(SERVER_KEY),
            saveUrl = { settings.setObject(it, forKey = SERVER_KEY) },
        )
    }
    DisposableEffect(model) {
        onDispose { model.close() }
    }
    QuestApp(model)
}
