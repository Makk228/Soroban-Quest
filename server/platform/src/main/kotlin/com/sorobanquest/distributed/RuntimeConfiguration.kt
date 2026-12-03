package com.sorobanquest.distributed

import com.fasterxml.jackson.databind.ObjectMapper
import com.sorobanquest.identity.api.*
import com.sorobanquest.identity.internal.config.IdentityModuleConfiguration
import com.sorobanquest.leaderboard.api.*
import com.sorobanquest.leaderboard.internal.config.LeaderboardModuleConfiguration
import com.sorobanquest.progression.api.*
import com.sorobanquest.progression.internal.config.ProgressionModuleConfiguration
import com.sorobanquest.shared.event.*
import com.sorobanquest.shared.id.*
import com.sorobanquest.shared.tx.TransactionRunner
import com.sorobanquest.training.api.*
import com.sorobanquest.training.internal.config.TrainingModuleConfiguration
import io.grpc.ManagedChannelBuilder
import io.grpc.ServerBuilder
import io.grpc.ServerServiceDefinition
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.*
import org.springframework.core.env.Environment
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.util.concurrent.TimeUnit

@Configuration(proxyBeanMethods = false)
class SharedRuntimeConfiguration {
    @Bean fun clock(): Clock = Clock.systemUTC()

    @Bean fun ids(): IdGenerator = RandomIdGenerator

    @Bean fun connections(
        env: Environment,
        mapper: ObjectMapper,
    ): RpcConnections = RpcConnections(env, mapper)
}

class RpcConnections(
    private val env: Environment,
    private val mapper: ObjectMapper,
) : AutoCloseable {
    private val channels = java.util.concurrent.ConcurrentHashMap<String, io.grpc.ManagedChannel>()

    fun client(service: String): RpcClient {
        val channel =
            channels.computeIfAbsent(service) {
                ManagedChannelBuilder
                    .forTarget(env.getProperty("soroban.rpc.${service.lowercase()}", "${service.lowercase()}:9090"))
                    .usePlaintext()
                    .build()
            }
        return RpcClient(mapper, channel, service)
    }

    override fun close() {
        channels.values.forEach { it.shutdown() }
        channels.values.forEach { if (!it.awaitTermination(5, TimeUnit.SECONDS)) it.shutdownNow() }
    }
}

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = ["soroban.worker"], havingValue = "true")
class WorkerRuntimeConfiguration {
    @Bean fun transactions(manager: PlatformTransactionManager): TransactionRunner =
        object : TransactionRunner {
            private val template = TransactionTemplate(manager)

            override fun <T> required(block: () -> T): T = template.execute { block() } ?: error("Transaction returned null")
        }

    @Bean fun namedJdbc(jdbc: JdbcTemplate) = NamedParameterJdbcTemplate(jdbc)

    @Bean fun publisher(
        jdbc: JdbcTemplate,
        mapper: ObjectMapper,
    ): DomainEventPublisher = OutboxPublisher(jdbc, mapper)

    @Bean fun delivery(
        env: Environment,
        jdbc: JdbcTemplate,
        manager: PlatformTransactionManager,
        mapper: ObjectMapper,
        handlers: ObjectProvider<DomainEventHandler<*>>,
    ) = EventDelivery(
        env.getRequiredProperty("soroban.role"),
        env.getRequiredProperty("soroban.kafka"),
        jdbc,
        TransactionTemplate(manager),
        mapper,
        handlers.orderedStream().toList(),
    )

    @Bean fun grpc(
        env: Environment,
        route: ServerServiceDefinition,
    ) = GrpcLifecycle(ServerBuilder.forPort(env.getProperty("soroban.grpc-port", Int::class.java, 9090)).addService(route).build())
}

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = ["soroban.role"], havingValue = "identity")
@Import(IdentityModuleConfiguration::class)
class IdentityRuntimeConfiguration {
    @Bean fun identityRoutes(
        mapper: ObjectMapper,
        auth: AuthenticationService,
        users: UserDirectory,
        verifier: AccessTokenVerifier,
    ) = ServiceRoutes.identity(mapper, auth, users, verifier)
}

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = ["soroban.role"], havingValue = "training")
@Import(TrainingModuleConfiguration::class)
class TrainingRuntimeConfiguration {
    @Bean fun trainingRoutes(
        mapper: ObjectMapper,
        service: TrainingService,
    ) = ServiceRoutes.training(mapper, service)
}

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = ["soroban.role"], havingValue = "progression")
@Import(ProgressionModuleConfiguration::class)
class ProgressionRuntimeConfiguration {
    @Bean fun progressionRoutes(
        mapper: ObjectMapper,
        service: ProgressionService,
    ) = ServiceRoutes.progression(mapper, service)
}

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = ["soroban.role"], havingValue = "leaderboard")
@Import(LeaderboardModuleConfiguration::class)
class LeaderboardRuntimeConfiguration {
    @Bean fun remoteUsers(connections: RpcConnections): UserDirectory = RemoteIdentity(connections.client("Identity"))

    @Bean fun leaderboardRoutes(
        mapper: ObjectMapper,
        service: LeaderboardService,
    ) = ServiceRoutes.leaderboard(mapper, service)
}

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = ["soroban.role"], havingValue = "gateway")
@ComponentScan(basePackages = ["com.sorobanquest.api.rest"])
class GatewayRuntimeConfiguration {
    @Bean fun identity(connections: RpcConnections) = RemoteIdentity(connections.client("Identity"))

    @Bean fun training(connections: RpcConnections): TrainingService = RemoteTraining(connections.client("Training"))

    @Bean fun progression(connections: RpcConnections): ProgressionService = RemoteProgression(connections.client("Progression"))

    @Bean fun leaderboard(connections: RpcConnections): LeaderboardService = RemoteLeaderboard(connections.client("Leaderboard"))
}
