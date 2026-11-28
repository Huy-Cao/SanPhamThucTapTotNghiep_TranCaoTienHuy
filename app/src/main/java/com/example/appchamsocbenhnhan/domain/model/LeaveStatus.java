package com.example.appchamsocbenhnhan.domain.model;

public enum LeaveStatus {

    PENDING("Chờ duyệt"),
    APPROVED("Đã duyệt"),
    REJECTED("Đã từ chối"),
    CANCELLED("Đã huỷ");

    private final String label;

    LeaveStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static LeaveStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (LeaveStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isFinal() {
        return this == REJECTED || this == CANCELLED;
    }

    public boolean canMoveTo(LeaveStatus to) {
        if (to == null || to == this) {
            return false;
        }
        switch (this) {
            case PENDING:
                return to == APPROVED || to == REJECTED || to == CANCELLED;
            case APPROVED:

                return to == CANCELLED;
            default:
                return false;
        }
    }
}
