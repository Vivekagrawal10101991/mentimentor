package com.mentormarketplace.questionbank;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.support.AdminActorResolver;
import com.mentormarketplace.questionbank.QuestionBankDtos.BankStatus;
import com.mentormarketplace.questionbank.QuestionBankDtos.EditQuestionRequest;
import com.mentormarketplace.questionbank.QuestionBankDtos.ImportResult;
import com.mentormarketplace.questionbank.QuestionBankDtos.MaterialDto;
import com.mentormarketplace.questionbank.QuestionBankDtos.QuestionDto;
import com.mentormarketplace.questionbank.QuestionBankDtos.QuestionFilter;
import com.mentormarketplace.questionbank.QuestionBankDtos.ReviewRequest;
import com.mentormarketplace.questionbank.QuestionBankDtos.ReviewResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Admins only, like everything under /admin. */
@RestController
@RequestMapping("/admin/question-bank")
public class QuestionBankController {

    private final QuestionBankService service;
    private final QuestionSheetImporter importer;
    private final AdminActorResolver actors;

    public QuestionBankController(
            QuestionBankService service, QuestionSheetImporter importer, AdminActorResolver actors) {
        this.service = service;
        this.importer = importer;
        this.actors = actors;
    }

    @GetMapping("/status")
    public BankStatus status() {
        return service.status();
    }

    @GetMapping("/materials")
    public PageResponse<MaterialDto> materials(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.materials(page, size);
    }

    @PostMapping("/materials")
    @ResponseStatus(HttpStatus.CREATED)
    public MaterialDto upload(
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "") String subject,
            @RequestParam(defaultValue = "") String grade,
            HttpServletRequest request
    ) {
        return service.upload(file, subject, grade, actors.requireActor(), request.getRemoteAddr());
    }

    @PostMapping("/materials/start-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void startAll(HttpServletRequest request) {
        service.startAllWaiting(actors.requireActor(), request.getRemoteAddr());
    }

    @PostMapping("/materials/{id}/start")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void start(@PathVariable Long id, HttpServletRequest request) {
        service.start(id, actors.requireActor(), request.getRemoteAddr());
    }

    @PostMapping("/materials/{id}/stop")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stop(@PathVariable Long id) {
        service.stop(id);
    }

    @DeleteMapping("/materials/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, HttpServletRequest request) {
        service.delete(id, actors.requireActor(), request.getRemoteAddr());
    }

    @GetMapping("/materials/{id}/file")
    public ResponseEntity<InputStreamResource> file(@PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .body(new InputStreamResource(service.open(id)));
    }

    @GetMapping("/questions")
    public PageResponse<QuestionDto> questions(
            QuestionFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return service.questions(filter, page, size);
    }

    /** Adds questions from an Excel sheet. No AI is used. */
    @PostMapping("/questions/import")
    public ImportResult importSheet(
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "false") boolean approve,
            HttpServletRequest request
    ) {
        return importer.importSheet(file, approve, actors.requireActor(), request.getRemoteAddr());
    }

    /** How many questions there are in each place, by difficulty and review status. */
    @GetMapping("/places")
    public List<BankQuestionRepository.PlaceCount> places() {
        return service.places();
    }

    @PutMapping("/questions/{id}")
    public QuestionDto edit(@PathVariable Long id, @Valid @RequestBody EditQuestionRequest request) {
        return service.edit(id, request);
    }

    @PostMapping("/questions/review")
    public ReviewResult review(@Valid @RequestBody ReviewRequest request) {
        return service.review(request);
    }
}
