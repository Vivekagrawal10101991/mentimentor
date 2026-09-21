package com.mentormarketplace.learningpackage.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record UpdateMentorPackageOfferingsRequest(
        @NotEmpty @Valid List<PackageOfferingToggle> offerings
) {
    public record PackageOfferingToggle(
            @NotBlank String packageType,
            @NotNull Boolean enabled
    ) {
    }
}
