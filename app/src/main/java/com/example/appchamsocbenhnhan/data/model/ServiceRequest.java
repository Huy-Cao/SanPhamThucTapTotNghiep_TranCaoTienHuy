package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ServiceRequest {

    public long requestId;

    public String requestCode;

    public long patientId;

    public String patientName;

    public int serviceTypeId;

    public String serviceName;

    public long requestedBy;

    public LocalDate startDate;

    public LocalDate endDate;

    public BigDecimal hoursPerDay;

    public BigDecimal agreedHourlyRate;

    public RequestStatus status;

    public Long approvedBy;

    public LocalDateTime approvedAt;

    public String rejectReason;

    public String note;

    public LocalDateTime createdAt;

    public long totalDays() {
        if (startDate == null || endDate == null) {
            return 0;
        }
        return java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    public java.math.BigDecimal estimatedCost() {
        if (hoursPerDay == null || agreedHourlyRate == null) {
            return java.math.BigDecimal.ZERO;
        }
        return agreedHourlyRate
                .multiply(hoursPerDay)
                .multiply(java.math.BigDecimal.valueOf(totalDays()));
    }
}
