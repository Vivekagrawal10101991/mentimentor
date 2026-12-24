package com.mentormarketplace.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment")
public record PaymentProperties(
        BigDecimal platformFeePercent,
        /** Local testing only: lets a payer mark their own payment paid when Cashfree is not configured. */
        boolean mockConfirmEnabled
) {
}
