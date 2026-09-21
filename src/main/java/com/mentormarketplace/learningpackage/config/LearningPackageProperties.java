package com.mentormarketplace.learningpackage.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.learning-package")
public record LearningPackageProperties(
        BigDecimal platformCommissionPercent
) {
    public LearningPackageProperties {
        if (platformCommissionPercent == null) {
            platformCommissionPercent = new BigDecimal("15.0");
        }
    }
}
