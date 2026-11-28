package com.example.appchamsocbenhnhan.domain.model;

public enum ReminderType {

    SHIFT_UNCONFIRMED("Ca chưa xác nhận"),
    SHIFT_UPCOMING("Ca sắp tới"),
    CERT_EXPIRY("Chứng chỉ sắp hết hạn"),
    ASSESSMENT_DUE("Đánh giá quá hạn"),
    VITAL_TREND("Chỉ số cần theo dõi");

    private final String label;

    ReminderType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ReminderType from(String code) {
        if (code == null) {
            return null;
        }
        for (ReminderType v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public ReminderSeverity severity() {
        switch (this) {
            case SHIFT_UNCONFIRMED:
                return ReminderSeverity.URGENT;
            case SHIFT_UPCOMING:
            case CERT_EXPIRY:
            case VITAL_TREND:
                return ReminderSeverity.NORMAL;
            default:
                return ReminderSeverity.LOW;
        }
    }
}
