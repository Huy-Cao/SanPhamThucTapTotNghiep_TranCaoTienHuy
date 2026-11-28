package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.VarianceFlag;

import java.math.BigDecimal;
import java.time.LocalDate;

public class TimesheetLine {

    public long lineId;
    public long timesheetId;
    public long shiftId;
    public LocalDate workDate;
    public String patientName;

    public BigDecimal scheduledHours;
    public BigDecimal actualHours;

    public BigDecimal payableHours;

    public BigDecimal agreedRate;

    public BigDecimal amount;
    public VarianceFlag flag;
    public String reviewNote;
    public boolean active;

    public boolean needsReview() {
        return flag != null && (reviewNote == null || reviewNote.trim().isEmpty());
    }
}
