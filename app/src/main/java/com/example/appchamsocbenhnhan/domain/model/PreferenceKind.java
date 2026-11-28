package com.example.appchamsocbenhnhan.domain.model;

public enum PreferenceKind {

    PREFERRED("Ưu tiên người này"),
    BLOCKED("Không phân công người này");

    private final String label;

    PreferenceKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static PreferenceKind from(String code) {
        if (code == null) {
            return null;
        }
        for (PreferenceKind v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
