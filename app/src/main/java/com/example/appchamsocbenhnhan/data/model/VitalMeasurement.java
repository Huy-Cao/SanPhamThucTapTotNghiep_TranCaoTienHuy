package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.VitalSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class VitalMeasurement {

    public long readingId;
    public long shiftId;
    public long patientId;
    public long caregiverId;

    public Integer systolic;
    public Integer diastolic;
    public Integer pulse;
    public BigDecimal temperature;
    public Integer spo2;
    public BigDecimal weightKg;

    public VitalSource source;
    public String deviceModel;
    public String deviceId;

    public LocalDateTime measuredAt;
    public LocalDateTime recordedAt;
    public String note;

    public boolean abnormal;

    public boolean isEmpty() {
        return systolic == null && pulse == null && temperature == null
                && spo2 == null && weightKg == null;
    }

    public String describe() {
        StringBuilder sb = new StringBuilder();
        if (systolic != null && diastolic != null) {
            sb.append("huyết áp ").append(systolic).append('/').append(diastolic);
        }
        if (pulse != null) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append("mạch ").append(pulse);
        }
        if (temperature != null) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append("nhiệt độ ").append(temperature);
        }
        if (spo2 != null) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append("SpO2 ").append(spo2).append('%');
        }
        if (weightKg != null) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append("cân nặng ").append(weightKg).append(" kg");
        }
        return sb.length() == 0 ? "không có chỉ số" : sb.toString();
    }
}
