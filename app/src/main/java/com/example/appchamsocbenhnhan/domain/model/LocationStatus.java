package com.example.appchamsocbenhnhan.domain.model;

public enum LocationStatus {

    VERIFIED("Đã xác thực", false),

    OUT_OF_RANGE("Ngoài phạm vi", true),

    LOW_ACCURACY("Sai số quá lớn", true),

    NO_LOCATION("Không lấy được vị trí", true),

    NO_PATIENT_COORDS("Hồ sơ chưa có toạ độ", true),

    MOCKED("Vị trí giả lập", true);

    private final String label;
    private final boolean needsReview;

    LocationStatus(String label, boolean needsReview) {
        this.label = label;
        this.needsReview = needsReview;
    }

    public String label() {
        return label;
    }

    public boolean needsReview() {
        return needsReview;
    }

    public static LocationStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (LocationStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
