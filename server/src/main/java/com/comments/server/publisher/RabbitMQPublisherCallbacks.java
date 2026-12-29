package com.comments.server.publisher;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RabbitMQPublisherCallbacks {

    private final RabbitTemplate rabbitTemplate;

    @PostConstruct
    public void configureCallbacks() {

        rabbitTemplate.setConfirmCallback(
                (correlationData, ack, cause) -> {

                    String correlationId =
                            correlationData == null
                                    ? "unknown"
                                    : correlationData.getId();

                    if (ack) {

                        log.debug(
                                "RabbitMQ publisher ACK. Correlation ID: {}",
                                correlationId
                        );

                    } else {

                        log.error(
                                "RabbitMQ publisher NACK. "
                                        + "Correlation ID: {}, Cause: {}",
                                correlationId,
                                cause
                        );
                    }
                }
        );

        rabbitTemplate.setReturnsCallback(
                returned -> {

                    Object notificationId =
                            returned.getMessage()
                                    .getMessageProperties()
                                    .getHeaders()
                                    .get("notificationId");

                    log.error(
                            "RabbitMQ returned notification {}. "
                                    + "Exchange: {}, Routing key: {}, "
                                    + "Reply code: {}, Reply text: {}",
                            notificationId,
                            returned.getExchange(),
                            returned.getRoutingKey(),
                            returned.getReplyCode(),
                            returned.getReplyText()
                    );
                }
        );
    }
}