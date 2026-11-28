package com.example.appchamsocbenhnhan.domain.model;

public enum CaregiverStatus {

    AVAILABLE("Sẵn sàng nhận ca"),
    BUSY("Đang bận"),
    ON_LEAVE("Đang nghỉ phép"),
    INACTIVE("Ngừng hoạt động");

    private final String label;

    CaregiverStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static CaregiverStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (CaregiverStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean canBeAssigned() {
        return this == AVAILABLE || this == BUSY;
    }
}
