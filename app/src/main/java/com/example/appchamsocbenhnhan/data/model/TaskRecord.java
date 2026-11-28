package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class TaskRecord {

    public long taskRecordId;

    public long shiftId;

    public long planTaskId;

    public String taskName;

    public boolean mandatory;

    public boolean done;

    public LocalDateTime doneAt;

    public String note;
}
