package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.FeedbackStatus;

import java.time.LocalDateTime;

public class ShiftFeedback {

    public long feedbackId;
    public long shiftId;
    public LocalDateTime shiftStart;
    public String patientName;
    public String caregiverName;

    public long ratedBy;
    public String ratedByName;
    public int rating;
    public String comment;

    public FeedbackStatus status;
    public String handledByName;
    public LocalDateTime handledAt;
    public String handlingNote;

    public LocalDateTime createdAt;
    public LocalDateTime updatedAt;

    public boolean editable;

    public String notEditableReason;

    public boolean needsAttention() {
        return rating <= 2 && status != FeedbackStatus.RESOLVED;
    }
}
