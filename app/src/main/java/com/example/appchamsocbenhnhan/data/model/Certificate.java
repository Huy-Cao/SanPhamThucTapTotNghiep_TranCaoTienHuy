package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDate;

public class Certificate {

    public long certificateId;

    public long caregiverId;

    public String certificateName;

    public String issuedBy;

    public LocalDate issueDate;

    public LocalDate expiryDate;

    public String fileUrl;

    public boolean isExpired() {
        return expiryDate != null && expiryDate.isBefore(java.time.LocalDate.now());
    }

    public boolean isExpiringSoon() {
        if (expiryDate == null || isExpired()) {
            return false;
        }
        return expiryDate.isBefore(java.time.LocalDate.now().plusDays(30));
    }
}
