package com.mentormarketplace.mentor.availability.schedule.dto;

import java.time.Instant;

public record BookableSlotData(Instant startTime, Instant endTime) {
}
