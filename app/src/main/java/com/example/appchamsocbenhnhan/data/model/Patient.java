package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.Gender;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Patient {

    public long patientId;

    public String patientCode;

    public String fullName;

    public LocalDate dateOfBirth;

    public Gender gender;

    public String phone;

    public String addressLine;

    public Integer districtId;

    public String districtName;

    public String note;

    public EntityStatus status;

    public String photoUrl;

    public Double latitude;
    public Double longitude;

    public boolean hasCoords() {
        return com.example.appchamsocbenhnhan.core.util.Geo.isValid(latitude, longitude);
    }

    public LocalDateTime createdAt;

    public int age() {
        if (dateOfBirth == null) {
            return -1;
        }
        return java.time.Period.between(dateOfBirth, java.time.LocalDate.now()).getYears();
    }

    public boolean isActive() {
        return status == EntityStatus.ACTIVE;
    }
}
