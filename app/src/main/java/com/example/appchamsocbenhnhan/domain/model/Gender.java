package com.example.appchamsocbenhnhan.domain.model;

public enum Gender {

    MALE("Nam"),
    FEMALE("Nữ"),
    OTHER("Khác");

    private final String label;

    Gender(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Gender from(String code) {
        if (code == null) {
            return null;
        }
        for (Gender v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
