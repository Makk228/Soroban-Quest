package com.sorobanquest.mobile

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

internal enum class Tab(val title: String) {
    TRAINING("Тренировки"), HISTORY("История"), PROGRESS("Прогресс"), RANKING("Рейтинг"), ACCOUNT("Профиль"),
}

internal enum class Screen { HOME, SETUP, PRACTICE, REVIEW }
internal data class Notice(val message: String, val error: Boolean = true)
private const val RELOAD_HINT = "Чтобы повторить загрузку, потяните экран вниз."
private val TAB_REUSE_WINDOW = 5.seconds

class QuestController(
    defaultUrl: String,
    savedUrl: String?,
    private val saveUrl: (String) -> Unit,
) {
    private val api = SorobanApi()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    internal var url by mutableStateOf(savedUrl ?: defaultUrl)
    internal var user by mutableStateOf<User?>(null)
        private set
    internal var register by mutableStateOf(false)
    internal var email by mutableStateOf("")
    internal var name by mutableStateOf("")
    internal var password by mutableStateOf("")
    internal var busy by mutableStateOf<String?>(null)
        private set
    internal var refreshing by mutableStateOf(false)
        private set
    internal var notice by mutableStateOf<Notice?>(null)
        private set

    internal var screen by mutableStateOf(Screen.HOME)
        private set
    internal var tab by mutableStateOf(Tab.TRAINING)
        private set
    internal var drills by mutableStateOf<List<Drill>?>(null)
        private set
    internal var drill by mutableStateOf<Drill?>(null)
        private set
    internal var difficulty by mutableStateOf(1)
    internal var taskCount by mutableStateOf("")
    internal var startUncertain by mutableStateOf(false)
        private set
    internal var session by mutableStateOf<Session?>(null)
        private set
    internal var feedback by mutableStateOf<AnswerResult?>(null)
        private set
    internal val answer = TextFieldState()
    internal var submitted by mutableStateOf<SubmitAnswer?>(null)
        private set
    internal var promptStarted by mutableStateOf<TimeSource.Monotonic.ValueTimeMark?>(null)
        private set
    internal var promptReady by mutableStateOf(false)
        private set
    internal var records by mutableStateOf<List<AnswerRecord>?>(null)
        private set
    internal var history by mutableStateOf<HistoryPage?>(null)
        private set
    internal var historyPage by mutableStateOf(0)
        private set
    internal var profile by mutableStateOf<Profile?>(null)
        private set
    internal var achievements by mutableStateOf<List<Achievement>?>(null)
        private set
    internal var goal by mutableStateOf("")
    internal var ranking by mutableStateOf<Ranking?>(null)
        private set
    internal var period by mutableStateOf(Period.WEEKLY)
        private set

    // Data stays in the screen state. Only navigation may reuse a recent successful read.
    // ACCOUNT tracks the shared profile, PROGRESS tracks achievements.
    private val lastLoaded = mutableMapOf<Tab, TimeSource.Monotonic.ValueTimeMark>()

    private suspend fun <T> fetch(tab: Tab, request: suspend () -> T): T {
        lastLoaded.remove(tab)
        val result = request()
        lastLoaded[tab] = TimeSource.Monotonic.markNow()
        return result
    }

    private fun invalidateSessionData() {
        // A write may have reached the server even when its response was lost.
        lastLoaded.keys.removeAll { it != Tab.TRAINING }
    }

    val canGoBack: Boolean get() = user != null && (screen != Screen.HOME || tab != Tab.TRAINING)
    internal val supportsRefresh: Boolean
        get() = user != null && (screen == Screen.HOME || screen == Screen.REVIEW && session != null)
    internal val canRefresh: Boolean get() = supportsRefresh && busy == null

    fun back() {
        if (busy != null) return
        notice = null
        when (screen) {
            Screen.SETUP, Screen.PRACTICE, Screen.REVIEW -> {
                if (screen != Screen.SETUP) tab = Tab.HISTORY
                screen = Screen.HOME
                reload(force = false)
            }
            Screen.HOME -> selectTab(Tab.TRAINING)
        }
    }

    internal fun authenticate() {
        val base = serverUrl(url) ?: return
        val address = email.trim()
        val creating = register
        run(if (creating) "Создаём аккаунт…" else "Входим…", "Проверьте адрес сервера и повторите вход.") {
            api.baseUrl = base
            user = if (creating) api.register(address, name.trim(), password) else api.login(address, password)
            password = ""
            register = false
            url = base
            saveUrl(base)
        }
        // The catalogue is loaded when the authenticated screen first appears.
    }

    internal fun logout() = run("Выходим…") {
        api.logout()
        resetAccount()
    }

    internal fun switchAuthMode() {
        register = !register
        notice = null
    }

    private fun resetAccount() {
        lastLoaded.clear()
        user = null
        screen = Screen.HOME
        tab = Tab.TRAINING
        drills = null
        drill = null
        session = null
        resetTask()
        startUncertain = false
        records = null
        history = null
        historyPage = 0
        profile = null
        achievements = null
        goal = ""
        ranking = null
        period = Period.WEEKLY
    }

    internal fun selectTab(next: Tab) {
        if (busy != null || (screen == Screen.HOME && tab == next)) return
        notice = null
        screen = Screen.HOME
        tab = next
        if (historyPage != 0) {
            history = null
            historyPage = 0
            lastLoaded.remove(Tab.HISTORY)
        }
        reload(force = false)
    }

    internal fun refresh() {
        if (!canRefresh) return
        refreshing = true
        reload()
    }

    internal fun reload() = reload(force = true)

    private fun reload(force: Boolean) {
        if (screen == Screen.REVIEW) {
            val id = session?.sessionId ?: return
            run("Загружаем ответы…", RELOAD_HINT) { records = api.answers(id) }
            return
        }
        fun needsLoad(key: Tab): Boolean {
            val last = lastLoaded[key] ?: return true
            return force || last.elapsedNow() >= TAB_REUSE_WINDOW
        }
        when (tab) {
            Tab.TRAINING -> if (needsLoad(tab)) run("Загружаем упражнения…", RELOAD_HINT) {
                drills = fetch(Tab.TRAINING) { api.drills() }
            }
            Tab.HISTORY -> if (needsLoad(tab)) loadHistory(historyPage)
            Tab.PROGRESS, Tab.ACCOUNT -> {
                val showProgress = tab == Tab.PROGRESS
                val loadProfile = needsLoad(Tab.ACCOUNT)
                val loadAchievements = showProgress && needsLoad(Tab.PROGRESS)
                if (!loadProfile && !loadAchievements) return
                run(if (showProgress) "Загружаем прогресс…" else "Загружаем профиль…", RELOAD_HINT) {
                    if (loadProfile) {
                        val latest = fetch(Tab.ACCOUNT) { api.profile() }
                        if (profile == null || goal == profile?.dailyGoalXp?.toString()) {
                            goal = latest.dailyGoalXp.toString()
                        }
                        profile = latest
                    }
                    if (loadAchievements) achievements = fetch(Tab.PROGRESS) { api.achievements() }
                }
            }
            Tab.RANKING -> if (needsLoad(tab)) loadRanking(period)
        }
    }

    internal fun loadHistory(page: Int) = run(
        "Загружаем историю…",
        if (page == historyPage) RELOAD_HINT else "Повторите переход на страницу.",
    ) {
        history = fetch(Tab.HISTORY) { api.history(page) }
        historyPage = page
        startUncertain = false
    }

    internal fun loadRanking(next: Period) = run(
        "Загружаем рейтинг…",
        if (next == period) RELOAD_HINT else "Выберите период ещё раз.",
    ) {
        ranking = fetch(Tab.RANKING) { api.ranking(next) }
        period = next
    }

    internal fun saveGoal() {
        val xp = goal.toIntOrNull()?.takeIf { it in 20..5000 } ?: return
        run("Сохраняем цель…") {
            lastLoaded.remove(Tab.PROGRESS)
            val saved = fetch(Tab.ACCOUNT) { api.saveGoal(xp) }
            profile = saved
            goal = saved.dailyGoalXp.toString()
            notice = Notice("Дневная цель сохранена.", error = false)
        }
    }

    internal fun choose(drill: Drill) {
        if (busy != null || screen != Screen.HOME || tab != Tab.TRAINING) return
        this.drill = drill
        difficulty = drill.minDifficulty
        taskCount = drill.recommendedTaskCount.toString()
        screen = Screen.SETUP
        notice = null
    }

    internal fun start() {
        val selected = drill ?: return
        val count = taskCount.toIntOrNull()?.takeIf { it in 5..50 } ?: return
        if (startUncertain) return
        run("Создаём тренировку…", "Проверьте историю. Сервер мог создать тренировку.") {
            invalidateSessionData()
            try {
                showSession(api.start(StartSession(selected.kind, difficulty, count)))
            } catch (failure: Exception) {
                if (failure !is CancellationException && failure !is SignInRequired &&
                    (failure !is ApiFailure || failure.status >= 500)
                ) startUncertain = true
                throw failure
            }
        }
    }

    internal fun openSession(id: String) {
        if (screen != Screen.HOME || tab != Tab.HISTORY) return
        run("Открываем тренировку…") {
            showSession(api.session(id))
            if (screen == Screen.REVIEW) records = api.answers(id)
        }
    }

    private fun showSession(value: Session) {
        session = value
        resetTask()
        records = null
        screen = if (value.status == SessionStatus.IN_PROGRESS) Screen.PRACTICE else Screen.REVIEW
    }

    private fun resetTask() {
        answer.clearText()
        submitted = null
        feedback = null
        promptStarted = null
        promptReady = false
    }

    internal fun startPrompt() {
        if (promptStarted == null) promptStarted = TimeSource.Monotonic.markNow()
    }

    internal fun finishPrompt() {
        promptReady = true
    }

    internal fun toggleAnswerSign() {
        val text = answer.text.toString()
        answer.setTextAndPlaceCursorAtEnd(if (text.startsWith("-")) text.drop(1) else "-$text")
    }

    internal fun submit() {
        val current = session ?: return
        val task = current.currentTask ?: return
        val started = promptStarted ?: return
        val number = answer.text.toString().toLongOrNull() ?: return
        if (!promptReady || feedback != null) return
        val payload = submitted ?: SubmitAnswer(
            task.index,
            number,
            started.elapsedNow().inWholeMilliseconds.coerceIn(1, 600_000),
        )
        run("Проверяем ответ…", "Повторите отправку того же ответа или откройте тренировку из истории.") {
            invalidateSessionData()
            submitted = payload
            try {
                feedback = api.submit(current.sessionId, payload)
                submitted = null
            } catch (failure: ApiFailure) {
                if (failure.status in setOf(400, 403, 404, 422)) submitted = null
                throw failure
            }
        }
    }

    internal fun nextTask() {
        val result = feedback ?: return
        showSession(result.session)
        if (screen == Screen.REVIEW) reload()
    }

    internal fun abandon() {
        val id = session?.sessionId ?: return
        run("Прерываем тренировку…", "Сверьте статус тренировки в истории.") {
            invalidateSessionData()
            showSession(api.abandon(id))
            records = api.answers(id)
        }
    }

    private fun run(
        loading: String,
        recovery: String = "Попробуйте ещё раз.",
        action: suspend () -> Unit,
    ) {
        if (busy != null) return
        busy = loading
        notice = null
        scope.launch {
            try {
                action()
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: SignInRequired) {
                resetAccount()
                notice = Notice("Сеанс входа истёк. Войдите снова. Тренировки доступны в истории.")
            } catch (failure: Exception) {
                val hint = if (screen == Screen.REVIEW && records == null) RELOAD_HINT else recovery
                notice = Notice(messageFor(failure, hint))
            } finally {
                refreshing = false
                busy = null
            }
        }
    }

    private fun messageFor(failure: Exception, recovery: String): String = when (failure) {
        is HttpRequestTimeoutException -> "Сервер отвечает слишком долго. $recovery"
        is SerializationException -> "Сервер прислал неожиданный ответ. $recovery"
        is ApiFailure -> when (failure.status) {
            401 -> "Проверьте email и пароль."
            403 -> "Действие недоступно для этого аккаунта."
            404 -> if (user == null) "API не найдено. Проверьте адрес сервера." else
                "${failure.problem?.detail ?: "Данные пока недоступны."} $recovery"
            409 -> if (user == null && register) "Этот email уже используется. Войдите или укажите другой адрес." else
                "${failure.problem?.detail ?: "Данные изменились."} $recovery"
            in 500..599 -> "Сервер временно недоступен. $recovery"
            else -> failure.problem?.detail ?: "Сервер отклонил запрос. $recovery"
        }
        else -> "Не удалось связаться с сервером. $recovery"
    }

    fun close() {
        scope.cancel()
        api.close()
    }
}

internal fun serverUrl(raw: String): String? {
    val candidate = raw.trim().trimEnd('/')
    if (!candidate.startsWith("http://") && !candidate.startsWith("https://")) return null
    if (candidate.any { it.isWhitespace() || it in "?#\\" }) return null
    val parsed = runCatching { Url(candidate) }.getOrNull() ?: return null
    if (parsed.protocol !in setOf(URLProtocol.HTTP, URLProtocol.HTTPS) ||
        parsed.host.isBlank() || parsed.user != null || parsed.password != null
    ) return null
    return if (candidate.endsWith("/api/v1")) candidate else "$candidate/api/v1"
}
