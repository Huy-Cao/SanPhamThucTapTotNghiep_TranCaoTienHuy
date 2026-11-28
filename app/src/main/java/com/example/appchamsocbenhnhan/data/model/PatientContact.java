package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.Relationship;

public class PatientContact {

    public long contactId;

    public long patientId;

    public Long userId;

    public String fullName;

    public Relationship relationship;

    public String phone;

    public String email;

    public boolean isPrimary;

    public boolean canViewCare;
}
