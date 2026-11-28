package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;

import java.time.LocalDateTime;

public class PatientPreference {

    public long preferenceId;
    public long patientId;
    public String patientName;
    public long caregiverId;
    public String caregiverName;
    public String caregiverCode;

    public PreferenceKind kind;
    public String reason;
    public boolean active;

    public String createdByName;
    public LocalDateTime createdAt;
    public String revokedByName;
    public LocalDateTime revokedAt;
    public String revokeReason;

    public boolean isBlocked() {
        return active && kind == PreferenceKind.BLOCKED;
    }

    public boolean isPreferred() {
        return active && kind == PreferenceKind.PREFERRED;
    }
}
