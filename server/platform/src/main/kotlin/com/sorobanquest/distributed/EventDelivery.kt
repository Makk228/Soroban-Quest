package com.sorobanquest.distributed

import com.fasterxml.jackson.databind.ObjectMapper
import com.sorobanquest.identity.api.UserRegistered
import com.sorobanquest.progression.api.XpAwarded
import com.sorobanquest.shared.event.*
import com.sorobanquest.training.api.TrainingSessionCompleted
import kotlinx.coroutines.*
import org.apache.kafka.clients.admin.AdminClient
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.TopicPartition
import org.springframework.context.SmartLifecycle
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

const val EVENT_TOPIC = "soroban.events.v1"

data class EventEnvelope(
    val id: String,
    val type: String,
    val aggregateId: String,
    val payload: String,
)

class OutboxPublisher(
    private val jdbc: JdbcTemplate,
    private val mapper: ObjectMapper,
) : DomainEventPublisher {
    override fun publish(event: DomainEvent) {
        val aggregateId =
            when (event) {
                is UserRegistered -> event.userId.toString()
                is TrainingSessionCompleted -> event.userId.toString()
                is XpAwarded -> event.userId.toString()
                else -> error("Unknown domain event")
            }
        val envelope =
            EventEnvelope(UUID.randomUUID().toString(), event.javaClass.simpleName, aggregateId, mapper.writeValueAsString(event))
        jdbc.update(
            "insert into delivery.outbox(id, aggregate_id, payload) values (?, ?, ?)",
            UUID.fromString(envelope.id),
            aggregateId,
            mapper.writeValueAsString(envelope),
        )
    }
}

