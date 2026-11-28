package com.example.appchamsocbenhnhan.domain.model;

public enum FeedbackStatus {

    NEW("Chưa xem"),
    ACKNOWLEDGED("Đã tiếp nhận"),
    RESOLVED("Đã xử lý");

    private final String label;

    FeedbackStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static FeedbackStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (FeedbackStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isFinal() {
        return this == RESOLVED;
    }

    public boolean canMoveTo(FeedbackStatus to) {
        if (to == null || to == this) {
            return false;
        }
        switch (this) {
            case NEW:
                return to == ACKNOWLEDGED || to == RESOLVED;
            case ACKNOWLEDGED:
                return to == RESOLVED;
            default:
                return false;
        }
    }
}
