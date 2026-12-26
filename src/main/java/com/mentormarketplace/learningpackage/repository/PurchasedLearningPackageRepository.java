package com.mentormarketplace.learningpackage.repository;

import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.LearningPackageType;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchasedLearningPackageRepository extends JpaRepository<PurchasedLearningPackage, UUID> {

    List<PurchasedLearningPackage> findByMentee_IdOrderByCreatedAtDesc(UUID menteeId);

    List<PurchasedLearningPackage> findByMentor_IdOrderByCreatedAtDesc(UUID mentorId);

    List<PurchasedLearningPackage> findByMentee_IdAndMentor_IdAndStatusInOrderByCreatedAtDesc(
            UUID menteeId,
            UUID mentorId,
            Collection<LearningPackageStatus> statuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PurchasedLearningPackage p WHERE p.id = :id")
    Optional<PurchasedLearningPackage> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT p FROM PurchasedLearningPackage p
            WHERE p.status = com.mentormarketplace.learningpackage.model.LearningPackageStatus.ACTIVE
              AND p.expiresAt IS NOT NULL
              AND p.expiresAt < :now
            """)
    List<PurchasedLearningPackage> findExpiredActive(@Param("now") Instant now);

    long countByPackageTypeAndStatus(LearningPackageType packageType, LearningPackageStatus status);

    long countByPackageType(LearningPackageType packageType);

    @Query("""
            select coalesce(sum(p.learnerPaidAmount), 0)
            from PurchasedLearningPackage p
            where p.packageType = :type
              and p.status <> com.mentormarketplace.learningpackage.model.LearningPackageStatus.PENDING_PAYMENT
            """)
    Number sumLearnerPaidByType(@Param("type") LearningPackageType type);

    @Query("""
            select coalesce(sum(p.platformCommissionAmount), 0)
            from PurchasedLearningPackage p
            where p.packageType = :type
              and p.status <> com.mentormarketplace.learningpackage.model.LearningPackageStatus.PENDING_PAYMENT
            """)
    Number sumCommissionByType(@Param("type") LearningPackageType type);

    @Query("""
            select coalesce(sum(p.purchasedClassCount), 0)
            from PurchasedLearningPackage p
            where p.packageType = :type
              and p.status <> com.mentormarketplace.learningpackage.model.LearningPackageStatus.PENDING_PAYMENT
            """)
    long sumPurchasedClassesByType(@Param("type") LearningPackageType type);

    @Query("""
            select coalesce(sum(p.remainingClassCount), 0)
            from PurchasedLearningPackage p
            where p.packageType = :type
              and p.status <> com.mentormarketplace.learningpackage.model.LearningPackageStatus.PENDING_PAYMENT
            """)
    long sumRemainingClassesByType(@Param("type") LearningPackageType type);

    @Query(
            value = """
                    select p from PurchasedLearningPackage p
                    where (:packageType is null or p.packageType = :packageType)
                      and (:status is null or p.status = :status)
                    """,
            countQuery = """
                    select count(p) from PurchasedLearningPackage p
                    where (:packageType is null or p.packageType = :packageType)
                      and (:status is null or p.status = :status)
                    """
    )
    Page<PurchasedLearningPackage> searchAdmin(
            @Param("packageType") LearningPackageType packageType,
            @Param("status") LearningPackageStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT MAX(p.expiresAt) FROM PurchasedLearningPackage p
            WHERE p.mentee.id = :menteeId
              AND p.status IN :statuses
            """)
    Optional<Instant> findLatestExpiry(
            @Param("menteeId") UUID menteeId,
            @Param("statuses") Collection<LearningPackageStatus> statuses
    );
}
