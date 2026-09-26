package com.mentormarketplace.admin.repository;

import com.mentormarketplace.admin.model.AdminAuditLog;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, UUID> {

    @Query("""
            select a from AdminAuditLog a
            where (:adminId is null or a.adminId = :adminId)
              and (:action is null or a.action = :action)
              and (:targetType is null or a.targetType = :targetType)
              and (:targetId is null or a.targetId = :targetId)
              and (
                :q is null
                or lower(a.adminUsername) like lower(concat('%', cast(:q as string), '%'))
                or lower(a.action) like lower(concat('%', cast(:q as string), '%'))
                or lower(a.targetType) like lower(concat('%', cast(:q as string), '%'))
                or lower(a.targetId) like lower(concat('%', cast(:q as string), '%'))
                or lower(coalesce(a.reason, '')) like lower(concat('%', cast(:q as string), '%'))
              )
            """)
    Page<AdminAuditLog> search(
            @Param("adminId") UUID adminId,
            @Param("action") String action,
            @Param("targetType") String targetType,
            @Param("targetId") String targetId,
            @Param("q") String q,
            Pageable pageable
    );
}
