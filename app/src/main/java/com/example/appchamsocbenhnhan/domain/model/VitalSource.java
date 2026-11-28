package com.example.appchamsocbenhnhan.domain.model;

public enum VitalSource {

    MANUAL("Nhập tay"),

    DEVICE("Thiết bị đo");

    private final String label;

    VitalSource(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static VitalSource from(String code) {
        if (code == null) {
            return null;
        }
        for (VitalSource v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
