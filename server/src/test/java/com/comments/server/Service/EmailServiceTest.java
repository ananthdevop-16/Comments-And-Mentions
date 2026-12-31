package com.comments.server.Service;

import com.comments.server.dto.RenderEmail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender javaMailSender;

    @InjectMocks
    private EmailService emailService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailService, "fromAddress", "noreply@comments.local");
    }

    @Test
    void sendEmail_validInput_sendsSimpleMailMessage() {
        RenderEmail rendered = new RenderEmail("You were mentioned", "Hello @bob");

        emailService.sendEmail("bob@example.com", rendered);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(javaMailSender).send(captor.capture());

        SimpleMailMessage msg = captor.getValue();
        assertThat(msg.getFrom()).isEqualTo("noreply@comments.local");
        assertThat(msg.getTo()).containsExactly("bob@example.com");
        assertThat(msg.getSubject()).isEqualTo("You were mentioned");
        assertThat(msg.getText()).isEqualTo("Hello @bob");
    }

    @Test
    void sendEmail_mailSenderThrows_propagatesException() {
        RenderEmail rendered = new RenderEmail("Subject", "Body");
        doThrow(new MailSendException("SMTP down")).when(javaMailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> emailService.sendEmail("bob@example.com", rendered))
                .isInstanceOf(MailSendException.class);
    }
}
