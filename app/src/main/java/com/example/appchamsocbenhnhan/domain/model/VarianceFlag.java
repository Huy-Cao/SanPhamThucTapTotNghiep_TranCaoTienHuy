package com.example.appchamsocbenhnhan.domain.model;

public enum VarianceFlag {

    OVER_SCHEDULE("Làm quá giờ theo lịch"),
    UNDER_SCHEDULE("Làm thiếu giờ theo lịch"),
    NO_CHECKOUT("Không có giờ kết thúc"),
    MANUAL("Dòng nhập tay");

    private final String label;

    VarianceFlag(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static VarianceFlag from(String code) {
        if (code == null) {
            return null;
        }
        for (VarianceFlag v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
