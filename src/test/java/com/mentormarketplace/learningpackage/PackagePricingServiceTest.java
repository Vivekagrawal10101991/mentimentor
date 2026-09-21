package com.mentormarketplace.learningpackage;

import com.mentormarketplace.learningpackage.config.LearningPackageProperties;
import com.mentormarketplace.learningpackage.model.LearningPackageType;
import com.mentormarketplace.learningpackage.service.PackagePricingQuote;
import com.mentormarketplace.learningpackage.service.PackagePricingService;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PackagePricingServiceTest {

    private PackagePricingService pricingService;

    @BeforeEach
    void setUp() {
        pricingService = new PackagePricingService(new LearningPackageProperties(new BigDecimal("15.0")));
    }

    @Test
    void singleClass_noDiscount() {
        PackagePricingQuote q = pricingService.quote(new BigDecimal("1000"), LearningPackageType.SINGLE);
        assertEquals(0, new BigDecimal("1000").compareTo(q.basePackageValue()));
        assertEquals(0, BigDecimal.ZERO.compareTo(q.discountAmount()));
        assertEquals(0, new BigDecimal("1000").compareTo(q.learnerPaidAmount()));
        assertEquals(0, new BigDecimal("150").compareTo(q.platformCommissionAmount()));
        assertEquals(0, new BigDecimal("850").compareTo(q.mentorPayoutAmount()));
    }

    @Test
    void starter_fourClasses_fivePercent() {
        PackagePricingQuote q = pricingService.quote(new BigDecimal("1000"), LearningPackageType.STARTER);
        assertEquals(0, new BigDecimal("4000").compareTo(q.basePackageValue()));
        assertEquals(0, new BigDecimal("200").compareTo(q.discountAmount()));
        assertEquals(0, new BigDecimal("3800").compareTo(q.learnerPaidAmount()));
        assertEquals(0, new BigDecimal("600").compareTo(q.platformCommissionAmount()));
        assertEquals(0, new BigDecimal("3200").compareTo(q.mentorPayoutAmount()));
        assertEquals(0, new BigDecimal("950").compareTo(q.learnerPricePerClass()));
        assertEquals(0, new BigDecimal("800").compareTo(q.mentorPayoutPerClass()));
    }

    @Test
    void progress_eightClasses_tenPercent() {
        PackagePricingQuote q = pricingService.quote(new BigDecimal("1000"), LearningPackageType.PROGRESS);
        assertEquals(0, new BigDecimal("8000").compareTo(q.basePackageValue()));
        assertEquals(0, new BigDecimal("800").compareTo(q.discountAmount()));
        assertEquals(0, new BigDecimal("7200").compareTo(q.learnerPaidAmount()));
        assertEquals(0, new BigDecimal("1200").compareTo(q.platformCommissionAmount()));
        assertEquals(0, new BigDecimal("6000").compareTo(q.mentorPayoutAmount()));
    }

    @Test
    void commitment_twelveClasses_fifteenPercent() {
        PackagePricingQuote q = pricingService.quote(new BigDecimal("1000"), LearningPackageType.COMMITMENT);
        assertEquals(0, new BigDecimal("12000").compareTo(q.basePackageValue()));
        assertEquals(0, new BigDecimal("1800").compareTo(q.discountAmount()));
        assertEquals(0, new BigDecimal("10200").compareTo(q.learnerPaidAmount()));
        assertEquals(0, new BigDecimal("1800").compareTo(q.platformCommissionAmount()));
        assertEquals(0, new BigDecimal("8400").compareTo(q.mentorPayoutAmount()));
        assertEquals(0, new BigDecimal("850").compareTo(q.learnerPricePerClass()));
        assertEquals(0, new BigDecimal("700").compareTo(q.mentorPayoutPerClass()));
    }

    @Test
    void commissionIsOnBaseValue_notLearnerPrice() {
        PackagePricingQuote q = pricingService.quote(new BigDecimal("1000"), LearningPackageType.PROGRESS);
        // Wrong formula would be 7200 * 15% = 1080
        assertEquals(0, new BigDecimal("1200").compareTo(q.platformCommissionAmount()));
    }

    @Test
    void roundsToWholeRupees() {
        PackagePricingQuote q = pricingService.quote(new BigDecimal("999.40"), LearningPackageType.SINGLE);
        assertEquals(0, new BigDecimal("999").compareTo(q.baseHourlyRate()));
        assertEquals(0, new BigDecimal("999").compareTo(q.learnerPaidAmount()));
    }

    @Test
    void rejectsMissingRate() {
        assertThrows(Exception.class, () -> pricingService.quote(null, LearningPackageType.SINGLE));
        assertThrows(Exception.class, () -> pricingService.quote(BigDecimal.ZERO, LearningPackageType.SINGLE));
    }

    @Test
    void configurableCommission() {
        PackagePricingService custom =
                new PackagePricingService(new LearningPackageProperties(new BigDecimal("10.0")));
        PackagePricingQuote q = custom.quote(new BigDecimal("1000"), LearningPackageType.SINGLE);
        assertEquals(0, new BigDecimal("100").compareTo(q.platformCommissionAmount()));
        assertEquals(0, new BigDecimal("900").compareTo(q.mentorPayoutAmount()));
    }
}
