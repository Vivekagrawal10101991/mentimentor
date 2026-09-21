package com.mentormarketplace.learningpackage.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreatePackagePurchaseRequest(
        @NotNull UUID mentorId,
        @NotBlank String packageType
) {
}
