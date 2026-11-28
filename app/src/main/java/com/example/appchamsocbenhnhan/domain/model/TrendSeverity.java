package com.example.appchamsocbenhnhan.domain.model;

public enum TrendSeverity {

    WATCH("Nên theo dõi"),
    CONCERN("Cần xem sớm"),
    URGENT("Cần xem ngay");

    private final String label;

    TrendSeverity(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static TrendSeverity from(String code) {
        if (code == null) {
            return null;
        }
        for (TrendSeverity v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
