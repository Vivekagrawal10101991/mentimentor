package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.TERMINAL_PAID;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.FinanceSummaryDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.RangeDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.TransactionListItemDto;
import com.mentormarketplace.admin.ops.support.AdminDateRangeResolver;
import com.mentormarketplace.admin.ops.support.AdminDateRangeResolver.DateRange;
import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.payment.model.Refund;
import com.mentormarketplace.payment.model.RefundStatus;
import com.mentormarketplace.payment.repository.RefundRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminFinanceOpsService {

    private final AdminDateRangeResolver dateRangeResolver;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    public AdminFinanceOpsService(
            AdminDateRangeResolver dateRangeResolver,
            PaymentRepository paymentRepository,
            RefundRepository refundRepository
    ) {
        this.dateRangeResolver = dateRangeResolver;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
    }

    @Transactional(readOnly = true)
    public FinanceSummaryDto summary(String range, Instant from, Instant to) {
        DateRange dr = dateRangeResolver.resolve(range, from, to);
        BigDecimal gmv = paymentRepository.sumGmv(TERMINAL_PAID, dr.from(), dr.toExclusive());
        BigDecimal platformRevenue = paymentRepository.sumPlatformFee(TERMINAL_PAID, dr.from(), dr.toExclusive());
        BigDecimal mentorPayouts = paymentRepository.sumMentorAmount(TERMINAL_PAID, dr.from(), dr.toExclusive());
        Long refundPaise = refundRepository.sumAmountByStatusBetween(
                RefundStatus.succeeded, dr.from(), dr.toExclusive()
        );
        BigDecimal refunds = BigDecimal.valueOf(refundPaise == null ? 0L : refundPaise)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        return new FinanceSummaryDto(
                new RangeDto(dr.key(), dr.from(), dr.toExclusive(), dr.labels()),
                gmv,
                platformRevenue,
                mentorPayouts,
                null,
                false,
                refunds,
                null,
                false,
                "INR"
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionListItemDto> transactions(
            String range,
            Instant from,
            Instant to,
            String status,
            int page,
            int size
    ) {
        Instant fromTs = null;
        Instant toTs = null;
        if (range != null && !range.isBlank()) {
            DateRange dr = dateRangeResolver.resolve(range, from, to);
            fromTs = dr.from();
            toTs = dr.toExclusive();
        } else if (from != null || to != null) {
            fromTs = from;
            toTs = to;
        }
        PaymentStatus paymentStatus = parseStatus(status);
        boolean hasFrom = fromTs != null;
        boolean hasTo = toTs != null;
        Page<Payment> result = paymentRepository.searchAdmin(
                hasFrom,
                hasFrom ? fromTs : Instant.EPOCH,
                hasTo,
                hasTo ? toTs : Instant.EPOCH,
                paymentStatus,
                PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"))
        );

        List<UUID> paymentIds = result.getContent().stream().map(Payment::getId).toList();
        Map<UUID, BigDecimal> refundTotals = refundRepository.findByPayment_IdIn(paymentIds).stream()
                .filter(r -> r.getStatus() == RefundStatus.succeeded)
                .collect(Collectors.groupingBy(
                        r -> r.getPayment().getId(),
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                r -> BigDecimal.valueOf(r.getAmount())
                                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP),
                                BigDecimal::add
                        )
                ));

        List<TransactionListItemDto> content = result.getContent().stream()
                .map(p -> toTransaction(p, refundTotals.getOrDefault(p.getId(), BigDecimal.ZERO)))
                .toList();

        return new PageResponse<>(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private TransactionListItemDto toTransaction(Payment p, BigDecimal refundTotal) {
        Booking booking = p.getBooking();
        PurchasedLearningPackage pack = p.getLearningPackagePurchase();
        String learnerName = null;
        String mentorName = null;
        UUID bookingId = null;
        UUID packageId = null;
        if (booking != null) {
            bookingId = booking.getId();
            learnerName = displayName(booking.getMentee());
            mentorName = displayName(booking.getMentor());
        } else if (pack != null) {
            packageId = pack.getId();
            learnerName = displayName(pack.getMentee());
            mentorName = displayName(pack.getMentor());
        }
        return new TransactionListItemDto(
                p.getId(),
                p.getPaymentReference(),
                p.getStatus() != null ? p.getStatus().name() : null,
                p.getAmount(),
                p.getPlatformFeeAmount(),
                p.getMentorAmount(),
                null,
                false,
                refundTotal,
                p.getCurrency(),
                bookingId,
                packageId,
                learnerName,
                mentorName,
                p.getConfirmedAt(),
                p.getCreatedAt()
        );
    }

    private static PaymentStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return PaymentStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid payment status");
        }
    }
}
