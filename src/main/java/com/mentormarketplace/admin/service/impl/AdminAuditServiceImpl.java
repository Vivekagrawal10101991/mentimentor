package com.mentormarketplace.admin.service.impl;

import com.mentormarketplace.admin.model.AdminAuditLog;
import com.mentormarketplace.admin.repository.AdminAuditLogRepository;
import com.mentormarketplace.admin.service.AdminAuditService;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuditServiceImpl implements AdminAuditService {

    private final AdminAuditLogRepository auditLogRepository;

    public AdminAuditServiceImpl(AdminAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional
    public void record(
            UUID adminId,
            String username,
            String action,
            String targetType,
            String targetId,
            String oldValue,
            String newValue,
            String reason,
            String ip
    ) {
        AdminAuditLog log = new AdminAuditLog();
        log.setAdminId(adminId);
        log.setAdminUsername(username != null ? username : "unknown");
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId != null ? targetId : "");
        log.setOldValue(truncate(oldValue, 2000));
        log.setNewValue(truncate(newValue, 2000));
        log.setReason(truncate(reason, 2000));
        log.setSourceIp(truncate(ip, 64));
        auditLogRepository.save(log);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        if (value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
