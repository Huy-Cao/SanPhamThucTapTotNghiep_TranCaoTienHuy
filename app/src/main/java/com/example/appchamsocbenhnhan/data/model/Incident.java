package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.IncidentType;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import java.time.LocalDateTime;

public class Incident {

    public long incidentId;

    public String incidentCode;

    public long patientId;

    public String patientName;

    public Long shiftId;

    public long reportedBy;

    public String reporterName;

    public IncidentType type;

    public Severity severity;

    public LocalDateTime occurredAt;

    public String description;

    public IncidentStatus status;

    public Long assignedTo;

    public String assigneeName;

    public String resolution;

    public LocalDateTime resolvedAt;

    public LocalDateTime closedAt;

    public LocalDateTime createdAt;

    public int attachmentCount;
}
