package com.sorobanquest.mobile

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable internal data class Credentials(val email: String, val password: String)
@Serializable internal data class Registration(val email: String, val displayName: String, val password: String)
@Serializable internal data class RefreshToken(val refreshToken: String)
@Serializable internal data class Tokens(val accessToken: String, val refreshToken: String, val user: User)
@Serializable internal data class User(val displayName: String, val email: String)
@Serializable internal data class Problem(val code: String? = null, val detail: String? = null)

@Serializable internal data class Drill(
    val kind: String,
    val title: String,
    val description: String,
    val minDifficulty: Int,
    val maxDifficulty: Int,
    val recommendedTaskCount: Int,
)

@Serializable internal data class StartSession(val kind: String, val difficulty: Int, val taskCount: Int)
@Serializable internal data class SubmitAnswer(val taskIndex: Int, val answer: Long, val elapsedMs: Long)

@Serializable internal data class Session(
    val sessionId: String,
    val kind: String,
    val difficulty: Int,
    val status: SessionStatus,
    val taskCount: Int,
    val answeredCount: Int,
    val correctCount: Int,
    val accuracy: Double,
    val score: Int,
    val bestCombo: Int,
    val startedAt: String,
    val currentTask: Task? = null,
)

@Serializable internal enum class SessionStatus(val title: String) {
    IN_PROGRESS("В процессе"), COMPLETED("Завершена"), ABANDONED("Прервана"),
}

@Serializable internal data class Task(val index: Int, val prompt: Prompt, val timeLimitMs: Long)

@Serializable internal sealed interface Prompt {
    @Serializable @SerialName("SEQUENCE")
    data class Sequence(val numbers: List<Int>, val flashIntervalMs: Int) : Prompt

    @Serializable @SerialName("BINARY")
    data class Binary(val left: Int, val right: Int, val operator: String) : Prompt
}

@Serializable internal data class AnswerResult(
    val correct: Boolean,
    val givenAnswer: Long,
    val expectedAnswer: Long,
    val awardedPoints: Int,
    val session: Session,
)

@Serializable internal data class AnswerRecord(
    val taskIndex: Int,
    val givenAnswer: Long,
    val expectedAnswer: Long,
    val correct: Boolean,
    val elapsedMs: Int,
    val awardedPoints: Int,
)

@Serializable internal data class HistoryPage(val items: List<Session>, val totalPages: Int)

@Serializable internal data class Profile(
    val displayName: String,
    val level: Int,
    val totalXp: Long,
    val currentStreakDays: Int,
    val totalSessions: Int,
    val accuracy: Double,
    val dailyGoalXp: Int,
    val todayXp: Int,
)

@Serializable internal data class Goal(val dailyGoalXp: Int)

@Serializable internal data class Achievement(
    val title: String,
    val description: String,
    val unlocked: Boolean,
)

@Serializable internal data class Ranking(val entries: List<RankEntry>, val viewerEntry: RankEntry? = null)
@Serializable internal data class RankEntry(
    val rank: Int,
    val displayName: String,
    val xp: Long,
    val currentUser: Boolean,
)

internal enum class Period(val title: String) { WEEKLY("За неделю"), ALL_TIME("За всё время") }

internal fun drillTitle(kind: String): String = when (kind) {
    "FLASH_ANZAN" -> "Флеш-анзан"
    "ADD_SUB_CHAIN" -> "Сложение и вычитание"
    "MULTIPLICATION" -> "Умножение"
    "DIVISION" -> "Деление"
    "MIXED" -> "Смешанная тренировка"
    else -> kind
}
