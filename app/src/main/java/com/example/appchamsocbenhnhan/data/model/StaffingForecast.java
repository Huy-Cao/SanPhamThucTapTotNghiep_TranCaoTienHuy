package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDate;

public class StaffingForecast {

    public LocalDate weekStart;

    public int totalShifts;
    public int unassignedShifts;
    public double requiredHours;
    public double unassignedHours;

    public double availableHours;

    public LocalDate weekEnd() {
        return weekStart == null ? null : weekStart.plusDays(6);
    }

    public double gapHours() {
        return unassignedHours - availableHours;
    }

    public boolean isShort() {
        return gapHours() > 0;
    }
}
