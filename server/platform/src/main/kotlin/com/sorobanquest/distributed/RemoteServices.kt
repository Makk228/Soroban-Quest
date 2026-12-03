package com.sorobanquest.distributed

import com.sorobanquest.identity.api.*
import com.sorobanquest.leaderboard.api.*
import com.sorobanquest.progression.api.*
import com.sorobanquest.shared.model.*
import com.sorobanquest.training.api.*

class RemoteIdentity(
    private val rpc: RpcClient,
) : AuthenticationService,
    UserDirectory,
    AccessTokenVerifier {
    override fun register(command: RegisterUserCommand): AuthTokens = rpc.call("Register", command, false)

    override fun login(command: LoginCommand): AuthTokens = rpc.call("Login", command, false)

    override fun refresh(refreshToken: String): AuthTokens = rpc.call("Refresh", refreshToken, false)

    override fun logout(refreshToken: String) {
        rpc.invoke("Logout", refreshToken, false)
    }

    override fun verify(accessToken: String): AuthenticatedUser = rpc.call("Verify", accessToken, true)

    override fun findById(id: UserId): UserSummary? = rpc.call("FindUser", id.toString(), true)

    override fun findAllByIds(ids: Collection<UserId>): Map<UserId, UserSummary> =
        rpc.call<List<UserSummary>>("FindUsers", ids.map { it.toString() }, true).associateBy { it.id }
}

class RemoteTraining(
    private val rpc: RpcClient,
) : TrainingService {
    override fun listDrills(): List<DrillDescriptor> = rpc.call("ListDrills", emptyMap<String, String>(), true)

    override fun startSession(command: StartSessionCommand): SessionView = rpc.call("Start", command, false)

    override fun submitAnswer(command: SubmitAnswerCommand): AnswerResult = rpc.call("Answer", command, true)

    override fun getSession(
        userId: UserId,
        sessionId: SessionId,
    ): SessionView = rpc.call("Get", ids(userId, sessionId), true)

    override fun listAnswers(
        userId: UserId,
        sessionId: SessionId,
    ): List<AnswerRecord> = rpc.call("Answers", ids(userId, sessionId), true)

    override fun abandonSession(
        userId: UserId,
        sessionId: SessionId,
    ): SessionView = rpc.call("Abandon", ids(userId, sessionId), false)

    override fun history(
        userId: UserId,
        pageRequest: PageRequest,
    ): Page<SessionSummary> =
        rpc.call("History", mapOf("userId" to userId.toString(), "page" to pageRequest.page, "size" to pageRequest.size), true)

    private fun ids(
        userId: UserId,
        sessionId: SessionId,
    ) = mapOf("userId" to userId.toString(), "sessionId" to sessionId.toString())
}

class RemoteProgression(
    private val rpc: RpcClient,
) : ProgressionService {
    override fun profile(userId: UserId): LearnerProfileView = rpc.call("Profile", userId.toString(), true)

    override fun achievements(userId: UserId): List<AchievementView> = rpc.call("Achievements", userId.toString(), true)

    override fun skills(userId: UserId): List<SkillMasteryView> = rpc.call("Skills", userId.toString(), true)

    override fun recentDays(
        userId: UserId,
        days: Int,
    ): List<DailyProgressView> =
        rpc.call(
            "Days",
            mapOf(
                "userId" to userId.toString(),
                "days" to days,
            ),
            true,
        )

    override fun updateDailyGoal(
        userId: UserId,
        dailyGoalXp: Int,
    ): LearnerProfileView = rpc.call("Goal", mapOf("userId" to userId.toString(), "xp" to dailyGoalXp), false)
}

class RemoteLeaderboard(
    private val rpc: RpcClient,
) : LeaderboardService {
    override fun top(
        period: LeaderboardPeriod,
        limit: Int,
        viewer: UserId?,
    ): LeaderboardView = rpc.call("Top", mapOf("period" to period.name, "limit" to limit, "viewer" to viewer?.toString()), true)
}
