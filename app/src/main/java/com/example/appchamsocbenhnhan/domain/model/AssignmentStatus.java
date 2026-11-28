package com.example.appchamsocbenhnhan.domain.model;

public enum AssignmentStatus {

    PENDING("Chờ xác nhận"),
    ACCEPTED("Đã nhận"),
    REJECTED("Đã từ chối"),
    REPLACED("Đã thay người"),
    CANCELLED("Đã huỷ");

    private final String label;

    AssignmentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static AssignmentStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (AssignmentStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isLive() {
        return this == PENDING || this == ACCEPTED;
    }

    public boolean canRespond() {
        return this == PENDING;
    }
}
