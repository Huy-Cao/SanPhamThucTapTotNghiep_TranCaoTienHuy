package com.example.appchamsocbenhnhan.domain.model;

public enum CaptureMode {

    ONLINE("Trực tuyến", false),

    OFFLINE("Ngoại tuyến, đồng bộ sau", true),

    MANUAL("Nhập tay bổ sung", true);

    private final String label;
    private final boolean needsReason;

    CaptureMode(String label, boolean needsReason) {
        this.label = label;
        this.needsReason = needsReason;
    }

    public String label() {
        return label;
    }

    public boolean needsReason() {
        return needsReason;
    }

    public static CaptureMode from(String code) {
        if (code == null) {
            return null;
        }
        for (CaptureMode v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
