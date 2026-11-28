package com.example.appchamsocbenhnhan.domain.model;

public enum Proficiency {

    BASIC("Cơ bản"),
    INTERMEDIATE("Khá"),
    ADVANCED("Thành thạo");

    private final String label;

    Proficiency(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Proficiency from(String code) {
        if (code == null) {
            return null;
        }
        for (Proficiency v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
