package com.mentormarketplace.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class MailStartupStatusLogger implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MailStartupStatusLogger.class);

    private final MailNotificationProperties mailProperties;

    public MailStartupStatusLogger(MailNotificationProperties mailProperties) {
        this.mailProperties = mailProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (mailProperties.isSmtpConfigured()) {
            log.info(
                    "MENTIMENTOR mail ready: SMTP {}:{} as {} → {}",
                    mailProperties.host(),
                    mailProperties.port(),
                    mailProperties.username(),
                    mailProperties.notifyRecipients()
            );
            return;
        }
        log.warn(
                "MENTIMENTOR mail NOT ready — learning-request emails will not send. "
                        + "enabled={} host='{}' username='{}' from='{}' passwordSet={}. "
                        + "Create a Gmail App Password and set MAIL_PASSWORD in .env, then restart.",
                mailProperties.enabled(),
                mailProperties.host(),
                mailProperties.username(),
                mailProperties.from(),
                !mailProperties.password().isBlank()
        );
    }
}
