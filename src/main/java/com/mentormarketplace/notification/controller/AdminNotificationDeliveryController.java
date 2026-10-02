package com.mentormarketplace.notification.controller;

import com.mentormarketplace.notification.NotificationDeliveryStatus;
import com.mentormarketplace.notification.NotificationEventType;
import com.mentormarketplace.notification.dto.AdminDeliveryLogItemDto;
import com.mentormarketplace.notification.email.EmailTemplateRenderer;
import com.mentormarketplace.notification.email.RenderedEmail;
import com.mentormarketplace.notification.model.NotificationDelivery;
import com.mentormarketplace.notification.repository.NotificationDeliveryRepository;
import com.mentormarketplace.notification.service.NotificationService;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/notification-deliveries")
public class AdminNotificationDeliveryController {

    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationService notificationService;
    private final EmailTemplateRenderer emailTemplateRenderer;

    public AdminNotificationDeliveryController(
            NotificationDeliveryRepository deliveryRepository,
            NotificationService notificationService,
            EmailTemplateRenderer emailTemplateRenderer
    ) {
        this.deliveryRepository = deliveryRepository;
        this.notificationService = notificationService;
        this.emailTemplateRenderer = emailTemplateRenderer;
    }

    @GetMapping
    public ResponseEntity<Page<AdminDeliveryLogItemDto>> list(
            @RequestParam(required = false) NotificationDeliveryStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int pageSize
    ) {
        Page<NotificationDelivery> result = deliveryRepository.search(
                status, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, pageSize))));
        return ResponseEntity.ok(result.map(this::toDto));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<AdminDeliveryLogItemDto> retry(@PathVariable UUID id) {
        notificationService.retryEmailDelivery(id);
        NotificationDelivery updated = deliveryRepository.findById(id).orElseThrow();
        return ResponseEntity.ok(toDto(updated));
    }

    /**
     * Developer/admin-only template preview — does not send email.
     */
    @GetMapping("/preview")
    public ResponseEntity<Map<String, String>> preview(
            @RequestParam NotificationEventType eventType
    ) {
        Map<String, String> sample = sampleVars();
        RenderedEmail rendered = emailTemplateRenderer.render(eventType, sample);
        Map<String, String> body = new LinkedHashMap<>();
        body.put("eventType", eventType.name());
        body.put("subject", rendered.subject());
        body.put("html", rendered.htmlBody());
        body.put("plainText", rendered.plainTextBody());
        return ResponseEntity.ok(body);
    }

    private AdminDeliveryLogItemDto toDto(NotificationDelivery d) {
        return new AdminDeliveryLogItemDto(
                d.getId(),
                d.getEventType().name(),
                d.getUserId(),
                d.getChannel().name(),
                d.getStatus().name(),
                d.getRecipientAddress(),
                d.getSubject(),
                d.getRelatedEntityType().name(),
                d.getRelatedEntityId(),
                d.getFailureReason(),
                d.getRetryCount(),
                d.getCreatedAt(),
                d.getSentAt()
        );
    }

    private static Map<String, String> sampleVars() {
        Map<String, String> v = new LinkedHashMap<>();
        v.put("mentorName", "Priya Sharma");
        v.put("menteeName", "Anmol");
        v.put("subject", "Cooking · Indian Cuisine");
        v.put("sessionDate", "Saturday, October 4");
        v.put("sessionTime", "7:00 PM");
        v.put("timezone", "IST");
        v.put("duration", "60 minutes");
        v.put("sessionMode", "Online");
        v.put("oldDate", "Saturday");
        v.put("oldTime", "7:00 PM");
        v.put("newDate", "Sunday");
        v.put("newTime", "6:00 PM");
        v.put("amount", "₹1,999");
        v.put("packageName", "8-class Cooking");
        v.put("classCount", "8");
        v.put("validity", "90 days");
        v.put("remainingClasses", "2");
        v.put("expiryDate", "October 30");
        v.put("infoRequestNote", "Please upload a clearer identity document.");
        v.put("rejectionReason", "We need additional teaching experience details.");
        v.put("refundOrPackageMessage", "Any package class credit will follow your package rules.");
        v.put("paymentContext", "Package purchase");
        v.put("headline", "Update from MentiMentor");
        v.put("body", "Open the app for details.");
        v.put("sessionUrl", "https://mentimentor.com/dashboard");
        return v;
    }
}
