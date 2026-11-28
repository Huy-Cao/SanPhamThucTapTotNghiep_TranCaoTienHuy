package com.example.appchamsocbenhnhan.core.util;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

public final class Validate {

    private static final Pattern PHONE = Pattern.compile("^(0|\\+84)([0-9]{9})$");

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.-]{3,50}$");

    private static final int MAX_AGE = 120;

    private Validate() {
    }

    public static AppException error(String message) {
        return new AppException(ErrorCode.VALIDATION, message);
    }

    public static AppException business(String message) {
        return new AppException(ErrorCode.BUSINESS_RULE, message);
    }

    public static String clean(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    public static String required(String value, String fieldName) {
        String v = clean(value);
        if (v == null) {
            throw error("Vui lòng nhập " + fieldName + ".");
        }
        return v;
    }

    public static String maxLength(String value, int max, String fieldName) {
        if (value != null && value.length() > max) {
            throw error(fieldName + " không được dài quá " + max + " ký tự.");
        }
        return value;
    }

    public static String requiredMax(String value, int max, String fieldName) {
        return maxLength(required(value, fieldName), max, fieldName);
    }

    public static void phone(String value, String fieldName) {
        String v = clean(value);
        if (v == null) {
            return;
        }
        String digits = v.replaceAll("[\\s.-]", "");
        if (!PHONE.matcher(digits).matches()) {
            throw error(fieldName + " không đúng định dạng. "
                    + "Số điện thoại phải có 10 chữ số và bắt đầu bằng 0.");
        }
    }

    public static void requiredPhone(String value, String fieldName) {
        required(value, fieldName);
        phone(value, fieldName);
    }

    public static void email(String value, String fieldName) {
        String v = clean(value);
        if (v == null) {
            return;
        }
        if (!EMAIL.matcher(v).matches()) {
            throw error(fieldName + " không đúng định dạng.");
        }
    }

    public static void username(String value) {
        String v = required(value, "tên đăng nhập");
        if (!USERNAME.matcher(v).matches()) {
            throw error("Tên đăng nhập chỉ gồm chữ, số, dấu chấm, gạch ngang "
                    + "hoặc gạch dưới, dài từ 3 đến 50 ký tự.");
        }
    }

    public static void password(String value) {
        if (value == null || value.length() < 8) {
            throw error("Mật khẩu phải có ít nhất 8 ký tự.");
        }
        if (value.length() > 200) {
            throw error("Mật khẩu quá dài.");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char ch : value.toCharArray()) {
            if (Character.isLetter(ch)) hasLetter = true;
            if (Character.isDigit(ch)) hasDigit = true;
        }
        if (!hasLetter || !hasDigit) {
            throw error("Mật khẩu nên có cả chữ và số.");
        }
    }

    public static void birthDate(LocalDate dob) {
        if (dob == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        if (dob.isAfter(today)) {
            throw error("Ngày sinh không thể ở tương lai.");
        }
        if (dob.isBefore(today.minusYears(MAX_AGE))) {
            throw error("Ngày sinh quá xa. Vui lòng kiểm tra lại năm sinh.");
        }
    }

    public static void positive(BigDecimal value, String fieldName) {
        if (value == null) {
            throw error("Vui lòng nhập " + fieldName + ".");
        }
        if (value.signum() < 0) {
            throw error(fieldName + " không được là số âm.");
        }
    }

    public static void range(BigDecimal value, BigDecimal min, BigDecimal max, String fieldName) {
        positive(value, fieldName);
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw error(fieldName + " phải nằm trong khoảng " + min + " đến " + max + ".");
        }
    }

    public static void notNull(Object value, String fieldName) {
        if (value == null) {
            throw error("Vui lòng chọn " + fieldName + ".");
        }
    }

    public static void period(LocalDateTime start, LocalDateTime end) {
        notNull(start, "giờ bắt đầu");
        notNull(end, "giờ kết thúc");
        if (!end.isAfter(start)) {
            throw error("Giờ kết thúc phải sau giờ bắt đầu.");
        }
    }

    public static void dateRange(LocalDate from, LocalDate to) {
        notNull(from, "ngày bắt đầu");
        notNull(to, "ngày kết thúc");
        if (to.isBefore(from)) {
            throw error("Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.");
        }
    }
}
