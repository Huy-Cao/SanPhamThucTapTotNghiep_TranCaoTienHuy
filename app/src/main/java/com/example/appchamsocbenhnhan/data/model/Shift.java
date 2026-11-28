package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.AssignmentStatus;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Shift {

    public long shiftId;

    public long carePlanId;

    public long patientId;

    public String patientName;

    public String patientAddress;

    public String serviceName;

    public LocalDateTime startAt;

    public LocalDateTime endAt;

    public ShiftStatus status;

    public String cancelReason;

    public String note;

    public Long assignmentId;

    public Long caregiverId;

    public String caregiverName;

    public AssignmentStatus assignmentStatus;

    public BigDecimal agreedRate;

    public LocalDateTime checkInAt;

    public LocalDateTime checkOutAt;

    public boolean canCheckInNow;

    public String checkInWindowHint;

    public String contactName;
    public String contactRelationship;
    public String contactPhone;

    public double scheduledHours() {
        if (startAt == null || endAt == null) {
            return 0;
        }
        return java.time.Duration.between(startAt, endAt).toMinutes() / 60.0;
    }

    public double actualHours() {
        if (checkInAt == null || checkOutAt == null) {
            return 0;
        }
        return java.time.Duration.between(checkInAt, checkOutAt).toMinutes() / 60.0;
    }

    public boolean isAssigned() {
        return caregiverId != null;
    }

    public boolean isToday() {
        return startAt != null && startAt.toLocalDate().equals(java.time.LocalDate.now());
    }
}
