package com.comments.server.publisher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RabbitMQPublisherCallbacksTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private RabbitMQPublisherCallbacks callbacks;

    @Test
    void configureCallbacks_registersAndHandlesAckNackAndReturns() {
        callbacks.configureCallbacks();

        ArgumentCaptor<RabbitTemplate.ConfirmCallback> confirmCaptor =
                ArgumentCaptor.forClass(RabbitTemplate.ConfirmCallback.class);
        ArgumentCaptor<RabbitTemplate.ReturnsCallback> returnsCaptor =
                ArgumentCaptor.forClass(RabbitTemplate.ReturnsCallback.class);

        verify(rabbitTemplate).setConfirmCallback(confirmCaptor.capture());
        verify(rabbitTemplate).setReturnsCallback(returnsCaptor.capture());

        confirmCaptor.getValue().confirm(new CorrelationData("1-abc"), true, null);
        confirmCaptor.getValue().confirm(null, false, "NACK reason");

        MessageProperties props = new MessageProperties();
        props.setHeader("notificationId", 99L);
        Message msg = new Message(new byte[0], props);
        returnsCaptor.getValue().returnedMessage(
                new ReturnedMessage(msg, 312, "NO_ROUTE", "ex", "rk")
        );
    }
}
