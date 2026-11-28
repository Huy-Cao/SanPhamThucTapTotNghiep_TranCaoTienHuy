package com.example.appchamsocbenhnhan.domain.model;

public enum InvoiceStatus {

    DRAFT("Nháp"),
    ISSUED("Đã phát hành"),
    PAID("Đã thanh toán"),
    CANCELLED("Đã huỷ");

    private final String label;

    InvoiceStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static InvoiceStatus from(String code) {
        if (code == null) {
            return null;
        }
        for (InvoiceStatus v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }

    public boolean isFinal() {
        return this == PAID || this == CANCELLED;
    }

    public boolean isEditable() {
        return this == DRAFT;
    }

    public boolean acceptsPayment() {
        return this == ISSUED;
    }

    public boolean canMoveTo(InvoiceStatus to) {
        if (to == null || to == this) {
            return false;
        }
        switch (this) {
            case DRAFT:
                return to == ISSUED || to == CANCELLED;
            case ISSUED:
                return to == PAID || to == CANCELLED;
            default:
                return false;
        }
    }
}
