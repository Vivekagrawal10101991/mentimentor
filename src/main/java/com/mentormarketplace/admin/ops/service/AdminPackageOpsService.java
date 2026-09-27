package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PackagePurchaseListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PackageTypeSummaryDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PackagesSummaryResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.LearningPackageType;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import com.mentormarketplace.learningpackage.repository.PurchasedLearningPackageRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminPackageOpsService {

    private final PurchasedLearningPackageRepository packageRepository;

    public AdminPackageOpsService(PurchasedLearningPackageRepository packageRepository) {
        this.packageRepository = packageRepository;
    }

    @Transactional(readOnly = true)
    public PackagesSummaryResponse summary() {
        List<PackageTypeSummaryDto> byType = new ArrayList<>();
        for (LearningPackageType type : LearningPackageType.values()) {
            long unitsSold = packageRepository.countByPackageType(type)
                    - packageRepository.countByPackageTypeAndStatus(type, LearningPackageStatus.PENDING_PAYMENT);
            BigDecimal gmv = toBigDecimal(packageRepository.sumLearnerPaidByType(type));
            BigDecimal revenue = toBigDecimal(packageRepository.sumCommissionByType(type));
            long purchased = packageRepository.sumPurchasedClassesByType(type);
            long remaining = packageRepository.sumRemainingClassesByType(type);
            Double completionPct = purchased > 0
                    ? BigDecimal.valueOf(purchased - remaining)
                            .multiply(BigDecimal.valueOf(100))
                            .divide(BigDecimal.valueOf(purchased), 2, RoundingMode.HALF_UP)
                            .doubleValue()
                    : null;
            long expired = packageRepository.countByPackageTypeAndStatus(type, LearningPackageStatus.EXPIRED);
            long refunded = packageRepository.countByPackageTypeAndStatus(type, LearningPackageStatus.REFUNDED);
            long denom = Math.max(unitsSold, 1);
            Double expiryPct = unitsSold > 0
                    ? BigDecimal.valueOf(expired)
                            .multiply(BigDecimal.valueOf(100))
                            .divide(BigDecimal.valueOf(denom), 2, RoundingMode.HALF_UP)
                            .doubleValue()
                    : null;
            Double refundPct = unitsSold > 0
                    ? BigDecimal.valueOf(refunded)
                            .multiply(BigDecimal.valueOf(100))
                            .divide(BigDecimal.valueOf(denom), 2, RoundingMode.HALF_UP)
                            .doubleValue()
                    : null;
            byType.add(new PackageTypeSummaryDto(
                    type.name(),
                    Math.max(unitsSold, 0),
                    gmv,
                    revenue,
                    completionPct,
                    expiryPct,
                    refundPct
            ));
        }
        return new PackagesSummaryResponse(byType);
    }

    @Transactional(readOnly = true)
    public PageResponse<PackagePurchaseListItemDto> list(String packageType, String status, int page, int size) {
        LearningPackageType type = parseType(packageType);
        LearningPackageStatus st = parseStatus(status);
        Page<PurchasedLearningPackage> result = packageRepository.searchAdmin(
                type,
                st,
                PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return new PageResponse<>(
                result.map(this::toItem).getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private PackagePurchaseListItemDto toItem(PurchasedLearningPackage p) {
        return new PackagePurchaseListItemDto(
                p.getId(),
                p.getPackageType() != null ? p.getPackageType().name() : null,
                p.getStatus() != null ? p.getStatus().name() : null,
                p.getLearnerPaidAmount(),
                p.getPlatformCommissionAmount(),
                p.getMentorPayoutAmount(),
                p.getPurchasedClassCount(),
                p.getRemainingClassCount(),
                displayName(p.getMentor()),
                displayName(p.getMentee()),
                p.getPurchasedAt(),
                p.getExpiresAt()
        );
    }

    private static LearningPackageType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LearningPackageType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid packageType");
        }
    }

    private static LearningPackageStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LearningPackageStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid package status");
        }
    }

    private static BigDecimal toBigDecimal(Number value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(value.toString());
    }
}
