package com.mentormarketplace.mentor.repository;

import com.mentormarketplace.mentor.model.MentorWorkItem;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentorWorkItemRepository extends JpaRepository<MentorWorkItem, UUID> {

    List<MentorWorkItem> findByMentorIdOrderByDisplayOrderAscCreatedAtAsc(UUID mentorId);

    long countByMentorId(UUID mentorId);

    Optional<MentorWorkItem> findByIdAndMentorId(UUID id, UUID mentorId);

    void deleteByMentorId(UUID mentorId);
}
