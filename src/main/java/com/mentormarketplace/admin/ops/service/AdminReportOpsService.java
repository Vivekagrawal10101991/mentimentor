package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.person;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PatchSessionReportRequest;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.SessionReportDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.SessionReportListItemDto;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.booking.model.SessionReport;
import com.mentormarketplace.booking.model.SessionReportPriority;
import com.mentormarketplace.booking.model.SessionReportStatus;
import com.mentormarketplace.booking.repository.SessionReportRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminReportOpsService {

    private final SessionReportRepository sessionReportRepository;
    private final AdminAuditService adminAuditService;

    public AdminReportOpsService(
            SessionReportRepository sessionReportRepository,
            AdminAuditService adminAuditService
    ) {
        this.sessionReportRepository = sessionReportRepository;
        this.adminAuditService = adminAuditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SessionReportListItemDto> list(
            String status,
            String priority,
            UUID assignedAdminId,
            int page,
            int size
    ) {
        Page<SessionReport> result = sessionReportRepository.searchAdmin(
                parseStatus(status),
                parsePriority(priority),
                assignedAdminId,
                PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return new PageResponse<>(
                result.map(this::toListItem).getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public SessionReportDetailDto get(UUID id) {
        SessionReport report = sessionReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Session report not found"));
        return toDetail(report);
    }

    @Transactional
    public SessionReportDetailDto patch(UUID id, PatchSessionReportRequest body, AdminActor actor, String ip) {
        if (body == null) {
            throw new BadRequestException("Request body required");
        }
        SessionReport report = sessionReportRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Session report not found"));
        String oldStatus = report.getStatus() != null ? report.getStatus().name() : null;

        if (body.status() != null && !body.status().isBlank()) {
            report.setStatus(parseStatusRequired(body.status()));
        }
        if (body.priority() != null && !body.priority().isBlank()) {
            report.setPriority(parsePriorityRequired(body.priority()));
        }
        if (body.assignedAdminId() != null) {
            report.setAssignedAdminId(body.assignedAdminId());
        }
        if (body.assignedAdminUsername() != null) {
            report.setAssignedAdminUsername(body.assignedAdminUsername());
        }
        if (body.internalNotes() != null) {
            report.setInternalNotes(body.internalNotes());
        }
        if (body.resolutionNotes() != null) {
            report.setResolutionNotes(body.resolutionNotes());
        }
        if (Boolean.TRUE.equals(body.resolve())) {
            if (report.getStatus() != SessionReportStatus.RESOLVED
                    && report.getStatus() != SessionReportStatus.DISMISSED) {
                report.setStatus(SessionReportStatus.RESOLVED);
            }
            report.setResolvedAt(Instant.now());
            if (report.getAssignedAdminId() == null) {
                report.setAssignedAdminId(actor.id());
                report.setAssignedAdminUsername(actor.username());
            }
        }

        sessionReportRepository.save(report);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "REPORT_UPDATED",
                "REPORT",
                id.toString(),
                oldStatus,
                report.getStatus() != null ? report.getStatus().name() : null,
                body.resolutionNotes() != null ? body.resolutionNotes() : body.internalNotes(),
                ip
        );
        return toDetail(report);
    }

    private SessionReportListItemDto toListItem(SessionReport r) {
        return new SessionReportListItemDto(
                r.getId(),
                r.getBooking() != null ? r.getBooking().getId() : null,
                r.getCategory() != null ? r.getCategory().name() : null,
                r.getStatus() != null ? r.getStatus().name() : null,
                r.getPriority() != null ? r.getPriority().name() : null,
                r.getAssignedAdminId(),
                r.getAssignedAdminUsername(),
                displayName(r.getReporter()),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }

    private SessionReportDetailDto toDetail(SessionReport r) {
        return new SessionReportDetailDto(
                r.getId(),
                r.getBooking() != null ? r.getBooking().getId() : null,
                r.getCategory() != null ? r.getCategory().name() : null,
                r.getDetails(),
                r.getStatus() != null ? r.getStatus().name() : null,
                r.getPriority() != null ? r.getPriority().name() : null,
                r.getAssignedAdminId(),
                r.getAssignedAdminUsername(),
                r.getInternalNotes(),
                r.getResolutionNotes(),
                r.getResolvedAt(),
                person(r.getReporter()),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }

    private static SessionReportStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return parseStatusRequired(raw);
    }

    private static SessionReportStatus parseStatusRequired(String raw) {
        String normalized = raw.trim().toUpperCase();
        // UI historically used OPEN for the intake queue; map to NEW.
        if ("OPEN".equals(normalized) || "PENDING".equals(normalized)) {
            normalized = SessionReportStatus.NEW.name();
        }
        try {
            return SessionReportStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid report status");
        }
    }

    private static SessionReportPriority parsePriority(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return parsePriorityRequired(raw);
    }

    private static SessionReportPriority parsePriorityRequired(String raw) {
        try {
            return SessionReportPriority.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid report priority");
        }
    }
}
