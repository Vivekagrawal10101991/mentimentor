package com.mentormarketplace.mentor.dto;

import java.util.List;
import java.util.UUID;

public record MentorWorkListResponse(
        UUID mentorId,
        List<MentorWorkItemResponse> items
) {
}
