package com.example.appchamsocbenhnhan.core.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Money {

    private static final DecimalFormatSymbols VN = new DecimalFormatSymbols(Locale.ROOT);

    static {
        VN.setGroupingSeparator('.');
        VN.setDecimalSeparator(',');
    }

    private Money() {
    }

    public static String money(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        DecimalFormat f = new DecimalFormat("#,##0", VN);
        return f.format(value.setScale(0, RoundingMode.HALF_UP));
    }

    public static String hours(BigDecimal value) {
        if (value == null) {
            return "0,0";
        }
        DecimalFormat f = new DecimalFormat("#,##0.0", VN);
        return f.format(value.setScale(1, RoundingMode.HALF_UP));
    }
}
