package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.TrendSeverity;

import java.util.List;

public class TrendFinding {

    public long patientId;
    public String patientName;
    public TrendSeverity severity;

    public String metric;

    public String message;

    public List<String> evidence;

    public boolean isUrgent() {
        return severity == TrendSeverity.URGENT;
    }
}
