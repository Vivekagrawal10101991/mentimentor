package com.mentormarketplace.quiz;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/quizzes")
public class QuizController {

    private final QuizService service;

    public QuizController(QuizService service) {
        this.service = service;
    }

    @GetMapping("/access")
    public QuizDtos.Access access(@AuthenticationPrincipal UUID callerUserId) {
        return service.access(callerUserId);
    }

    @GetMapping
    public QuizDtos.Overview overview(@AuthenticationPrincipal UUID callerUserId) {
        return service.overview(callerUserId);
    }

    @PostMapping
    public QuizDtos.QuizView start(
            @Valid @RequestBody QuizDtos.StartRequest request, @AuthenticationPrincipal UUID callerUserId) {
        return service.start(callerUserId, request);
    }

    @GetMapping("/{id:\\d+}")
    public QuizDtos.QuizView get(@PathVariable Long id, @AuthenticationPrincipal UUID callerUserId) {
        return service.get(callerUserId, id);
    }

    @PostMapping("/{id:\\d+}/finish")
    public QuizDtos.QuizView finish(
            @PathVariable Long id,
            @Valid @RequestBody QuizDtos.FinishRequest request,
            @AuthenticationPrincipal UUID callerUserId
    ) {
        return service.finish(callerUserId, id, request.answers());
    }
}
