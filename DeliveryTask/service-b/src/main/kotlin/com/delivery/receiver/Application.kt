package com.delivery.receiver

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.api.common.AttributeKey
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.metrics.LongCounter
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

private val logger = LoggerFactory.getLogger("delivery-receiver")

fun main() {
    val scenario = (System.getenv("SCENARIO") ?: "1").toInt()

    val meter = GlobalOpenTelemetry.getMeter("delivery-receiver")
    val receivedCounter: LongCounter = meter.counterBuilder("delivery_messages_received").build()

    val processedMessages = ConcurrentHashMap<String, String>()

    logger.info("Starting delivery-receiver: scenario=$scenario")

    embeddedServer(Netty, port = 8080) {
        routing {
            post("/api/message") {
                val messageId = call.request.headers["X-Message-Id"]
                if (messageId == null) {
                    call.respondText("Missing X-Message-Id header", status = HttpStatusCode.BadRequest)
                    return@post
                }

                when (scenario) {
                    3 -> {
                        if (processedMessages.putIfAbsent(messageId, "processed") == null) {
                            // это первый раз
                            receivedCounter.add(
                                1,
                                Attributes.of(AttributeKey.stringKey("message_id"), messageId)
                            )
                        } else {
                            logger.debug("Duplicate message ignored: {}", messageId)
                        }
                        call.respondText("OK")

                    }
                    else -> {
                        if (scenario == 1) {
                            if (Random.nextDouble() < 0.3) {
                                logger.warn("Simulated packet loss for {}", messageId)
                                return@post  // не отвечаем вообще
                            }
                        }

                        receivedCounter.add(
                            1, Attributes.of(
                                AttributeKey.stringKey("message_id"), messageId
                            )
                        )
                        call.respondText("OK")
                    }
                }
            }
        }
    }.start(wait = true)
}
