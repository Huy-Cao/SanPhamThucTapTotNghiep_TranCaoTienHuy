package com.example.appchamsocbenhnhan.domain.model;

public enum ConditionCode {

    STABLE("Ổn định"),
    IMPROVED("Tiến triển tốt"),
    WORSE("Xấu đi"),
    CRITICAL("Nguy kịch");

    private final String label;

    ConditionCode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ConditionCode from(String code) {
        if (code == null) {
            return null;
        }
        for (ConditionCode v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean needsAttention() {
        return this == WORSE || this == CRITICAL;
    }
}
