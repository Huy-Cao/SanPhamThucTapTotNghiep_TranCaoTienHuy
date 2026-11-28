package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.AdministrationStatus;

import java.time.LocalDateTime;

public class MedicationAdministration {

    public long adminId;
    public long medicationId;
    public String drugName;
    public String dose;
    public long shiftId;

    public AdministrationStatus status;
    public LocalDateTime administeredAt;
    public String reason;

    public String patientWords;

    public boolean notifiedCoordinator;
    public String recordedByName;
    public LocalDateTime recordedAt;
}