class EventDelivery(
    private val role: String,
    private val brokers: String,
    private val jdbc: JdbcTemplate,
    private val transactions: TransactionTemplate,
    private val mapper: ObjectMapper,
    private val handlers: List<DomainEventHandler<*>>,
) : SmartLifecycle {
    private val log = org.slf4j.LoggerFactory.getLogger(EventDelivery::class.java)
    private val running = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val attempts = ConcurrentHashMap<String, Int>()
    private val producer =
        KafkaProducer<String, String>(
            mapOf(
                "bootstrap.servers" to brokers,
                "key.serializer" to "org.apache.kafka.common.serialization.StringSerializer",
                "value.serializer" to "org.apache.kafka.common.serialization.StringSerializer",
                "acks" to "all",
                "enable.idempotence" to true,
                "request.timeout.ms" to 3000,
                "delivery.timeout.ms" to 10000,
                "max.block.ms" to 5000,
            ),
        )

    override fun start() {
        running.set(true)
        scope.launch {
            while (isActive) {
                try {
                    AdminClient
                        .create(
                            mapOf("bootstrap.servers" to brokers, "request.timeout.ms" to 3000, "default.api.timeout.ms" to 5000),
                        ).use { admin ->
                            val existing = admin.listTopics().names().get(5, TimeUnit.SECONDS)
                            val missing = listOf(EVENT_TOPIC, "$EVENT_TOPIC.DLT").filterNot { it in existing }
                            if (missing.isNotEmpty()) {
                                admin
                                    .createTopics(
                                        missing.map { NewTopic(it, 3, 1.toShort()) },
                                    ).all()
                                    .get(5, TimeUnit.SECONDS)
                            }
                        }
                    break
                } catch (e: Exception) {
                    log.warn("Kafka not ready: {}", e.message)
                    delay(1000)
                }
            }
            launch { relay() }
            if (handlers.isNotEmpty()) launch { consume() }
        }
    }

    private suspend fun relay() {
        while (currentCoroutineContext().isActive) {
            try {
                transactions.executeWithoutResult {
                    val rows =
                        jdbc.queryForList(
                            "select id, aggregate_id, payload from delivery.outbox order by created_at, id limit 20 for update skip locked",
                        )
                    rows.forEach { row ->
                        producer
                            .send(
                                ProducerRecord(EVENT_TOPIC, row["aggregate_id"].toString(), row["payload"].toString()),
                            ).get(10, TimeUnit.SECONDS)
                        jdbc.update("delete from delivery.outbox where id = ?", row["id"])
                    }
                }
            } catch (e: Exception) {
                log.warn("Outbox retained for retry: {}", e.message)
            }
            delay(300)
        }
    }

    private suspend fun consume() {
        KafkaConsumer<String, String>(
            mapOf(
                "bootstrap.servers" to brokers,
                "group.id" to "soroban-$role-v1",
                "enable.auto.commit" to false,
                "auto.offset.reset" to "earliest",
                "key.deserializer" to "org.apache.kafka.common.serialization.StringDeserializer",
                "value.deserializer" to "org.apache.kafka.common.serialization.StringDeserializer",
                "max.poll.records" to 1,
                "default.api.timeout.ms" to 5000,
            ),
        ).use { consumer ->
            consumer.subscribe(listOf(EVENT_TOPIC))
            while (currentCoroutineContext().isActive) {
                try {
                    consumer.poll(Duration.ofMillis(300)).forEach { record ->
                        val key = "${record.partition()}:${record.offset()}"
                        try {
                            val envelope = mapper.readValue(record.value(), EventEnvelope::class.java)
                            val eventClass =
                                when (envelope.type) {
                                    "UserRegistered" -> UserRegistered::class.java
                                    "TrainingSessionCompleted" -> TrainingSessionCompleted::class.java
                                    "XpAwarded" -> XpAwarded::class.java
                                    else -> error("Unknown event type: ${envelope.type}")
                                }
                            val event = mapper.readValue(envelope.payload, eventClass)
                            transactions.executeWithoutResult {
                                val fresh =
                                    jdbc.update(
                                        "insert into delivery.inbox(event_id) values (?) on conflict do nothing",
                                        UUID.fromString(envelope.id),
                                    ) ==
                                        1
                                if (fresh) {
                                    handlers.filter { it.eventType.isInstance(event) }.forEach { handler ->
                                        @Suppress("UNCHECKED_CAST")
                                        (handler as DomainEventHandler<DomainEvent>).handle(event)
                                    }
                                }
                            }
                            consumer.commitSync()
                            attempts.remove(key)
                        } catch (e: Exception) {
                            val count = attempts.merge(key, 1, Int::plus) ?: 1
                            if (count >= 3) {
                                val dead = ProducerRecord<String, String>("$EVENT_TOPIC.DLT", record.key(), record.value())
                                dead.headers().add("consumer", role.toByteArray()).add("failure", e.javaClass.name.toByteArray())
                                try {
                                    producer.send(dead).get(10, TimeUnit.SECONDS)
                                    consumer.commitSync()
                                    attempts.remove(key)
                                    log.error("Event moved to DLT: {}", key, e)
                                } catch (publishFailure: Exception) {
                                    consumer.seek(TopicPartition(record.topic(), record.partition()), record.offset())
                                    log.warn("DLT unavailable; will retry", publishFailure)
                                }
                            } else {
                                consumer.seek(TopicPartition(record.topic(), record.partition()), record.offset())
                                log.warn("Retry event {} attempt {}", key, count, e)
                            }
                            delay(300L * count.coerceAtMost(3))
                        }
                    }
                } catch (e: Exception) {
                    log.warn("Consumer will reconnect: {}", e.message)
                    delay(1000)
                }
            }
        }
    }

    override fun stop() {
        scope.cancel()
        runBlocking { withTimeoutOrNull(25000) { scope.coroutineContext[Job]?.join() } }
        producer.close(Duration.ofSeconds(5))
        running.set(false)
    }

    override fun isRunning(): Boolean = running.get()

    override fun getPhase(): Int = Int.MAX_VALUE - 100
}
