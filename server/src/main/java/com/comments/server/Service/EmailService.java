package com.comments.server.Service;

import com.comments.server.dto.RenderEmail;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender javaMailSender;

    @Value("${app.mail.from}")
    private String fromAddress;

    public void sendEmail(
            String recipientEmail,
            RenderEmail renderedEmail
    ) {

        SimpleMailMessage message =
                new SimpleMailMessage();

        message.setFrom(fromAddress);

        message.setTo(recipientEmail);

        message.setSubject(renderedEmail.subject());

        message.setText(renderedEmail.body());

        javaMailSender.send(message);
    }
}