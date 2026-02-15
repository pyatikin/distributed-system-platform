package com.delivery.sender

import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.metrics.LongCounter
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory
import java.util.UUID

private val logger = LoggerFactory.getLogger("delivery-sender")

fun main() {
    val serviceBUrl = System.getenv("SERVICE_B_URL") ?: "http://localhost:8081"
    val scenario = (System.getenv("SCENARIO") ?: "1").toInt()

    val meter = GlobalOpenTelemetry.getMeter("delivery-sender")
    val sentCounter: LongCounter = meter.counterBuilder("delivery_messages_sent").build()

    val httpClient = HttpClient(CIO) {
        engine {
            requestTimeout = 2000
            endpoint {
                connectTimeout = 15000
            }
        }
    }

    logger.info("Starting delivery-sender: scenario=$scenario, serviceBUrl=$serviceBUrl")

    embeddedServer(Netty, port = 8080) {
        routing {
            post("/api/message") {
                val messageId = UUID.randomUUID().toString()

                sentCounter.add(
                    1, Attributes.of(
                        AttributeKey.stringKey("message_id"), messageId
                    )
                )

                when (scenario) {
                    1 -> sendAtMostOnce(httpClient, serviceBUrl, messageId)
                    2, 3 -> sendAtLeastOnce(httpClient, serviceBUrl, messageId)
                    else -> sendAtMostOnce(httpClient, serviceBUrl, messageId)
                }

                call.respondText("OK", status = HttpStatusCode.OK)
            }
        }
    }.start(wait = true)
}

private suspend fun sendAtMostOnce(client: HttpClient, serviceBUrl: String, messageId: String) {
    try {
        client.post("$serviceBUrl/api/message") {
            header("X-Message-Id", messageId)
        }
    } catch (e: Exception) {
        logger.warn("Failed to send message {}: {}", messageId, e.message)
    }
}

private suspend fun sendAtLeastOnce(client: HttpClient, serviceBUrl: String, messageId: String) {
    val maxRetries = 3
    for (attempt in 0..maxRetries) {
        try {
            val response = client.post("$serviceBUrl/api/message") {
                header("X-Message-Id", messageId)
            }
            if (response.status.value in 200..299) {
                return
            }
            logger.warn("Attempt {} for message {} got status {}", attempt, messageId, response.status)
        } catch (e: Exception) {
            logger.warn("Attempt {} for message {} failed: {}", attempt, messageId, e.message)
        }
        if (attempt < maxRetries) {
            delay(1000)
        }
    }
    logger.error("All retries exhausted for message {}", messageId)
}
