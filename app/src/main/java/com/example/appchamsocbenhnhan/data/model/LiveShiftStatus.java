package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class LiveShiftStatus {

    public boolean hasActiveShift;

    public long shiftId;
    public String caregiverName;
    public LocalDateTime scheduledStart;
    public LocalDateTime scheduledEnd;
    public LocalDateTime checkInAt;

    public int totalTasks;
    public int doneTasks;

    public LocalDateTime nextShiftStart;

    public int progressPercent() {
        if (totalTasks <= 0) {
            return 0;
        }
        return (int) Math.round(doneTasks * 100.0 / totalTasks);
    }

    public boolean hasArrived() {
        return checkInAt != null;
    }
}
