package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public class Caregiver {

    public long caregiverId;

    public long userId;

    public String caregiverCode;

    public String fullName;

    public String phone;

    public String avatarUrl;

    public LocalDate hireDate;

    public int yearsOfExp;

    public BigDecimal hourlyRate;

    public String bio;

    public CaregiverStatus status;

    public int skillCount;

    public LocalDate nearestCertExpiry;

    public boolean hasExpiringCertificate() {
        if (nearestCertExpiry == null) {
            return false;
        }
        java.time.LocalDate today = java.time.LocalDate.now();
        return !nearestCertExpiry.isBefore(today)
                && nearestCertExpiry.isBefore(today.plusDays(30));
    }

    public boolean hasExpiredCertificate() {
        return nearestCertExpiry != null && nearestCertExpiry.isBefore(java.time.LocalDate.now());
    }
}
