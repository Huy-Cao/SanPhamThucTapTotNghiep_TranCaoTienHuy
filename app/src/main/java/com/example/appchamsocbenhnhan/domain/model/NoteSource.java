package com.example.appchamsocbenhnhan.domain.model;

public enum NoteSource {

    TYPED("Gõ tay"),

    TEMPLATE("Từ mẫu"),

    VOICE("Giọng nói, đã xác nhận");

    private final String label;

    NoteSource(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static NoteSource from(String code) {
        if (code == null) {
            return null;
        }
        for (NoteSource v : values()) {
            if (v.name().equalsIgnoreCase(code.trim())) {
                return v;
            }
        }
        return null;
    }
}
