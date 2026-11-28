package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.LeaveStatus;
import com.example.appchamsocbenhnhan.domain.model.LeaveType;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class LeaveRequest {

    public long leaveId;
    public long caregiverId;
    public String caregiverName;
    public String caregiverCode;

    public LocalDate fromDate;
    public LocalDate toDate;
    public LeaveType type;
    public String reason;
    public LeaveStatus status;

    public LocalDateTime requestedAt;
    public String decidedByName;
    public LocalDateTime decidedAt;
    public String decisionNote;

    public int totalDays() {
        if (fromDate == null || toDate == null) {
            return 0;
        }
        return (int) (toDate.toEpochDay() - fromDate.toEpochDay()) + 1;
    }

    public boolean hasStarted() {
        return fromDate != null && !fromDate.isAfter(LocalDate.now());
    }

    public boolean coversDate(LocalDate d) {
        return d != null && fromDate != null && toDate != null
                && !d.isBefore(fromDate) && !d.isAfter(toDate);
    }
}
