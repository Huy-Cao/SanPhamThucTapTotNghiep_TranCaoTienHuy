package com.example.appchamsocbenhnhan.domain.model;

public enum RequestStatus {

    PENDING("Chờ xử lý"),
    ASSESSING("Đang đánh giá"),
    APPROVED("Đã duyệt"),
    REJECTED("Đã từ chối"),
    SCHEDULED("Đã lên lịch"),
    ACTIVE("Đang thực hiện"),
    COMPLETED("Đã hoàn thành"),
    CANCELLED("Đã huỷ");

    private final String label;

    RequestStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static RequestStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (RequestStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isFinal() {
        return this == REJECTED || this == COMPLETED || this == CANCELLED;
    }

    public boolean canEditPricing() {
        return this == PENDING || this == ASSESSING;
    }

    public boolean canMoveTo(RequestStatus next) {
        if (next == null || next == this || this.isFinal()) {
            return false;
        }
        if (next == CANCELLED) {
            return true;
        }
        switch (this) {
            case PENDING:
                return next == ASSESSING || next == APPROVED || next == REJECTED;
            case ASSESSING:
                return next == APPROVED || next == REJECTED;
            case APPROVED:
                return next == SCHEDULED;
            case SCHEDULED:
                return next == ACTIVE;
            case ACTIVE:
                return next == COMPLETED;
            default:
                return false;
        }
    }
}
