package com.example.appchamsocbenhnhan.domain.model;

public enum ShiftStatus {

    CREATED("Chờ phân công"),
    ASSIGNED("Chờ xác nhận"),
    ACCEPTED("Đã nhận"),
    IN_PROGRESS("Đang chăm sóc"),
    COMPLETED("Đã hoàn thành"),
    CANCELLED("Đã huỷ");

    private final String label;

    ShiftStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ShiftStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (ShiftStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isFinal() {
        return this == COMPLETED || this == CANCELLED;
    }

    public boolean canAssign() {
        return this == CREATED || this == ASSIGNED;
    }

    public boolean canCancel() {
        return this != COMPLETED && this != CANCELLED;
    }

    public boolean canReschedule() {
        return this == CREATED || this == ASSIGNED || this == ACCEPTED;
    }

    public boolean canMoveTo(ShiftStatus next) {
        if (next == null || next == this) {
            return false;
        }
        if (this.isFinal()) {
            return false;
        }
        if (next == CANCELLED) {
            return true;
        }
        switch (this) {
            case CREATED:
                return next == ASSIGNED;
            case ASSIGNED:

                return next == ACCEPTED || next == CREATED;
            case ACCEPTED:

                return next == IN_PROGRESS || next == CREATED;
            case IN_PROGRESS:
                return next == COMPLETED;
            default:
                return false;
        }
    }
}
