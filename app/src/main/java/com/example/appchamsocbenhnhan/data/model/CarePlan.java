package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDate;

public class CarePlan {

    public long carePlanId;

    public long requestId;

    public long patientId;

    public String patientName;

    public int versionNo;

    public LocalDate effectiveFrom;

    public LocalDate effectiveTo;

    public String goal;

    public String status;

    public int serviceTypeId;

    public String serviceName;

    public boolean covers(java.time.LocalDate day) {
        return day != null && effectiveFrom != null && effectiveTo != null
                && !day.isBefore(effectiveFrom) && !day.isAfter(effectiveTo);
    }
}
