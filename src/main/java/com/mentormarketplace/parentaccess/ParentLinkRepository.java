package com.mentormarketplace.parentaccess;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ParentLinkRepository extends JpaRepository<ParentLink, Long> {

    List<ParentLink> findByStudent_IdOrderById(UUID studentId);

    @Query("select l from ParentLink l join fetch l.student where l.parent.id = :parentId order by l.id")
    List<ParentLink> findChildren(UUID parentId);

    boolean existsByParent_IdAndStudent_Id(UUID parentId, UUID studentId);

    @Modifying
    @Query("delete from ParentLink l where l.student.id = :studentId")
    void deleteForStudent(UUID studentId);

    @Modifying
    @Query("delete from ParentLink l where l.id = :id and l.student.id = :studentId")
    int deleteOne(Long id, UUID studentId);
}
