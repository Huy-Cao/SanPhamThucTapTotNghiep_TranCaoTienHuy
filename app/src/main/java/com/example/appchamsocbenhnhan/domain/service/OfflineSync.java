package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.CaptureMode;

import java.time.Duration;
import java.time.LocalDateTime;

public final class OfflineSync {

    private OfflineSync() {
    }

    public static final class Result {

        public final CaptureMode mode;

        public final int skewSeconds;

        public final boolean needsReview;

        public final String reviewReason;

        Result(CaptureMode mode, int skewSeconds, boolean needsReview, String reviewReason) {
            this.mode = mode;
            this.skewSeconds = skewSeconds;
            this.needsReview = needsReview;
            this.reviewReason = reviewReason;
        }
    }

    public static Result reconcile(LocalDateTime deviceAt, LocalDateTime serverAt,
                                   LocalDateTime shiftStart, LocalDateTime shiftEnd) {
        if (deviceAt == null || serverAt == null) {

            return new Result(CaptureMode.MANUAL, 0, true,
                    "Thiếu mốc thời gian để đối chiếu nên không tự xác nhận được.");
        }

        long skew = Duration.between(deviceAt, serverAt).getSeconds();
        int skewInt = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, skew));

        if (skew < -Rules.CLOCK_SKEW_REVIEW_SECONDS) {
            return new Result(CaptureMode.OFFLINE, skewInt, true,
                    "Đồng hồ thiết bị đang chạy nhanh hơn máy chủ "
                  + humanSeconds(-skew) + ", tức giờ bấm nằm ở tương lai so với lúc "
                  + "dữ liệu được gửi lên. Điều này không xảy ra tự nhiên.");
        }

        long ageHours = skew / 3600;
        if (ageHours > Rules.OFFLINE_MAX_AGE_HOURS) {
            return new Result(CaptureMode.MANUAL, skewInt, true,
                    "Thao tác được bấm cách đây " + ageHours + " giờ, quá "
                  + Rules.OFFLINE_MAX_AGE_HOURS + " giờ nên phải duyệt như một lần "
                  + "nhập tay bổ sung.");
        }

        if (shiftStart != null) {
            long earlyMinutes = Duration.between(deviceAt, shiftStart).toMinutes();
            if (earlyMinutes > Rules.CHECK_IN_EARLIEST_MINUTES) {

                return new Result(CaptureMode.OFFLINE, skewInt, true,
                        "Giờ khai bắt đầu sớm hơn lịch " + humanSeconds(earlyMinutes * 60)
                      + ", vượt mức " + Rules.CHECK_IN_EARLIEST_MINUTES
                      + " phút cho phép. Cần xác nhận trước khi tính công.");
            }
        }
        if (shiftEnd != null && deviceAt.isAfter(shiftEnd)) {
            return new Result(CaptureMode.OFFLINE, skewInt, true,
                    "Giờ khai bắt đầu nằm SAU giờ kết thúc ca theo lịch.");
        }

        return new Result(CaptureMode.OFFLINE, skewInt, false, null);
    }

    public static boolean allowedOffline(String action) {
        if (action == null) {
            return false;
        }
        switch (action.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "CHECK_IN":
            case "CHECK_OUT":
            case "TASK_DONE":
            case "VITAL_RECORD":
            case "CARE_NOTE":
            case "MEDICATION_RECORD":
            case "INCIDENT_REPORT":
                return true;
            default:

                return false;
        }
    }

    public static boolean rateNeedsAttention(int offlineCount, int manualCount, int total) {
        if (total <= 0) {
            return false;
        }

        if (total < 10) {
            return false;
        }
        double rate = (offlineCount + manualCount) / (double) total;
        return rate > Rules.CAPTURE_MANUAL_RATE_WARNING;
    }

    private static String humanSeconds(long seconds) {
        long s = Math.abs(seconds);
        if (s < 60) {
            return s + " giây";
        }
        if (s < 3600) {
            return (s / 60) + " phút";
        }
        return (s / 3600) + " giờ " + ((s % 3600) / 60) + " phút";
    }
}
