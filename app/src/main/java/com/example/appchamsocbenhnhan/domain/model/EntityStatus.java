package com.example.appchamsocbenhnhan.domain.model;

public enum EntityStatus {

    ACTIVE("Đang sử dụng"),
    INACTIVE("Ngừng sử dụng");

    private final String label;

    EntityStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static EntityStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (EntityStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
