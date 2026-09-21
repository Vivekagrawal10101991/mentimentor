package com.mentormarketplace.learningpackage.repository;

import com.mentormarketplace.learningpackage.model.LearningPackageStatus;
import com.mentormarketplace.learningpackage.model.PurchasedLearningPackage;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
}
