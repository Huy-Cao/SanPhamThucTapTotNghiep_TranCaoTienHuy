package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import java.time.LocalDateTime;

public class CareRecord {

    public long careRecordId;

    public com.example.appchamsocbenhnhan.domain.model.NoteSource noteSource;

    public String voiceRawText;

    public long shiftId;

    public long caregiverId;

    public long patientId;

    public ConditionCode condition;

    public Integer systolicBp;

    public Integer diastolicBp;

    public Integer pulse;

    public java.math.BigDecimal temperatureC;

    public String note;

    public LocalDateTime recordedAt;

    public boolean hasVitals() {
        return systolicBp != null || diastolicBp != null
                || pulse != null || temperatureC != null;
    }
}
