package com.mentormarketplace.booking.repository;

import com.mentormarketplace.booking.model.SessionReport;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionReportRepository extends JpaRepository<SessionReport, UUID> {
}
