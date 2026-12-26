package com.mentormarketplace.parentaccess;

import com.mentormarketplace.auth.dto.SendOtpResponse;
import com.mentormarketplace.auth.dto.VerifyOtpContractResponse;
import com.mentormarketplace.auth.dto.VerifyOtpRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The student's side: which parents can see their dashboard. Also the public parent sign-in. */
@RestController
public class ParentAccessController {

    private final ParentAccessService service;

    public ParentAccessController(ParentAccessService service) {
        this.service = service;
    }

    @PostMapping("/auth/parent/otp/verify")
    public VerifyOtpContractResponse signIn(@Valid @RequestBody VerifyOtpRequest request) {
        return service.signIn(request);
    }

    @GetMapping("/parent-access")
    public ParentAccessDtos.Parents parents(@AuthenticationPrincipal UUID callerUserId) {
        return service.parentsOf(callerUserId);
    }

    @PostMapping("/parent-access/code")
    public SendOtpResponse sendCode(
            @Valid @RequestBody ParentAccessDtos.SendCodeRequest request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        return service.sendCode(callerUserId, request.countryCode(), request.phoneNumber());
    }

    @PostMapping("/parent-access")
    public ParentAccessDtos.Parents confirm(
            @Valid @RequestBody ParentAccessDtos.ConfirmRequest request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        return service.confirm(callerUserId, request.name(), request.code());
    }

    @DeleteMapping("/parent-access/{id}")
    public ParentAccessDtos.Parents remove(@PathVariable Long id, @AuthenticationPrincipal UUID callerUserId) {
        return service.remove(callerUserId, id);
    }
}
