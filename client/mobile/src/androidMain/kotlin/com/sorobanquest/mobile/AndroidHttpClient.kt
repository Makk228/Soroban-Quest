package com.sorobanquest.mobile

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp

internal actual suspend fun currentServerUrl(configured: String): String = configured

internal actual fun platformClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(OkHttp) {
        configure()
        engine {
            config { retryOnConnectionFailure(false) }
        }
    }
