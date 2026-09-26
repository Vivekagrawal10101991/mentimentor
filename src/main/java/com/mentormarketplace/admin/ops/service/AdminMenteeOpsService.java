package com.mentormarketplace.admin.ops.service;

import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.TERMINAL_PAID;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.page;
import static com.mentormarketplace.admin.ops.support.AdminOpsMapping.person;

import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.InterestSummaryDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MenteeDetailDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.MenteeListItemDto;
import com.mentormarketplace.admin.ops.dto.AdminOpsDtos.PageResponse;
import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.ops.support.AdminOpsMapping;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.booking.model.BookingStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.parent.model.ParentDetails;
import com.mentormarketplace.parent.repository.ParentDetailsRepository;
import com.mentormarketplace.user.model.AccountRole;
import com.mentormarketplace.user.model.AccountStatus;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.model.UserProfile;
import com.mentormarketplace.user.repository.MenteeInterestRepository;
import com.mentormarketplace.user.repository.UserProfileRepository;
import com.mentormarketplace.user.repository.UserRepository;
import com.mentormarketplace.user.support.UserPhoneNumbers;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminMenteeOpsService {

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final AdminAuditService adminAuditService;
    private final UserProfileRepository userProfileRepository;
    private final MenteeInterestRepository menteeInterestRepository;
    private final ParentDetailsRepository parentDetailsRepository;

    public AdminMenteeOpsService(
            UserRepository userRepository,
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            AdminAuditService adminAuditService,
            UserProfileRepository userProfileRepository,
            MenteeInterestRepository menteeInterestRepository,
            ParentDetailsRepository parentDetailsRepository
    ) {
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.adminAuditService = adminAuditService;
        this.userProfileRepository = userProfileRepository;
        this.menteeInterestRepository = menteeInterestRepository;
        this.parentDetailsRepository = parentDetailsRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<MenteeListItemDto> list(String search, String accountStatus, int page, int size) {
        AccountStatus status = parseStatus(accountStatus);
        Page<User> result = userRepository.searchMentees(
                AdminOpsMapping.blankToNull(search),
                status,
                PageRequest.of(page, Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return page(result.map(u -> new MenteeListItemDto(
                u.getId(),
                u.getFirstName(),
                u.getLastName(),
                u.getEmail(),
                UserPhoneNumbers.isRealPhone(u.getCountryCode()) ? u.getPhoneNumber() : null,
                UserPhoneNumbers.isRealPhone(u.getCountryCode()) ? u.getCountryCode() : null,
                u.getAccountStatus() != null ? u.getAccountStatus().name() : null,
                u.getCreatedAt()
        )));
    }

    @Transactional(readOnly = true)
    public MenteeDetailDto get(UUID menteeId) {
        User user = userRepository.findById(menteeId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentee not found"));
        if (user.getAccountRole() != AccountRole.mentee) {
            throw new ResourceNotFoundException("Mentee not found");
        }
        BigDecimal totalPaid = paymentRepository.sumPaidByMentee(menteeId, TERMINAL_PAID);
        UserProfile profile = userProfileRepository.findByUserId(menteeId).orElse(null);
        List<InterestSummaryDto> interests = menteeInterestRepository
                .findByUser_IdOrderByCreatedAtAsc(menteeId)
                .stream()
                .map(row -> new InterestSummaryDto(
                        row.getCategoryId(),
                        row.getSubcategoryId(),
                        row.getLanguage()
                ))
                .toList();
        ParentDetails parent = parentDetailsRepository
                .findTopByUserIdOrderByCreatedAtDesc(menteeId)
                .orElse(null);
        return new MenteeDetailDto(
                person(user),
                user.getAge(),
                profile != null ? profile.getPreferredLearningMode() : null,
                profile != null ? profile.getPreferredSchedule() : null,
                interests,
                parent != null ? parent.getParentName() : null,
                parent != null ? parent.getParentPhone() : null,
                bookingRepository.countByMentee_Id(menteeId),
                bookingRepository.countByMentee_IdAndStatus(menteeId, BookingStatus.completed),
                totalPaid != null ? totalPaid : BigDecimal.ZERO,
                user.getCreatedAt()
        );
    }

    @Transactional
    public void suspend(UUID menteeId, String reason, AdminActor actor, String ip) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("reason is required");
        }
        User user = requireMentee(menteeId);
        AccountStatus old = user.getAccountStatus();
        user.setAccountStatus(AccountStatus.SUSPENDED);
        userRepository.save(user);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "MENTEE_SUSPENDED",
                "MENTEE",
                menteeId.toString(),
                old != null ? old.name() : null,
                AccountStatus.SUSPENDED.name(),
                reason.trim(),
                ip
        );
    }

    @Transactional
    public void reactivate(UUID menteeId, AdminActor actor, String ip) {
        User user = requireMentee(menteeId);
        AccountStatus old = user.getAccountStatus();
        user.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(user);
        adminAuditService.record(
                actor.id(),
                actor.username(),
                "MENTEE_REACTIVATED",
                "MENTEE",
                menteeId.toString(),
                old != null ? old.name() : null,
                AccountStatus.ACTIVE.name(),
                null,
                ip
        );
    }

    private User requireMentee(UUID menteeId) {
        User user = userRepository.findById(menteeId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentee not found"));
        if (user.getAccountRole() != AccountRole.mentee) {
            throw new ResourceNotFoundException("Mentee not found");
        }
        return user;
    }

    private static AccountStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return AccountStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid accountStatus");
        }
    }
}
