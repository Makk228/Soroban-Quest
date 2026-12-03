package com.sorobanquest.distributed

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.sorobanquest.shared.error.DependencyUnavailableException
import com.sorobanquest.shared.error.ValidationException
import io.grpc.ManagedChannelBuilder
import io.grpc.ServerBuilder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class RpcTest {
    private val mapper = jacksonObjectMapper()

    @Test
    fun `real grpc round trip preserves results and domain errors`() {
        val routes =
            RpcRoutes(mapper, "Test")
                .route("Echo") { mapOf("value" to it["value"].asInt()) }
                .route("Invalid") { throw ValidationException("invalid", mapOf("field" to "value")) }
                .build()
        val server =
            ServerBuilder
                .forPort(0)
                .addService(routes)
                .build()
                .start()
        val channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.port).usePlaintext().build()
        try {
            val client = RpcClient(mapper, channel, "Test")
            assertThat(client.call<Map<String, Int>>("Echo", mapOf("value" to 42), true)).containsEntry("value", 42)
            assertThatThrownBy { client.invoke("Invalid", emptyMap<String, String>(), false) }.isInstanceOf(ValidationException::class.java)
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun `unavailable service is translated to dependency failure within bounded time`() {
        val socket = java.net.ServerSocket(0)
        val port = socket.localPort
        socket.close()
        val channel = ManagedChannelBuilder.forAddress("127.0.0.1", port).usePlaintext().build()
        try {
            val started = System.nanoTime()
            assertThatThrownBy { RpcClient(mapper, channel, "Missing").invoke("Read", emptyMap<String, String>(), true) }
                .isInstanceOf(DependencyUnavailableException::class.java)
            assertThat(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started)).isLessThan(8)
        } finally {
            channel.shutdownNow()
        }
    }

    @Test
    fun `non idempotent write is never retried`() {
        val calls = AtomicInteger()
        val method = Wire.method("Test", "Write")
        val server =
            ServerBuilder
                .forPort(0)
                .addService(
                    io.grpc.ServerServiceDefinition
                        .builder("soroban.v1.Test")
                        .addMethod(
                            method,
                            io.grpc.stub.ServerCalls.asyncUnaryCall {
                                _: com.google.protobuf.BytesValue,
                                observer: io.grpc.stub.StreamObserver<com.google.protobuf.BytesValue>,
                                ->
                                calls.incrementAndGet()
                                observer.onError(
                                    io.grpc.Status.UNAVAILABLE
                                        .asRuntimeException(),
                                )
                            },
                        ).build(),
                ).build()
                .start()
        val channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.port).usePlaintext().build()
        try {
            assertThatThrownBy {
                RpcClient(mapper, channel, "Test").invoke("Write", emptyMap<String, String>(), false)
            }.isInstanceOf(DependencyUnavailableException::class.java)
            assertThat(calls.get()).isEqualTo(1)
        } finally {
            channel.shutdownNow()
            server.shutdownNow()
        }
    }
}
