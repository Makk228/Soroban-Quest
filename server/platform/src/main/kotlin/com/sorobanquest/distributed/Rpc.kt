package com.sorobanquest.distributed

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonTypeRef
import com.google.protobuf.ByteString
import com.google.protobuf.BytesValue
import com.sorobanquest.shared.error.*
import io.grpc.*
import io.grpc.protobuf.ProtoUtils
import io.grpc.stub.ClientCalls
import io.grpc.stub.ServerCalls
import io.grpc.stub.StreamObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.springframework.context.SmartLifecycle
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object Wire {
    val errorKey: Metadata.Key<String> = Metadata.Key.of("soroban-error", Metadata.ASCII_STRING_MARSHALLER)

    fun method(
        service: String,
        operation: String,
    ): MethodDescriptor<BytesValue, BytesValue> =
        MethodDescriptor
            .newBuilder<BytesValue, BytesValue>()
            .setType(MethodDescriptor.MethodType.UNARY)
            .setFullMethodName(MethodDescriptor.generateFullMethodName("soroban.v1.$service", operation))
            .setRequestMarshaller(ProtoUtils.marshaller(BytesValue.getDefaultInstance()))
            .setResponseMarshaller(ProtoUtils.marshaller(BytesValue.getDefaultInstance()))
            .build()

    fun encode(
        mapper: ObjectMapper,
        value: Any?,
    ): BytesValue = BytesValue.of(ByteString.copyFrom(mapper.writeValueAsBytes(value)))
}

data class WireError(
    val code: String,
    val message: String,
    val details: Map<String, Any?>,
)

class RpcClient(
    val mapper: ObjectMapper,
    private val channel: Channel,
    private val service: String,
) {
    inline fun <reified T> call(
        operation: String,
        payload: Any?,
        retrySafe: Boolean,
    ): T = mapper.readValue(invoke(operation, payload, retrySafe), jacksonTypeRef<T>())

    fun invoke(
        operation: String,
        payload: Any?,
        retrySafe: Boolean,
    ): ByteArray =
        runBlocking {
            suspend fun attempt(number: Int): ByteArray {
                try {
                    return ClientCalls
                        .blockingUnaryCall(
                            channel,
                            Wire.method(service, operation),
                            CallOptions.DEFAULT.withDeadlineAfter(2, TimeUnit.SECONDS),
                            Wire.encode(mapper, payload),
                        ).value
                        .toByteArray()
                } catch (e: StatusRuntimeException) {
                    val retryable = e.status.code == Status.Code.UNAVAILABLE
                    if (retrySafe && retryable && number < 3) {
                        delay(number * 100L)
                        return attempt(number + 1)
                    }
                    val raw = e.trailers?.get(Wire.errorKey)
                    if (raw != null) {
                        val error =
                            mapper.readValue(
                                java.util.Base64
                                    .getDecoder()
                                    .decode(raw),
                                WireError::class.java,
                            )
                        throw when (error.code) {
                            "VALIDATION_FAILED" -> ValidationException(error.message, error.details)
                            "UNAUTHORIZED" -> UnauthorizedException(error.message)
                            "FORBIDDEN" -> ForbiddenException(error.message)
                            "NOT_FOUND" -> NotFoundException("Ресурс", error.message)
                            "CONFLICT" -> ConflictException(error.message, error.details)
                            "RULE_VIOLATION" -> RuleViolationException(error.details["rule"].toString(), error.message, error.details)
                            else -> DependencyUnavailableException("Сервис $service недоступен", e)
                        }
                    }
                    throw DependencyUnavailableException("Сервис $service временно недоступен", e)
                }
            }
            attempt(1)
        }
}

class RpcRoutes(
    private val mapper: ObjectMapper,
    service: String,
) {
    private val builder = ServerServiceDefinition.builder("soroban.v1.$service")
    private val serviceName = service

    fun route(
        operation: String,
        action: (com.fasterxml.jackson.databind.JsonNode) -> Any?,
    ): RpcRoutes {
        builder.addMethod(
            Wire.method(serviceName, operation),
            ServerCalls.asyncUnaryCall { input: BytesValue, observer: StreamObserver<BytesValue> ->
                try {
                    val result = action(mapper.readTree(input.value.toByteArray()))
                    observer.onNext(Wire.encode(mapper, result))
                    observer.onCompleted()
                } catch (e: AppException) {
                    val trailers = Metadata()
                    trailers.put(
                        Wire.errorKey,
                        java.util.Base64.getEncoder().encodeToString(
                            mapper.writeValueAsBytes(
                                WireError(
                                    e.code.name,
                                    e.message ?: "Ошибка",
                                    e.details,
                                ),
                            ),
                        ),
                    )
                    observer.onError(Status.FAILED_PRECONDITION.withDescription(e.code.name).asRuntimeException(trailers))
                } catch (e: Exception) {
                    org.slf4j.LoggerFactory
                        .getLogger(RpcRoutes::class.java)
                        .error("RPC failed: {}", operation, e)
                    observer.onError(Status.INTERNAL.withDescription("Внутренняя ошибка сервиса").asRuntimeException())
                }
            },
        )
        return this
    }

    fun build(): ServerServiceDefinition = builder.build()
}

class GrpcLifecycle(
    private val server: Server,
) : SmartLifecycle {
    private val running = AtomicBoolean(false)

    override fun start() {
        server.start()
        running.set(true)
    }

    override fun stop() {
        server.shutdown()
        if (!server.awaitTermination(25, TimeUnit.SECONDS)) server.shutdownNow()
        running.set(false)
    }

    override fun isRunning(): Boolean = running.get()

    override fun getPhase(): Int = Int.MAX_VALUE
}
