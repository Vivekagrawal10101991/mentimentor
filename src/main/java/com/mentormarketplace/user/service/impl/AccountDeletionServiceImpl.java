package com.mentormarketplace.user.service.impl;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.media.MediaStorage;
import com.mentormarketplace.mentor.availability.repository.MentorAvailabilityRedisRepository;
import com.mentormarketplace.mentor.availability.repository.MentorAvailabilitySnapshotRepository;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.model.MentorWorkItem;
import com.mentormarketplace.mentor.repository.MentorRepository;
import com.mentormarketplace.mentor.repository.MentorWorkItemRepository;
import com.mentormarketplace.parent.repository.ParentDetailsRepository;
import com.mentormarketplace.parentaccess.ParentAccessService;
import com.mentormarketplace.payment.repository.PaymentTransactionRepository;
import com.mentormarketplace.payment.repository.RefundRepository;
import com.mentormarketplace.request.model.LearningRequest;
import com.mentormarketplace.request.repository.LearningRequestRepository;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.MenteeInterestRepository;
import com.mentormarketplace.user.repository.UserProfileRepository;
import com.mentormarketplace.user.repository.UserRepository;
import com.mentormarketplace.user.service.AccountDeletionService;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountDeletionServiceImpl implements AccountDeletionService {

    private static final Logger log = LoggerFactory.getLogger(AccountDeletionServiceImpl.class);

    private final EntityManager entityManager;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final MenteeInterestRepository menteeInterestRepository;
    private final ParentDetailsRepository parentDetailsRepository;
    private final LearningRequestRepository learningRequestRepository;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final RefundRepository refundRepository;
    private final MentorRepository mentorRepository;
    private final MentorWorkItemRepository mentorWorkItemRepository;
    private final MentorAvailabilitySnapshotRepository mentorAvailabilitySnapshotRepository;
    private final MentorAvailabilityRedisRepository mentorAvailabilityRedisRepository;
    private final MediaStorage mediaStorage;
    private final ParentAccessService parentAccessService;

    public AccountDeletionServiceImpl(
            EntityManager entityManager,
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            MenteeInterestRepository menteeInterestRepository,
            ParentDetailsRepository parentDetailsRepository,
            LearningRequestRepository learningRequestRepository,
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            RefundRepository refundRepository,
            MentorRepository mentorRepository,
            MentorWorkItemRepository mentorWorkItemRepository,
            MentorAvailabilitySnapshotRepository mentorAvailabilitySnapshotRepository,
            MentorAvailabilityRedisRepository mentorAvailabilityRedisRepository,
            MediaStorage mediaStorage,
            ParentAccessService parentAccessService
    ) {
        this.entityManager = entityManager;
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.menteeInterestRepository = menteeInterestRepository;
        this.parentDetailsRepository = parentDetailsRepository;
        this.learningRequestRepository = learningRequestRepository;
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.refundRepository = refundRepository;
        this.mentorRepository = mentorRepository;
        this.mentorWorkItemRepository = mentorWorkItemRepository;
        this.mentorAvailabilitySnapshotRepository = mentorAvailabilitySnapshotRepository;
        this.mentorAvailabilityRedisRepository = mentorAvailabilityRedisRepository;
        this.mediaStorage = mediaStorage;
        this.parentAccessService = parentAccessService;
    }

    @Override
    @Transactional
    public void deleteMyAccount(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        Mentor mentor = mentorRepository.findByUserId(userId).orElse(null);

        if (tableExists("bookings")) {
            deleteBookingsAndPayments(userId, mentor);
        } else {
            log.warn("Skipping booking/payment cleanup for user {}: bookings table missing", userId);
        }

        learningRequestRepository.deleteByMentee_Id(userId);
        if (mentor != null) {
            List<LearningRequest> assigned = learningRequestRepository.findByAssignedMentor_Id(mentor.getId());
            for (LearningRequest request : assigned) {
                request.setAssignedMentor(null);
            }
            learningRequestRepository.saveAll(assigned);
        }

        parentDetailsRepository.deleteByUser_Id(userId);
        parentAccessService.removeAllFor(userId);
        menteeInterestRepository.deleteByUser_Id(userId);
        userProfileRepository.deleteByUser_Id(userId);

        if (mentor != null) {
            deletePackageDataForMentor(mentor.getId());
            deleteMentorEvidenceAndProfile(mentor);
        }

        deletePackageDataForMentee(userId);

        userRepository.delete(user);
        log.info("Deleted account for user {}", userId);
    }

    /** Work samples / media must go before mentor_profiles (FK from mentor_work_items). */
    private void deleteMentorEvidenceAndProfile(Mentor mentor) {
        UUID mentorId = mentor.getId();

        List<MentorWorkItem> workItems =
                mentorWorkItemRepository.findByMentorIdOrderByDisplayOrderAscCreatedAtAsc(mentorId);
        for (MentorWorkItem item : workItems) {
            safeDeleteMedia(item.getStorageKey());
        }
        mentorWorkItemRepository.deleteByMentorId(mentorId);
        entityManager.flush();

        safeDeleteMedia(mentor.getIntroVideoStorageKey());
        safeDeleteMedia(mentor.getResumeStorageKey());
        safeDeleteMedia(mentor.getPanDocumentStorageKey());
        safeDeleteMedia(mentor.getAadhaarDocumentStorageKey());

        mentorAvailabilitySnapshotRepository.deleteByMentorId(mentorId);
        try {
            mentorAvailabilityRedisRepository.upsertLiveStatus(mentorId, false, null, null, null);
        } catch (Exception e) {
            log.warn("Failed to clear Redis availability for mentor {}: {}", mentorId, e.getMessage());
        }

        mentorRepository.delete(mentor);
    }

    private void deletePackageDataForMentor(UUID mentorId) {
        if (tableExists("payments") && tableExists("purchased_learning_packages")) {
            @SuppressWarnings("unchecked")
            List<UUID> paymentIds = entityManager.createQuery(
                            "SELECT p.id FROM Payment p WHERE p.learningPackagePurchase.mentor.id = :mentorId")
                    .setParameter("mentorId", mentorId)
                    .getResultList();
            deletePaymentsByIds(paymentIds);
        }
        if (tableExists("purchased_learning_packages")) {
            entityManager.createQuery(
                            "DELETE FROM PurchasedLearningPackage p WHERE p.mentor.id = :mentorId")
                    .setParameter("mentorId", mentorId)
                    .executeUpdate();
        }
        if (tableExists("mentor_package_offerings")) {
            entityManager.createQuery(
                            "DELETE FROM MentorPackageOffering o WHERE o.mentor.id = :mentorId")
                    .setParameter("mentorId", mentorId)
                    .executeUpdate();
        }
    }

    private void deletePackageDataForMentee(UUID userId) {
        if (tableExists("payments") && tableExists("purchased_learning_packages")) {
            @SuppressWarnings("unchecked")
            List<UUID> paymentIds = entityManager.createQuery(
                            "SELECT p.id FROM Payment p WHERE p.learningPackagePurchase.mentee.id = :userId")
                    .setParameter("userId", userId)
                    .getResultList();
            deletePaymentsByIds(paymentIds);
        }
        if (tableExists("purchased_learning_packages")) {
            entityManager.createQuery(
                            "DELETE FROM PurchasedLearningPackage p WHERE p.mentee.id = :userId")
                    .setParameter("userId", userId)
                    .executeUpdate();
        }
    }

    private void deletePaymentsByIds(List<UUID> paymentIds) {
        if (paymentIds == null || paymentIds.isEmpty()) {
            return;
        }
        refundRepository.deleteByPayment_IdIn(paymentIds);
        paymentTransactionRepository.deleteByPayment_IdIn(paymentIds);
        // The bulk delete below does not wait for these on its own.
        entityManager.flush();
        entityManager.createQuery("DELETE FROM Payment p WHERE p.id IN :ids")
                .setParameter("ids", paymentIds)
                .executeUpdate();
    }

    private void safeDeleteMedia(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            mediaStorage.delete(storageKey);
        } catch (Exception e) {
            log.warn("Failed to delete media {}: {}", storageKey, e.getMessage());
        }
    }

    private boolean tableExists(String tableName) {
        Object result = entityManager.createNativeQuery(
                        "SELECT EXISTS ("
                                + "SELECT 1 FROM information_schema.tables "
                                + "WHERE table_schema = current_schema() AND table_name = :tableName"
                                + ")"
                )
                .setParameter("tableName", tableName)
                .getSingleResult();
        return Boolean.TRUE.equals(result);
    }

    private void deleteBookingsAndPayments(UUID userId, Mentor mentor) {
        Set<UUID> bookingIds = new HashSet<>();
        List<Booking> asMentee = bookingRepository.findByMentee_Id(userId);
        asMentee.forEach(b -> bookingIds.add(b.getId()));
        if (mentor != null) {
            bookingRepository.findByMentor_Id(mentor.getId()).forEach(b -> bookingIds.add(b.getId()));
        }

        if (bookingIds.isEmpty()) {
            return;
        }

        if (tableExists("payments")) {
            List<Payment> payments = paymentRepository.findByBooking_IdIn(bookingIds);
            List<UUID> paymentIds = payments.stream().map(Payment::getId).toList();
            if (!paymentIds.isEmpty()) {
                refundRepository.deleteByPayment_IdIn(paymentIds);
                paymentTransactionRepository.deleteByPayment_IdIn(paymentIds);
                paymentRepository.deleteAll(payments);
            }
        }

        List<Booking> bookings = new ArrayList<>(asMentee);
        if (mentor != null) {
            bookings.addAll(bookingRepository.findByMentor_Id(mentor.getId()));
        }
        Set<UUID> seen = new HashSet<>();
        List<Booking> unique = new ArrayList<>();
        for (Booking b : bookings) {
            if (seen.add(b.getId())) {
                unique.add(b);
            }
        }
        bookingRepository.deleteAll(unique);
    }
}
