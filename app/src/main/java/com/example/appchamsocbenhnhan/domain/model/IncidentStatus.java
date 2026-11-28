package com.example.appchamsocbenhnhan.domain.model;

public enum IncidentStatus {

    OPEN("Đang mở"),
    INVESTIGATING("Đang xử lý"),
    RESOLVED("Đã xử lý"),
    CLOSED("Đã đóng");

    private final String label;

    IncidentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static IncidentStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (IncidentStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isOpen() {
        return this == OPEN || this == INVESTIGATING;
    }

    public boolean requiresResolution() {
        return this == RESOLVED || this == CLOSED;
    }

    public boolean canMoveTo(IncidentStatus next) {
        if (next == null || next == this || this == CLOSED) {
            return false;
        }
        switch (this) {
            case OPEN:
                return next == INVESTIGATING || next == RESOLVED;
            case INVESTIGATING:
                return next == RESOLVED;
            case RESOLVED:
                return next == CLOSED;
            default:
                return false;
        }
    }
}
