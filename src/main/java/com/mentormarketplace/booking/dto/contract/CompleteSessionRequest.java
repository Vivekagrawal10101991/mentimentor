package com.mentormarketplace.booking.dto.contract;

import jakarta.validation.constraints.NotBlank;

public record CompleteSessionRequest(
        @NotBlank String actorRole
) {
}
