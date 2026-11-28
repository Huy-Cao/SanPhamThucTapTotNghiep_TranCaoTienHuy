package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.StaffingForecast;
import com.example.appchamsocbenhnhan.data.model.VitalReading;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class AnalyticsDao {

  private static VitalReading mapVital(ResultSet rs) throws SQLException {
    VitalReading v = new VitalReading();
    v.careRecordId = rs.getLong("care_record_id");
    v.patientId = rs.getLong("patient_id");
    v.recordedAt = Dates.toDateTime(rs.getTimestamp("recorded_at"));
    int sys = rs.getInt("systolic_bp");
    v.systolic = rs.wasNull() ? null : sys;
    int dia = rs.getInt("diastolic_bp");
    v.diastolic = rs.wasNull() ? null : dia;
    int p = rs.getInt("pulse");
    v.pulse = rs.wasNull() ? null : p;
    v.temperature = rs.getBigDecimal("temperature_c");
    return v;
  }

  public List<VitalReading> recentVitals(Connection c, long patientId, int limit)
      throws SQLException {
    return Sql.query(c,
        "SELECT TOP (" + limit + ") care_record_id, patient_id, recorded_at, "
            + "systolic_bp, diastolic_bp, pulse, temperature_c "
            + "FROM v_patient_vitals WHERE patient_id = ? ORDER BY recorded_at DESC",
        AnalyticsDao::mapVital, patientId);
  }

  public List<Long> patientsWithVitals(Connection c) throws SQLException {
    return Sql.query(c,
        "SELECT DISTINCT v.patient_id FROM v_patient_vitals v "
            + "JOIN patients p ON p.patient_id = v.patient_id "
            + "WHERE p.status = 'ACTIVE'",
        rs -> rs.getLong(1));
  }

  public int fallCount(Connection c, long patientId, int withinDays) throws SQLException {
    return (int) Sql.queryLong(c,
        "SELECT COUNT(*) FROM incidents WHERE patient_id = ? "
            + "AND incident_type = 'FALL' "
            + "AND occurred_at >= DATEADD(DAY, ?, SYSDATETIME())",
        patientId, -withinDays);
  }

  public int activeMedicationCount(Connection c, long patientId) throws SQLException {
    return (int) Sql.queryLong(c,
        "SELECT COUNT(*) FROM medications WHERE patient_id = ? AND is_active = 1",
        patientId);
  }

  public int dependentDomainCount(Connection c, long patientId) throws SQLException {
    return (int) Sql.queryLong(c,
        "SELECT COUNT(*) FROM care_assessment_items i "
            + "JOIN care_assessments a ON a.assessment_id = i.assessment_id "
            + "WHERE a.patient_id = ? AND a.is_current = 1 "
            + "AND i.level_code <> 'INDEPENDENT'",
        patientId);
  }

  public boolean hasCurrentAssessment(Connection c, long patientId) throws SQLException {
    return Sql.exists(c,
        "SELECT 1 FROM care_assessments WHERE patient_id = ? AND is_current = 1",
        patientId);
  }

  public Integer patientAge(Connection c, long patientId) throws SQLException {
    return Sql.queryOne(c,
        "SELECT CASE WHEN date_of_birth IS NULL THEN NULL "
            + "ELSE DATEDIFF(YEAR, date_of_birth, CAST(SYSDATETIME() AS DATE)) END "
            + "FROM patients WHERE patient_id = ?",
        rs -> {
          int v = rs.getInt(1);
          return rs.wasNull() ? null : v;
        }, patientId);
  }

  public List<StaffingForecast> weeklyDemand(Connection c, LocalDate from, LocalDate to)
      throws SQLException {
    return Sql.query(c,
        "SELECT week_start, total_shifts, unassigned_shifts, total_hours, "
            + "unassigned_hours FROM v_weekly_demand "
            + "WHERE week_start BETWEEN ? AND ? ORDER BY week_start",
        rs -> {
          StaffingForecast f = new StaffingForecast();
          f.weekStart = Dates.toDate(rs.getDate(1));
          f.totalShifts = rs.getInt(2);
          f.unassignedShifts = rs.getInt(3);
          f.requiredHours = rs.getDouble(4);
          f.unassignedHours = rs.getDouble(5);
          return f;
        }, Dates.toSql(from), Dates.toSql(to));
  }

  public int assignableCaregiverCount(Connection c) throws SQLException {
    return (int) Sql.queryLong(c,
        "SELECT COUNT(*) FROM caregivers WHERE status IN ('AVAILABLE','BUSY')");
  }

  public int approvedLeaveDaysInWeek(Connection c, LocalDate weekStart) throws SQLException {
    return (int) Sql.queryLong(c,
        "SELECT ISNULL(SUM(DATEDIFF(DAY, "
            + "   CASE WHEN from_date > ? THEN from_date ELSE ? END, "
            + "   CASE WHEN to_date < ? THEN to_date ELSE ? END) + 1), 0) "
            + "FROM leave_requests "
            + "WHERE status = 'APPROVED' AND from_date <= ? AND to_date >= ?",
        Dates.toSql(weekStart), Dates.toSql(weekStart),
        Dates.toSql(weekStart.plusDays(6)), Dates.toSql(weekStart.plusDays(6)),
        Dates.toSql(weekStart.plusDays(6)), Dates.toSql(weekStart));
  }

  public int completedTogether(Connection c, long patientId, long caregiverId)
      throws SQLException {
    return (int) Sql.queryLong(c,
        "SELECT COUNT(*) FROM shifts s "
            + "JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
            + "WHERE s.patient_id = ? AND a.caregiver_id = ? AND s.status = 'COMPLETED'",
        patientId, caregiverId);
  }
}
