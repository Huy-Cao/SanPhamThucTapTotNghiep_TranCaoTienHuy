package com.example.appchamsocbenhnhan.data.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class VitalReading {

    public long careRecordId;
    public long patientId;
    public LocalDateTime recordedAt;

    public Integer systolic;
    public Integer diastolic;
    public Integer pulse;
    public BigDecimal temperature;

    public boolean hasBloodPressure() {
        return systolic != null;
    }
}
