package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.ClaimStatus;

import java.time.LocalDateTime;

public class ShiftClaim {

    public long claimId;
    public long shiftId;
    public long caregiverId;
    public String caregiverName;
    public String caregiverCode;
    public int caregiverYearsOfExp;

    public String patientName;
    public String serviceName;
    public LocalDateTime shiftStart;
    public LocalDateTime shiftEnd;

    public String note;
    public ClaimStatus status;
    public LocalDateTime claimedAt;
    public String decidedByName;
    public LocalDateTime decidedAt;
    public String decisionNote;

    public double shiftHours() {
        if (shiftStart == null || shiftEnd == null) {
            return 0;
        }
        return java.time.Duration.between(shiftStart, shiftEnd).toMinutes() / 60.0;
    }
}
