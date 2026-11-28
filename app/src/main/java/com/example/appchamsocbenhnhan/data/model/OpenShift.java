package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class OpenShift {

    public long shiftId;
    public long patientId;
    public String patientName;

    public String areaHint;

    public String serviceName;
    public LocalDateTime startAt;
    public LocalDateTime endAt;
    public String note;

    public int pendingClaims;

    public boolean alreadyClaimed;

    public int previousShiftsWithPatient;

    public double hours() {
        if (startAt == null || endAt == null) {
            return 0;
        }
        return java.time.Duration.between(startAt, endAt).toMinutes() / 60.0;
    }

    public boolean isFamiliarPatient() {
        return previousShiftsWithPatient > 0;
    }
}
