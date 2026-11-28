package com.example.appchamsocbenhnhan.domain.model;

public enum RoleCode {

    ADMIN("Quản trị hệ thống"),
    COORDINATOR("Điều phối viên"),
    CAREGIVER("Điều dưỡng viên"),
    FAMILY("Người nhà");

    private final String label;

    RoleCode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static RoleCode from(String code) {
        if (code == null) {
            return null;
        }
        for (RoleCode v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
