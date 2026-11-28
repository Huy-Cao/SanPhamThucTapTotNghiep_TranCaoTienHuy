package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;
import com.example.appchamsocbenhnhan.domain.model.VitalSource;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class VitalDao {

    private static final String COLS =
            "reading_id, shift_id, patient_id, caregiver_id, systolic_bp, diastolic_bp, "
          + "pulse, temperature_c, spo2, weight_kg, reading_source, device_model, "
          + "device_id, measured_at, recorded_at, note, is_abnormal";

    public long insert(Connection c, VitalMeasurement m) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO vital_readings (shift_id, patient_id, caregiver_id, systolic_bp, "
              + "diastolic_bp, pulse, temperature_c, spo2, weight_kg, reading_source, "
              + "device_model, device_id, measured_at, note, is_abnormal) "
              + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                m.shiftId, m.patientId, m.caregiverId, m.systolic, m.diastolic, m.pulse,
                m.temperature, m.spo2, m.weightKg,
                m.source == null ? VitalSource.MANUAL.name() : m.source.name(),
                m.deviceModel, m.deviceId, m.measuredAt, m.note, m.abnormal ? 1 : 0);
    }

    public List<VitalMeasurement> forShift(Connection c, long shiftId) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + " FROM vital_readings "
              + "WHERE shift_id = ? AND is_active = 1 ORDER BY measured_at",
                VitalDao::map, shiftId);
    }

    public List<VitalMeasurement> recentForPatient(Connection c, long patientId, int limit)
            throws SQLException {
        return Sql.query(c,
                "SELECT TOP (" + Math.max(1, limit) + ") " + COLS + " FROM vital_readings "
              + "WHERE patient_id = ? AND is_active = 1 ORDER BY measured_at DESC",
                VitalDao::map, patientId);
    }

    public int countForShift(Connection c, long shiftId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM vital_readings WHERE shift_id = ? AND is_active = 1",
                shiftId);
    }

    public int deactivate(Connection c, long readingId, long shiftId) throws SQLException {
        return Sql.update(c,
                "UPDATE vital_readings SET is_active = 0 "
              + "WHERE reading_id = ? AND shift_id = ? AND is_active = 1",
                readingId, shiftId);
    }

    public VitalMeasurement previousForPatient(Connection c, long patientId,
                                               java.time.LocalDateTime before)
            throws SQLException {
        return Sql.queryOne(c,
                "SELECT TOP 1 " + COLS + " FROM vital_readings "
              + "WHERE patient_id = ? AND is_active = 1 AND measured_at < ? "
              + "ORDER BY measured_at DESC",
                VitalDao::map, patientId, before);
    }

    static VitalMeasurement map(ResultSet rs) throws SQLException {
        VitalMeasurement m = new VitalMeasurement();
        m.readingId = rs.getLong("reading_id");
        m.shiftId = rs.getLong("shift_id");
        m.patientId = rs.getLong("patient_id");
        m.caregiverId = rs.getLong("caregiver_id");
        m.systolic = nullableInt(rs, "systolic_bp");
        m.diastolic = nullableInt(rs, "diastolic_bp");
        m.pulse = nullableInt(rs, "pulse");
        m.temperature = rs.getBigDecimal("temperature_c");
        m.spo2 = nullableInt(rs, "spo2");
        BigDecimal w = rs.getBigDecimal("weight_kg");
        m.weightKg = w;
        m.source = VitalSource.from(rs.getString("reading_source"));
        m.deviceModel = rs.getString("device_model");
        m.deviceId = rs.getString("device_id");
        m.measuredAt = Dates.toDateTime(rs.getTimestamp("measured_at"));
        m.recordedAt = Dates.toDateTime(rs.getTimestamp("recorded_at"));
        m.note = rs.getString("note");
        m.abnormal = rs.getBoolean("is_abnormal");
        return m;
    }

    private static Integer nullableInt(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
}
