package com.example.appchamsocbenhnhan.core.offline;

import java.time.LocalDateTime;

public class PendingAction {

    public String actionId;

    public String type;

    public long shiftId;

    public LocalDateTime deviceAt;

    public String reason;

    public String payload;

    public int attempts;

    public String lastError;

    public boolean dead;

    public PendingAction() {
    }

    public PendingAction(String actionId, String type, long shiftId,
                         LocalDateTime deviceAt, String reason, String payload) {
        this.actionId = actionId;
        this.type = type;
        this.shiftId = shiftId;
        this.deviceAt = deviceAt;
        this.reason = reason;
        this.payload = payload;
    }

    public String describe() {
        return label(type) + (shiftId > 0 ? " · ca #" + shiftId : "");
    }

    private static String label(String type) {
        if (type == null) {
            return "Thao tác";
        }
        switch (type) {
            case "CHECK_IN":          return "Bắt đầu ca";
            case "CHECK_OUT":         return "Kết thúc ca";
            case "TASK_DONE":         return "Tích công việc";
            case "VITAL_RECORD":      return "Ghi chỉ số";
            case "CARE_NOTE":         return "Ghi chú chăm sóc";
            case "MEDICATION_RECORD": return "Ghi nhận thuốc";
            case "INCIDENT_REPORT":   return "Báo sự cố";
            default:                  return type;
        }
    }
}
