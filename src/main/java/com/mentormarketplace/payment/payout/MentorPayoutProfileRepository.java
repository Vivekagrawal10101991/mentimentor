package com.mentormarketplace.payment.payout;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MentorPayoutProfileRepository extends JpaRepository<MentorPayoutProfile, UUID> {

    Optional<MentorPayoutProfile> findByMentor_Id(UUID mentorId);

    Optional<MentorPayoutProfile> findByCashfreeVendorId(String cashfreeVendorId);
}
