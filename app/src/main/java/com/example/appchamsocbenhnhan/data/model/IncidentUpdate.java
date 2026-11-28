package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import java.time.LocalDateTime;

public class IncidentUpdate {

    public long updateId;

    public long incidentId;

    public IncidentStatus fromStatus;

    public IncidentStatus toStatus;

    public String actionNote;

    public long updatedBy;

    public String updatedByName;

    public LocalDateTime updatedAt;
}
