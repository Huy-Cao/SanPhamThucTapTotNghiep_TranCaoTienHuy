package com.example.appchamsocbenhnhan.domain.model;

public enum PaymentMethod {

    CASH("Tiền mặt"),
    TRANSFER("Chuyển khoản"),
    CARD("Thẻ"),
    OTHER("Khác");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static PaymentMethod from(String code) {
        if (code == null) {
            return null;
        }
        for (PaymentMethod v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
