package com.example.appchamsocbenhnhan.domain.model;

public enum ReminderSeverity {

    URGENT("Khẩn"),
    NORMAL("Bình thường"),
    LOW("Thấp");

    private final String label;

    ReminderSeverity(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ReminderSeverity from(String code) {
        if (code == null) {
            return null;
        }
        for (ReminderSeverity v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean bypassesLimits() {
        return this == URGENT;
    }
}
