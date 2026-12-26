package com.mentormarketplace.tutor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TutorTurnRepository extends JpaRepository<TutorTurn, Long> {

    long countByUser_Id(UUID userId);

    List<TutorTurn> findByUser_IdOrderByIdDesc(UUID userId, Limit limit);

    List<TutorTurn> findByUser_IdAndCreatedAtGreaterThanEqualOrderByIdDesc(UUID userId, Instant since, Limit limit);

    @Transactional
    @Modifying
    @Query("delete from TutorTurn t where t.user.id = :userId")
    void deleteAllForUser(@Param("userId") UUID userId);
}
