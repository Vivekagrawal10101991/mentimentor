package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.displayName;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.AssessmentAttemptAdminDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.mentor.assessment.model.AssessmentAttempt;
import com.mentormarketplace.mentor.assessment.model.AssessmentIntegrityReviewFlag;
import com.mentormarketplace.mentor.assessment.model.AssessmentType;
import com.mentormarketplace.mentor.assessment.repository.AssessmentAttemptRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAssessmentOpsService {

    private final AssessmentAttemptRepository assessmentAttemptRepository;

    public AdminAssessmentOpsService(AssessmentAttemptRepository assessmentAttemptRepository) {
        this.assessmentAttemptRepository = assessmentAttemptRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AssessmentAttemptAdminDto> list(
            String integrityFlag,
            String assessmentType,
            UUID mentorId,
            int page,
            int size
    ) {
        Page<AssessmentAttempt> result = assessmentAttemptRepository.searchAdmin(
                parseFlag(integrityFlag),
                parseType(assessmentType),
                mentorId,
                PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "startedAt"))
        );
        return new PageResponse<>(
                result.map(this::toDto).getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private AssessmentAttemptAdminDto toDto(AssessmentAttempt a) {
        return new AssessmentAttemptAdminDto(
                a.getId(),
                a.getMentor() != null ? a.getMentor().getId() : null,
                displayName(a.getMentor()),
                a.getAssessmentType() != null ? a.getAssessmentType().name() : null,
                a.getAttemptNumber(),
                a.getStatus() != null ? a.getStatus().name() : null,
                a.getIntegrityReviewFlag() != null ? a.getIntegrityReviewFlag().name() : null,
                a.getWarningCount(),
                a.getFaceNotDetectedCount(),
                a.getHeadTurnCount(),
                a.getVisibilityWarningCount(),
                a.getFullscreenExitCount(),
                a.getScore(),
                a.getStartedAt(),
                a.getSubmittedAt()
        );
    }

    private static AssessmentIntegrityReviewFlag parseFlag(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return AssessmentIntegrityReviewFlag.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid integrityFlag");
        }
    }

    private static AssessmentType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return AssessmentType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid assessmentType");
        }
    }
}
