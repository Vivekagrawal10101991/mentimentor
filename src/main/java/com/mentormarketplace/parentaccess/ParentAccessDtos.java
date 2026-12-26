package com.mentormarketplace.parentaccess;

import com.mentormarketplace.auth.dto.VerifyOtpRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class ParentAccessDtos {

    private ParentAccessDtos() {}

    /** @param canRemove false for students under 18 */
    public record Parents(List<Parent> parents, int limit, boolean canRemove) {}

    /** @param phone all but the last four digits hidden */
    public record Parent(Long id, String name, String phone) {}

    public record SendCodeRequest(
            @NotBlank @Pattern(regexp = "^\\+[1-9][0-9]{0,3}$", message = "Choose a country code") String countryCode,
            @NotBlank @Pattern(regexp = "^[0-9]{6,15}$", message = "Enter a valid phone number") String phoneNumber
    ) {}

    public record ConfirmRequest(
            @NotBlank(message = "Enter a name") @Size(max = 64) String name,
            @NotNull @Valid VerifyOtpRequest code
    ) {}

    public record Child(UUID id, String name) {}
}
