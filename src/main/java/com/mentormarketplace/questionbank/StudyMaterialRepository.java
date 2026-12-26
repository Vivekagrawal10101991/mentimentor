package com.mentormarketplace.questionbank;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StudyMaterialRepository extends JpaRepository<StudyMaterial, Long> {

    boolean existsBySha256(String sha256);

    Optional<StudyMaterial> findFirstByStatusOrderByQueuedAtAsc(MaterialStatus status);

    List<StudyMaterial> findByStatusOrderByIdAsc(MaterialStatus status);

    long countByStatus(MaterialStatus status);

    @Query("select coalesce(sum(m.pageCount - m.pagesDone), 0) from StudyMaterial m "
            + "where m.status = com.mentormarketplace.questionbank.MaterialStatus.WAITING")
    long countWaitingPages();
}
