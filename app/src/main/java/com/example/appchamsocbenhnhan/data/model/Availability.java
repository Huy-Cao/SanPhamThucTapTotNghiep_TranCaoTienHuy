package com.example.appchamsocbenhnhan.data.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public class Availability {

    public long availabilityId;
    public long caregiverId;

    public int dayOfWeek;

    public LocalTime startTime;
    public LocalTime endTime;
    public LocalDate effectiveFrom;

    public LocalDate effectiveTo;

    public String note;

    public boolean isOpen() {
        return effectiveTo == null;
    }

    public DayOfWeek day() {
        return DayOfWeek.of(dayOfWeek);
    }

    public boolean covers(LocalDate date, LocalTime from, LocalTime to) {
        if (date == null || from == null || to == null) {
            return false;
        }
        if (date.getDayOfWeek().getValue() != dayOfWeek) {
            return false;
        }
        if (effectiveFrom != null && date.isBefore(effectiveFrom)) {
            return false;
        }
        if (effectiveTo != null && date.isAfter(effectiveTo)) {
            return false;
        }
        return !from.isBefore(startTime) && !to.isAfter(endTime);
    }
}
