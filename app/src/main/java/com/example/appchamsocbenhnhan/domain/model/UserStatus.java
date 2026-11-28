package com.example.appchamsocbenhnhan.domain.model;

public enum UserStatus {

    ACTIVE("Đang hoạt động"),
    LOCKED("Đã khoá"),
    INACTIVE("Ngừng hoạt động");

    private final String label;

    UserStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static UserStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (UserStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
