package com.example.appchamsocbenhnhan.domain.model;

public enum AdministrationStatus {

    GIVEN("Đã cho dùng"),
    REFUSED("Người bệnh từ chối"),
    HELD("Cố ý hoãn lại"),
    NOT_AVAILABLE("Không có thuốc");

    private final String label;

    AdministrationStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static AdministrationStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (AdministrationStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean wasGiven() {
        return this == GIVEN;
    }

    public boolean needsReason() {
        return this != GIVEN;
    }

    public boolean needsCoordinatorAlert() {
        return this == REFUSED || this == NOT_AVAILABLE;
    }
}
