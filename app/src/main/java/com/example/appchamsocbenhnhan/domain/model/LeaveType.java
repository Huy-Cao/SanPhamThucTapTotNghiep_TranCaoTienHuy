package com.example.appchamsocbenhnhan.domain.model;

public enum LeaveType {

    ANNUAL("Nghỉ phép năm"),
    SICK("Nghỉ ốm"),
    PERSONAL("Việc riêng"),
    EMERGENCY("Việc đột xuất");

    private final String label;

    LeaveType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static LeaveType from(String code) {
        if (code == null) {
            return null;
        }
        for (LeaveType v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean allowBackdating() {
        return this == SICK || this == EMERGENCY;
    }
}
