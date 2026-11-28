package com.example.appchamsocbenhnhan.domain.model;

public enum ClaimStatus {

    PENDING("Chờ duyệt"),
    APPROVED("Đã được nhận ca"),
    REJECTED("Không được duyệt"),
    WITHDRAWN("Đã rút đơn"),
    LOST("Ca đã có người khác");

    private final String label;

    ClaimStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ClaimStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (ClaimStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isFinal() {
        return this != PENDING;
    }
}
