package com.example.appchamsocbenhnhan.domain.model;

public enum IncidentType {

    FALL("Té ngã"),
    FEVER("Sốt"),
    DIZZINESS("Chóng mặt"),
    MISSED_MEDICATION("Quên uống thuốc"),
    OTHER("Khác");

    private final String label;

    IncidentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static IncidentType from(String code) {
        if (code == null) {
            return null;
        }
        for (IncidentType v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
