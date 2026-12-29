package com.comments.server.Config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String NOTIFICATION_EXCHANGE =
            "notification.exchange";

    public static final String EMAIL_QUEUE =
            "notification.email.queue";

    public static final String EMAIL_ROUTING_KEY =
            "notification.email";


    public static final String RETRY_EXCHANGE =
            "notification.retry.exchange";

    public static final String EMAIL_RETRY_QUEUE =
            "notification.email.retry.queue";

    public static final String EMAIL_RETRY_ROUTING_KEY =
            "notification.email.retry";

    public static final int RETRY_DELAY_MS = 30_000;


    @Bean
    public DirectExchange notificationExchange() {

        return new DirectExchange(
                NOTIFICATION_EXCHANGE,
                true,
                false
        );
    }


    @Bean
    public Queue emailQueue() {

        return QueueBuilder
                .durable(EMAIL_QUEUE)
                .build();
    }


    @Bean
    public Binding emailBinding(
            @Qualifier("emailQueue")
            Queue emailQueue,

            @Qualifier("notificationExchange")
            DirectExchange notificationExchange
    ) {

        return BindingBuilder
                .bind(emailQueue)
                .to(notificationExchange)
                .with(EMAIL_ROUTING_KEY);
    }


    @Bean
    public DirectExchange retryExchange() {

        return new DirectExchange(
                RETRY_EXCHANGE,
                true,
                false
        );
    }


    @Bean
    public Queue emailRetryQueue() {

        return QueueBuilder
                .durable(EMAIL_RETRY_QUEUE)
                .ttl(RETRY_DELAY_MS)
                .deadLetterExchange(NOTIFICATION_EXCHANGE)
                .deadLetterRoutingKey(EMAIL_ROUTING_KEY)
                .build();
    }


    @Bean
    public Binding emailRetryBinding(
            @Qualifier("emailRetryQueue")
            Queue emailRetryQueue,

            @Qualifier("retryExchange")
            DirectExchange retryExchange
    ) {

        return BindingBuilder
                .bind(emailRetryQueue)
                .to(retryExchange)
                .with(EMAIL_RETRY_ROUTING_KEY);
    }


    @Bean
    public MessageConverter messageConverter() {

        return new JacksonJsonMessageConverter();
    }
}