package com.sorobanquest.distributed

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.sorobanquest.identity.api.*
import com.sorobanquest.leaderboard.api.*
import com.sorobanquest.progression.api.*
import com.sorobanquest.shared.model.*
import com.sorobanquest.training.api.*
import java.util.UUID

fun JsonNode.userId(): UserId = UserId(UUID.fromString(get("userId").asText()))

fun JsonNode.sessionId(): SessionId = SessionId(UUID.fromString(get("sessionId").asText()))

fun JsonNode.scalarUserId(): UserId = UserId(UUID.fromString(asText()))

object ServiceRoutes {
    fun identity(
        mapper: ObjectMapper,
        auth: AuthenticationService,
        users: UserDirectory,
        verifier: AccessTokenVerifier,
    ) = RpcRoutes(mapper, "Identity")
        .route("Register") { auth.register(mapper.treeToValue(it, RegisterUserCommand::class.java)) }
        .route("Login") { auth.login(mapper.treeToValue(it, LoginCommand::class.java)) }
        .route("Refresh") { auth.refresh(it.asText()) }
        .route("Logout") {
            auth.logout(it.asText())
            true
        }.route("Verify") { verifier.verify(it.asText()) }
        .route("FindUser") { users.findById(it.scalarUserId()) }
        .route("FindUsers") { users.findAllByIds(it.map { node -> node.scalarUserId() }).values.toList() }
        .build()

    fun training(
        mapper: ObjectMapper,
        service: TrainingService,
    ) = RpcRoutes(mapper, "Training")
        .route("ListDrills") { service.listDrills() }
        .route("Start") { service.startSession(mapper.treeToValue(it, StartSessionCommand::class.java)) }
        .route("Answer") { service.submitAnswer(mapper.treeToValue(it, SubmitAnswerCommand::class.java)) }
        .route("Get") { service.getSession(it.userId(), it.sessionId()) }
        .route("Answers") { service.listAnswers(it.userId(), it.sessionId()) }
        .route("Abandon") { service.abandonSession(it.userId(), it.sessionId()) }
        .route("History") { service.history(it.userId(), PageRequest(it["page"].asInt(), it["size"].asInt())) }
        .build()

    fun progression(
        mapper: ObjectMapper,
        service: ProgressionService,
    ) = RpcRoutes(mapper, "Progression")
        .route("Profile") { service.profile(it.scalarUserId()) }
        .route("Achievements") { service.achievements(it.scalarUserId()) }
        .route("Skills") { service.skills(it.scalarUserId()) }
        .route("Days") { service.recentDays(it.userId(), it["days"].asInt()) }
        .route("Goal") { service.updateDailyGoal(it.userId(), it["xp"].asInt()) }
        .build()

    fun leaderboard(
        mapper: ObjectMapper,
        service: LeaderboardService,
    ) = RpcRoutes(mapper, "Leaderboard")
        .route("Top") {
            service.top(
                LeaderboardPeriod.valueOf(it["period"].asText()),
                it["limit"].asInt(),
                it["viewer"]
                    ?.takeUnless { n ->
                        n.isNull
                    }?.scalarUserId(),
            )
        }.build()
}
