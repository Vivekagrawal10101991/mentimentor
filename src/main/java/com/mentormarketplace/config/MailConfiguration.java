package com.mentormarketplace.config;

import java.util.Properties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

@Configuration
public class MailConfiguration {

    /**
     * Always provide a {@link JavaMailSender} so the notifier bean can inject it.
     * When SMTP is not configured, sends are skipped by the notifier after logging.
     */
    @Bean
    @ConditionalOnMissingBean(JavaMailSender.class)
    public JavaMailSender javaMailSender(MailNotificationProperties mailProperties) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(mailProperties.host().isBlank() ? "localhost" : mailProperties.host());
        sender.setPort(mailProperties.port() <= 0 ? 587 : mailProperties.port());
        if (!mailProperties.username().isBlank()) {
            sender.setUsername(mailProperties.username());
        }
        if (!mailProperties.password().isBlank()) {
            sender.setPassword(mailProperties.password());
        }
        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        return sender;
    }
}
