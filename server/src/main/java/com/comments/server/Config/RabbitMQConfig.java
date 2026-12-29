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


    @Bean
    public DirectExchange notificationExchange() {

        return new DirectExchange(
                NOTIFICATION_EXCHANGE,
                true,
                false
        );//Exchange is not automatically deleted when bindings disappear
    }


    @Bean
    public Queue emailQueue() {

        return QueueBuilder
                .durable(EMAIL_QUEUE)
                .build();
    }


    @Bean
    public Binding emailBinding(
            @Qualifier("emailQueue") Queue emailQueue,
            @Qualifier("notificationExchange")
            DirectExchange notificationExchange
    ) {

        return BindingBuilder
                .bind(emailQueue)
                .to(notificationExchange) //binds queue with the exchange along with the routing key
                .with(EMAIL_ROUTING_KEY);
    }

    //RabbitMQ transports messages as bytes. It does not directly understand Java objects
    //message converter converts Java objects into JSON bytes during publishing and converts JSON back into Java objects during consumption.
    @Bean
    public MessageConverter messageConverter() {

        return new JacksonJsonMessageConverter();
    }
}