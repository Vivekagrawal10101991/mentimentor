package com.mentormarketplace.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshSessionRequest(@NotBlank String refreshToken) {
}
