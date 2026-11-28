package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class Handover {

    public long handoverId;

    public long fromShiftId;

    public Long toShiftId;

    public String handoverNote;

    public long createdBy;

    public String createdByName;

    public LocalDateTime createdAt;

    public Long acknowledgedBy;

    public LocalDateTime acknowledgedAt;
}
