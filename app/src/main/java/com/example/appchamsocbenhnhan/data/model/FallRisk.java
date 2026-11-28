package com.example.appchamsocbenhnhan.data.model;

import java.util.List;

public class FallRisk {

    public long patientId;
    public String patientName;
    public int score;

    public List<String> factors;

    public boolean hasEnoughData;

    public String level() {
        if (!hasEnoughData) {
            return "Chưa đủ dữ liệu";
        }
        if (score >= 8) {
            return "Cao";
        }
        if (score >= 4) {
            return "Trung bình";
        }
        return "Thấp";
    }

    public boolean isHigh() {
        return hasEnoughData && score >= 8;
    }
}
