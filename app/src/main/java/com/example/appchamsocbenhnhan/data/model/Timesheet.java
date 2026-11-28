package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.TimesheetStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class Timesheet {

    public long timesheetId;
    public long caregiverId;
    public String caregiverName;
    public String caregiverCode;

    public LocalDate periodStart;
    public LocalDate periodEnd;
    public TimesheetStatus status;

    public BigDecimal regularHours;

    public BigDecimal overtimeHours;

    public BigDecimal totalAmount;
    public String note;

    public String generatedByName;
    public LocalDateTime generatedAt;
    public String lockedByName;
    public LocalDateTime lockedAt;

    public List<TimesheetLine> lines;

    public boolean isLocked() {
        return status == TimesheetStatus.LOCKED;
    }

    public BigDecimal totalHours() {
        BigDecimal r = regularHours == null ? BigDecimal.ZERO : regularHours;
        BigDecimal o = overtimeHours == null ? BigDecimal.ZERO : overtimeHours;
        return r.add(o);
    }

    public int unreviewedCount() {
        if (lines == null) {
            return 0;
        }
        int n = 0;
        for (TimesheetLine l : lines) {
            if (l.active && l.needsReview()) {
                n++;
            }
        }
        return n;
    }
}
