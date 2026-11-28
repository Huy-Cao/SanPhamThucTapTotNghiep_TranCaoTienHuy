package com.example.appchamsocbenhnhan.domain.model;

public enum MedicationRoute {

    ORAL("Uống"),
    TOPICAL("Bôi ngoài da"),
    INJECTION("Tiêm"),
    INHALED("Hít"),
    OTHER("Khác");

    private final String label;

    MedicationRoute(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static MedicationRoute from(String code) {
        if (code == null) {
            return null;
        }
        for (MedicationRoute v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
