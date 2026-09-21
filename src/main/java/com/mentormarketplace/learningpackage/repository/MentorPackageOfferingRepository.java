package com.mentormarketplace.learningpackage.repository;

import com.mentormarketplace.learningpackage.model.LearningPackageType;
import com.mentormarketplace.learningpackage.model.MentorPackageOffering;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentorPackageOfferingRepository extends JpaRepository<MentorPackageOffering, UUID> {

    List<MentorPackageOffering> findByMentor_IdOrderByPackageTypeAsc(UUID mentorId);

    Optional<MentorPackageOffering> findByMentor_IdAndPackageType(UUID mentorId, LearningPackageType packageType);

    List<MentorPackageOffering> findByMentor_IdAndEnabledTrue(UUID mentorId);
}
