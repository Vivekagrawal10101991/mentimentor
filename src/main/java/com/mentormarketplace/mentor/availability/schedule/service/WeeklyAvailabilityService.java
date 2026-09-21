package com.mentormarketplace.mentor.availability.schedule.service;

import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.mentor.availability.schedule.dto.ReplaceWeeklyAvailabilityRequest;
import com.mentormarketplace.mentor.availability.schedule.dto.WeeklyAvailabilityData;
import com.mentormarketplace.mentor.availability.schedule.dto.WeeklyAvailabilityWindowData;
import com.mentormarketplace.mentor.availability.schedule.dto.WeeklyAvailabilityWindowRequest;
import com.mentormarketplace.mentor.availability.schedule.model.MentorWeeklyAvailabilityWindow;
import com.mentormarketplace.mentor.availability.schedule.repository.MentorWeeklyAvailabilityWindowRepository;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.mentor.repository.MentorRepository;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WeeklyAvailabilityService {

    private final MentorRepository mentorRepository;
    private final MentorWeeklyAvailabilityWindowRepository windowRepository;

    public WeeklyAvailabilityService(
            MentorRepository mentorRepository,
            MentorWeeklyAvailabilityWindowRepository windowRepository
    ) {
        this.mentorRepository = mentorRepository;
        this.windowRepository = windowRepository;
    }

    @Transactional(readOnly = true)
    public WeeklyAvailabilityData getForMentor(UUID mentorId) {
        requireMentorById(mentorId);
        List<MentorWeeklyAvailabilityWindow> windows =
                windowRepository.findByMentor_IdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(mentorId);
        return toData(windows);
    }

    @Transactional(readOnly = true)
    public WeeklyAvailabilityData getForMentorUser(UUID mentorUserId) {
        Mentor mentor = requireMentorByUser(mentorUserId);
        List<MentorWeeklyAvailabilityWindow> windows =
                windowRepository.findByMentor_IdOrderByDayOfWeekAscStartTimeAsc(mentor.getId());
        return toData(windows);
    }

    @Transactional
    public WeeklyAvailabilityData replaceForMentorUser(
            UUID mentorUserId,
            ReplaceWeeklyAvailabilityRequest request
    ) {
        Mentor mentor = requireMentorByUser(mentorUserId);
        ZoneId zone = parseZone(request.timezone());

        for (WeeklyAvailabilityWindowRequest w : request.windows()) {
            validateWindow(w);
        }

        windowRepository.deleteByMentor_Id(mentor.getId());
        windowRepository.flush();

        List<MentorWeeklyAvailabilityWindow> saved = new ArrayList<>();
        for (WeeklyAvailabilityWindowRequest w : request.windows()) {
            MentorWeeklyAvailabilityWindow entity = new MentorWeeklyAvailabilityWindow();
            entity.setMentor(mentor);
            entity.setDayOfWeek(w.dayOfWeek());
            entity.setStartTime(w.startTime());
            entity.setEndTime(w.endTime());
            entity.setTimezone(zone.getId());
            entity.setSessionDurationMinutes(
                    w.sessionDurationMinutes() != null ? w.sessionDurationMinutes() : 60);
            entity.setBufferMinutes(w.bufferMinutes() != null ? w.bufferMinutes() : 0);
            entity.setActive(true);
            saved.add(windowRepository.save(entity));
        }
        return toData(saved);
    }

    private WeeklyAvailabilityData toData(List<MentorWeeklyAvailabilityWindow> windows) {
        String timezone = windows.isEmpty() ? "UTC" : windows.getFirst().getTimezone();
        List<WeeklyAvailabilityWindowData> data = windows.stream()
                .map(w -> new WeeklyAvailabilityWindowData(
                        w.getId(),
                        w.getDayOfWeek(),
                        w.getStartTime(),
                        w.getEndTime(),
                        w.getTimezone(),
                        w.getSessionDurationMinutes(),
                        w.getBufferMinutes(),
                        w.isActive()
                ))
                .toList();
        return new WeeklyAvailabilityData(timezone, data);
    }

    private void validateWindow(WeeklyAvailabilityWindowRequest w) {
        if (!w.endTime().isAfter(w.startTime())) {
            throw new BadRequestException("Availability window endTime must be after startTime");
        }
        int duration = w.sessionDurationMinutes() != null ? w.sessionDurationMinutes() : 60;
        if (w.startTime().plusMinutes(duration).isAfter(w.endTime())) {
            throw new BadRequestException(
                    "Availability window is shorter than sessionDurationMinutes");
        }
    }

    private ZoneId parseZone(String timezone) {
        try {
            return ZoneId.of(timezone.trim());
        } catch (DateTimeException e) {
            throw new BadRequestException("Invalid timezone: " + timezone);
        }
    }

    private Mentor requireMentorByUser(UUID mentorUserId) {
        return mentorRepository.findByUserId(mentorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor profile not found"));
    }

    private Mentor requireMentorById(UUID mentorId) {
        return mentorRepository.findById(mentorId)
                .orElseThrow(() -> new ResourceNotFoundException("Mentor not found: " + mentorId));
    }
}
