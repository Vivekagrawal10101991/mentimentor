package com.mentormarketplace.admin.service;

import java.util.UUID;

public interface AdminAuditService {

    void record(
            UUID adminId,
            String username,
            String action,
            String targetType,
            String targetId,
            String oldValue,
            String newValue,
            String reason,
            String ip
    );
}
