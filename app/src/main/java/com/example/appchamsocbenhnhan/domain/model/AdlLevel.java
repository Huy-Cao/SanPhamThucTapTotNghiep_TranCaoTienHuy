package com.example.appchamsocbenhnhan.domain.model;

public enum AdlLevel {

    INDEPENDENT("Tự làm được"),
    NEEDS_SUPERVISION("Cần nhắc nhở"),
    NEEDS_ASSISTANCE("Cần hỗ trợ"),
    DEPENDENT("Phụ thuộc hoàn toàn");

    private final String label;

    AdlLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static AdlLevel from(String code) {
        if (code == null) {
            return null;
        }
        for (AdlLevel v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
