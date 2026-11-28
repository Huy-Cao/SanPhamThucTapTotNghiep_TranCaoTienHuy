package com.example.appchamsocbenhnhan.core.platform;

import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;
import com.example.appchamsocbenhnhan.domain.model.VitalSource;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public final class BloodPressureParser {

    public static final String SERVICE_UUID = "00001810-0000-1000-8000-00805f9b34fb";

    public static final String MEASUREMENT_UUID = "00002a35-0000-1000-8000-00805f9b34fb";

    private static final int MANTISSA_NAN = 0x07FF;
    private static final int MANTISSA_NRES = 0x0800;
    private static final int MANTISSA_POS_INF = 0x07FE;
    private static final int MANTISSA_RESERVED = 0x0801;
    private static final int MANTISSA_NEG_INF = 0x0802;

    private BloodPressureParser() {
    }

    public static VitalMeasurement parse(byte[] data, String deviceName, String deviceId) {
        if (data == null || data.length < 7) {

            return null;
        }
        int flags = data[0] & 0xFF;
        boolean kPa = (flags & 0x01) != 0;
        boolean hasTime = (flags & 0x02) != 0;
        boolean hasPulse = (flags & 0x04) != 0;
        boolean hasUser = (flags & 0x08) != 0;

        Double systolic = sfloat(data, 1);
        Double diastolic = sfloat(data, 3);

        int pos = 7;
        LocalDateTime measuredAt = null;
        if (hasTime) {
            if (data.length < pos + 7) {
                return null;
            }
            measuredAt = readTimestamp(data, pos);
            pos += 7;
        }
        Double pulse = null;
        if (hasPulse) {
            if (data.length < pos + 2) {
                return null;
            }
            pulse = sfloat(data, pos);
            pos += 2;
        }
        if (hasUser) {
            pos += 1;
        }

        if (kPa) {
            systolic = toMmHg(systolic);
            diastolic = toMmHg(diastolic);
        }

        VitalMeasurement m = new VitalMeasurement();
        m.systolic = round(systolic);
        m.diastolic = round(diastolic);
        m.pulse = round(pulse);
        m.measuredAt = measuredAt;
        m.source = VitalSource.DEVICE;
        m.deviceModel = deviceName;
        m.deviceId = deviceId;

        return m.isEmpty() ? null : m;
    }

    static Double sfloat(byte[] data, int offset) {
        if (data.length < offset + 2) {
            return null;
        }

        int raw = (data[offset] & 0xFF) | ((data[offset + 1] & 0xFF) << 8);

        int mantissa = raw & 0x0FFF;
        int exponent = (raw >> 12) & 0x0F;

        switch (mantissa) {
            case MANTISSA_NAN:
            case MANTISSA_NRES:
            case MANTISSA_POS_INF:
            case MANTISSA_RESERVED:
            case MANTISSA_NEG_INF:

                return null;
            default:
                break;
        }

        if (mantissa >= 0x0800) {
            mantissa = -((0x0FFF + 1) - mantissa);
        }

        if (exponent >= 0x08) {
            exponent = -((0x0F + 1) - exponent);
        }
        return mantissa * Math.pow(10, exponent);
    }

    private static LocalDateTime readTimestamp(byte[] d, int p) {
        int year = (d[p] & 0xFF) | ((d[p + 1] & 0xFF) << 8);
        int month = d[p + 2] & 0xFF;
        int day = d[p + 3] & 0xFF;
        int hour = d[p + 4] & 0xFF;
        int minute = d[p + 5] & 0xFF;
        int second = d[p + 6] & 0xFF;

        if (year < 1900 || year > 2200 || month < 1 || month > 12 || day < 1 || day > 31
                || hour > 23 || minute > 59 || second > 59) {
            return null;
        }
        try {
            return LocalDateTime.of(year, month, day, hour, minute, second);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Double toMmHg(Double kPa) {

        return kPa == null ? null : kPa * 7.50062;
    }

    private static Integer round(Double v) {
        if (v == null || Double.isNaN(v) || Double.isInfinite(v)) {
            return null;
        }
        return BigDecimal.valueOf(v).setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
