package com.example.appchamsocbenhnhan.domain.model;

public enum Relationship {

    SON("Con trai"),
    DAUGHTER("Con gái"),
    SPOUSE("Vợ hoặc chồng"),
    GUARDIAN("Người giám hộ"),
    OTHER("Khác");

    private final String label;

    Relationship(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Relationship from(String code) {
        if (code == null) {
            return null;
        }
        for (Relationship v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
