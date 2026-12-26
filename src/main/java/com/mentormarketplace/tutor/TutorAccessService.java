package com.mentormarketplace.tutor;

import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.repository.PurchasedLearningPackageRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/** Decides who may use the tutor and quizzes: students with classes paid for through the platform. */
@Service
public class TutorAccessService {

    private static final List<PaymentStatus> PAID =
            Arrays.stream(PaymentStatus.values()).filter(PaymentStatus::isTerminalPaid).toList();
    private static final List<BookingStatus> NOT_TAKING_PLACE =
            List.of(BookingStatus.cancelled, BookingStatus.failed);
    /** A finished package keeps the tutor until its expiry date; a refunded or cancelled one does not. */
    private static final List<LearningPackageStatus> PAID_PACKAGES =
            List.of(LearningPackageStatus.ACTIVE, LearningPackageStatus.EXHAUSTED);

    private final PaymentRepository paymentRepository;
    private final PurchasedLearningPackageRepository packageRepository;
    private final TutorProperties properties;

    public TutorAccessService(
            PaymentRepository paymentRepository,
            PurchasedLearningPackageRepository packageRepository,
            TutorProperties properties
    ) {
        this.paymentRepository = paymentRepository;
        this.packageRepository = packageRepository;
        this.properties = properties;
    }

    /** When the student's access ends, or empty if they have none now. */
    public Optional<Instant> accessUntil(UUID userId, Instant now) {
        Optional<Instant> fromPackages = packageRepository.findLatestExpiry(userId, PAID_PACKAGES);
        Optional<Instant> fromClasses = paymentRepository
                .findLatestClassPaymentTime(userId, PAID, NOT_TAKING_PLACE)
                .map(paidAt -> paidAt.plus(Duration.ofDays(properties.singleClassAccessDays())));
        return Stream.of(fromPackages, fromClasses)
                .flatMap(Optional::stream)
                .max(Instant::compareTo)
                .filter(until -> until.isAfter(now));
    }
}
