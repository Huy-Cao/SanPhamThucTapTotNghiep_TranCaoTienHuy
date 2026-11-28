package com.example.appchamsocbenhnhan.domain.model;

public enum Severity {

    LOW("Nhẹ"),
    MEDIUM("Trung bình"),
    HIGH("Nặng"),
    CRITICAL("Nguy kịch");

    private final String label;

    Severity(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Severity from(String code) {
        if (code == null) {
            return null;
        }
        for (Severity v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isUrgent() {
        return this == HIGH || this == CRITICAL;
    }
}
