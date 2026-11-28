package com.example.appchamsocbenhnhan.core.util;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

public final class Dates {

    public static final DateTimeFormatter D_VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter T_VN = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter DT_VN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public static final DateTimeFormatter D_ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public static final DateTimeFormatter DT_ISO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private Dates() {
    }

    public static String toSql(LocalDateTime dt) {
        if (dt == null) {
            return null;
        }
        return DT_ISO.format(dt);
    }

    public static String toSql(LocalDate d) {
        if (d == null) {
            return null;
        }
        return D_ISO.format(d);
    }

    public static String toSqlTime(LocalTime t) {
        return t == null ? null : String.format(java.util.Locale.ROOT,
                "%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond());
    }

    public static LocalTime toTime(String s) {
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        String v = s.trim();

        int dot = v.indexOf('.');
        if (dot > 0) {
            v = v.substring(0, dot);
        }
        return LocalTime.parse(v.length() == 5 ? v + ":00" : v);
    }

    public static LocalDateTime toDateTime(Timestamp ts) {
        if (ts == null) {
            return null;
        }
        return Instant.ofEpochMilli(ts.getTime())
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime();
    }

    public static LocalDate toDate(Date d) {
        if (d == null) {
            return null;
        }
        return Instant.ofEpochMilli(d.getTime())
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
    }

    public static String fmtDate(LocalDate d) {
        return d == null ? "" : d.format(D_VN);
    }

    public static String fmtTime(LocalDateTime dt) {
        return dt == null ? "" : dt.format(T_VN);
    }

    public static String fmtTimeOfDay(LocalTime t) {
        return t == null ? "" : t.format(T_VN);
    }

    public static String fmtDateTime(LocalDateTime dt) {
        return dt == null ? "" : dt.format(DT_VN);
    }

    public static String fmtRange(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            return "";
        }
        return start.format(T_VN) + " – " + end.format(T_VN);
    }

    public static String weekdayVi(LocalDate d) {
        if (d == null) {
            return "";
        }
        switch (d.getDayOfWeek()) {
            case MONDAY:    return "Thứ Hai";
            case TUESDAY:   return "Thứ Ba";
            case WEDNESDAY: return "Thứ Tư";
            case THURSDAY:  return "Thứ Năm";
            case FRIDAY:    return "Thứ Sáu";
            case SATURDAY:  return "Thứ Bảy";
            default:        return "Chủ Nhật";
        }
    }

    public static String friendlyDay(LocalDate d) {
        if (d == null) {
            return "";
        }
        LocalDate today = LocalDate.now();
        if (d.equals(today)) {
            return "Hôm nay";
        }
        if (d.equals(today.plusDays(1))) {
            return "Ngày mai";
        }
        if (d.equals(today.minusDays(1))) {
            return "Hôm qua";
        }
        return weekdayVi(d) + ", " + d.format(D_VN);
    }

    public static String humanDuration(long minutes) {
        if (minutes < 0) {
            minutes = 0;
        }
        long h = minutes / 60;
        long m = minutes % 60;
        if (h == 0) {
            return m + " phút";
        }
        if (m == 0) {
            return h + " giờ";
        }
        return h + " giờ " + m + " phút";
    }

    public static String timeAgo(LocalDateTime when) {
        if (when == null) {
            return "";
        }
        long minutes = java.time.Duration.between(when, LocalDateTime.now()).toMinutes();
        if (minutes < 1) {
            return "Vừa xong";
        }
        if (minutes < 60) {
            return minutes + " phút trước";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + " giờ trước";
        }
        long days = hours / 24;
        if (days < 7) {
            return days + " ngày trước";
        }
        return fmtDate(when.toLocalDate());
    }

    public static LocalDateTime startOfDay(LocalDate d) {
        return d.atStartOfDay();
    }

    public static LocalDateTime endOfDay(LocalDate d) {
        return d.atTime(LocalTime.MAX).withNano(0);
    }

    public static double hoursBetween(LocalDateTime a, LocalDateTime b) {
        if (a == null || b == null) {
            return 0;
        }
        return Math.round(java.time.Duration.between(a, b).toMinutes() / 6.0) / 10.0;
    }
}
