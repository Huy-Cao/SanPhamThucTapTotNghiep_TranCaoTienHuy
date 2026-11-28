package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.MedicationRoute;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Medication {

    public long medicationId;
    public long patientId;
    public String drugName;
    public String dose;
    public MedicationRoute route;
    public String frequency;
    public String instruction;
    public String prescribedBy;

    public LocalDate startDate;
    public LocalDate endDate;
    public boolean active;

    public String createdByName;
    public LocalDateTime createdAt;
    public String stoppedByName;
    public LocalDateTime stoppedAt;
    public String stopReason;

    public String display() {
        return drugName + " · " + dose
                + (route == null ? "" : " · " + route.label().toLowerCase(java.util.Locale.ROOT));
    }

    public boolean isActiveOn(LocalDate d) {
        if (!active || d == null) {
            return false;
        }
        if (startDate != null && d.isBefore(startDate)) {
            return false;
        }
        return endDate == null || !d.isAfter(endDate);
    }
}
