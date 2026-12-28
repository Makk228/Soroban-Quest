package com.sorobanquest.mobile

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal class ApiFailure(val status: Int, val problem: Problem?) : Exception()
internal class SignInRequired : Exception()

internal expect fun platformClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient
internal expect suspend fun currentServerUrl(configured: String): String

internal class SorobanApi {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = platformClient {
        followRedirects = false
        install(HttpTimeout) {
            requestTimeoutMillis = 12_000
            connectTimeoutMillis = 5_000
            socketTimeoutMillis = 15_000
        }
    }
    var baseUrl = ""
    private var tokens: Tokens? = null

    suspend fun login(email: String, password: String): User =
        authorize("/auth/login", json.encodeToString(Credentials(email, password)))

    suspend fun register(email: String, displayName: String, password: String): User =
        authorize("/auth/register", json.encodeToString(Registration(email, displayName, password)))

    private suspend fun authorize(path: String, body: String): User {
        val result = json.decodeFromString<Tokens>(request(path, HttpMethod.Post, body))
        tokens = result
        return result.user
    }

    suspend fun logout() {
        if (tokens != null) {
            val body = json.encodeToString(RefreshToken(checkNotNull(tokens).refreshToken))
            request("/auth/logout", HttpMethod.Post, body)
        }
        tokens = null
    }

    suspend fun drills(): List<Drill> = read("/training/drills")
    suspend fun history(page: Int): HistoryPage = read("/training/sessions?page=$page&size=20")
    suspend fun session(id: String): Session = read("/training/sessions/$id")
    suspend fun answers(id: String): List<AnswerRecord> = read("/training/sessions/$id/answers")
    suspend fun profile(): Profile = read("/me")
    suspend fun achievements(): List<Achievement> = read("/me/achievements")
    suspend fun ranking(period: Period): Ranking = read("/leaderboard?period=${period.name}&limit=20")

    suspend fun start(form: StartSession): Session =
        read("/training/sessions", HttpMethod.Post, json.encodeToString(form))

    suspend fun submit(id: String, form: SubmitAnswer): AnswerResult =
        read("/training/sessions/$id/answers", HttpMethod.Post, json.encodeToString(form))

    suspend fun abandon(id: String): Session = read("/training/sessions/$id/abandon", HttpMethod.Post)

    suspend fun saveGoal(xp: Int): Profile =
        read("/me/daily-goal", HttpMethod.Put, json.encodeToString(Goal(xp)))

    private suspend inline fun <reified T> read(
        path: String,
        method: HttpMethod = HttpMethod.Get,
        body: String? = null,
    ): T = json.decodeFromString(authenticatedRequest(path, method, body))

    // The state holder serializes calls. Retry once after a definite 401 only.
    private suspend fun authenticatedRequest(path: String, method: HttpMethod, body: String?): String {
        val current = tokens ?: throw SignInRequired()
        try {
            return request(path, method, body, current.accessToken)
        } catch (failure: ApiFailure) {
            if (failure.status != 401) throw failure
        }

        // A refresh token is single-use, including when its response was lost.
        tokens = null
        try {
            authorize("/auth/refresh", json.encodeToString(RefreshToken(current.refreshToken)))
            return request(path, method, body, checkNotNull(tokens).accessToken)
        } catch (failure: ApiFailure) {
            if (tokens != null && failure.status != 401) throw failure
            tokens = null
            throw SignInRequired()
        } catch (failure: Exception) {
            if (tokens != null || failure is kotlinx.coroutines.CancellationException) throw failure
            throw SignInRequired()
        }
    }

    private suspend fun request(
        path: String,
        method: HttpMethod,
        body: String? = null,
        accessToken: String? = null,
    ): String {
        val endpoint = currentServerUrl(baseUrl)
        val response = client.request("$endpoint$path") {
            this.method = method
            accept(ContentType.Application.Json)
            if (accessToken != null) bearerAuth(accessToken)
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        val message = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw ApiFailure(response.status.value, runCatching { json.decodeFromString<Problem>(message) }.getOrNull())
        }
        return message
    }

    fun close() = client.close()
}
