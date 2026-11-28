package com.example.appchamsocbenhnhan.domain.model;

public enum TimesheetStatus {

    DRAFT("Đang nhập"),
    LOCKED("Đã chốt");

    private final String label;

    TimesheetStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static TimesheetStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (TimesheetStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isEditable() {
        return this == DRAFT;
    }
}
