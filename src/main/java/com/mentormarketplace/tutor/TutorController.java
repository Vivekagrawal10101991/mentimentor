package com.mentormarketplace.tutor;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Every call acts on the signed-in student's own chat. */
@RestController
@RequestMapping("/tutor")
public class TutorController {

    private final TutorService tutorService;

    public TutorController(TutorService tutorService) {
        this.tutorService = tutorService;
    }

    @GetMapping("/access")
    public TutorDtos.Access access(@AuthenticationPrincipal UUID callerUserId) {
        return tutorService.access(callerUserId);
    }

    @GetMapping("/messages")
    public List<TutorDtos.Turn> messages(@AuthenticationPrincipal UUID callerUserId) {
        return tutorService.history(callerUserId);
    }

    @PostMapping("/messages")
    public TutorDtos.Answer ask(
            @Valid @RequestBody TutorDtos.Question request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        return tutorService.ask(callerUserId, request.question());
    }

    @DeleteMapping("/messages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal UUID callerUserId) {
        tutorService.clear(callerUserId);
    }
}
