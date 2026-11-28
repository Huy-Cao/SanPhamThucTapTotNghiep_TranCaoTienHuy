package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Medication;
import com.example.appchamsocbenhnhan.data.model.MedicationAdministration;
import com.example.appchamsocbenhnhan.domain.model.AdministrationStatus;
import com.example.appchamsocbenhnhan.domain.model.MedicationRoute;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class MedicationDao {

    private static final String COLS =
            "m.medication_id, m.patient_id, m.drug_name, m.dose, m.route, m.frequency, "
          + "m.instruction, m.prescribed_by, m.start_date, m.end_date, m.is_active, "
          + "cu.full_name AS created_name, m.created_at, su.full_name AS stopped_name, "
          + "m.stopped_at, m.stop_reason";

    private static final String FROM =
            " FROM medications m "
          + "JOIN users cu ON cu.user_id = m.created_by "
          + "LEFT JOIN users su ON su.user_id = m.stopped_by ";

    private static Medication map(ResultSet rs) throws SQLException {
        Medication m = new Medication();
        m.medicationId = rs.getLong("medication_id");
        m.patientId = rs.getLong("patient_id");
        m.drugName = rs.getString("drug_name");
        m.dose = rs.getString("dose");
        m.route = MedicationRoute.from(rs.getString("route"));
        m.frequency = rs.getString("frequency");
        m.instruction = rs.getString("instruction");
        m.prescribedBy = rs.getString("prescribed_by");
        m.startDate = Dates.toDate(rs.getDate("start_date"));
        m.endDate = Dates.toDate(rs.getDate("end_date"));
        m.active = rs.getInt("is_active") == 1;
        m.createdByName = rs.getString("created_name");
        m.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        m.stoppedByName = rs.getString("stopped_name");
        m.stoppedAt = Dates.toDateTime(rs.getTimestamp("stopped_at"));
        m.stopReason = rs.getString("stop_reason");
        return m;
    }

    private static MedicationAdministration mapAdmin(ResultSet rs) throws SQLException {
        MedicationAdministration a = new MedicationAdministration();
        a.adminId = rs.getLong("admin_id");
        a.medicationId = rs.getLong("medication_id");
        a.drugName = rs.getString("drug_name");
        a.dose = rs.getString("dose");
        a.shiftId = rs.getLong("shift_id");
        a.status = AdministrationStatus.from(rs.getString("status"));
        a.administeredAt = Dates.toDateTime(rs.getTimestamp("administered_at"));
        a.reason = rs.getString("reason");
        a.patientWords = rs.getString("patient_words");
        a.notifiedCoordinator = rs.getInt("notified_coordinator") == 1;
        a.recordedByName = rs.getString("by_name");
        a.recordedAt = Dates.toDateTime(rs.getTimestamp("recorded_at"));
        return a;
    }

    public Medication byId(Connection c, long id) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE m.medication_id = ?",
                MedicationDao::map, id);
    }

    public List<Medication> activeFor(Connection c, long patientId) throws SQLException {
        return Sql.query(c, "SELECT " + COLS + FROM
              + "WHERE m.patient_id = ? AND m.is_active = 1 ORDER BY m.drug_name",
                MedicationDao::map, patientId);
    }

    public List<Medication> historyFor(Connection c, long patientId) throws SQLException {
        return Sql.query(c, "SELECT " + COLS + FROM
              + "WHERE m.patient_id = ? ORDER BY m.is_active DESC, m.medication_id DESC",
                MedicationDao::map, patientId);
    }

    public List<Medication> forShift(Connection c, long shiftId) throws SQLException {
        return Sql.query(c, "SELECT " + COLS + FROM
              + "JOIN shifts s ON s.patient_id = m.patient_id "
              + "WHERE s.shift_id = ? AND m.is_active = 1 "
              + "AND m.start_date <= CAST(s.start_datetime AS DATE) "
              + "AND (m.end_date IS NULL OR m.end_date >= CAST(s.start_datetime AS DATE)) "
              + "ORDER BY m.drug_name",
                MedicationDao::map, shiftId);
    }

    public long insert(Connection c, Medication m, long createdBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO medications (patient_id, drug_name, dose, route, frequency, "
              + "instruction, prescribed_by, start_date, end_date, created_by) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                m.patientId, m.drugName, m.dose, m.route.name(), m.frequency, m.instruction,
                m.prescribedBy, Dates.toSql(m.startDate), Dates.toSql(m.endDate), createdBy);
    }

    public int updateSafeFields(Connection c, long id, String instruction,
                                String prescribedBy, LocalDate endDate) throws SQLException {
        return Sql.update(c,
                "UPDATE medications SET instruction = ?, prescribed_by = ?, end_date = ? "
              + "WHERE medication_id = ? AND is_active = 1",
                instruction, prescribedBy, Dates.toSql(endDate), id);
    }

    public int stop(Connection c, long id, long by, String reason) throws SQLException {
        return Sql.update(c,
                "UPDATE medications SET is_active = 0, stopped_by = ?, "
              + "stopped_at = SYSDATETIME(), stop_reason = ? "
              + "WHERE medication_id = ? AND is_active = 1",
                by, reason, id);
    }

    public List<MedicationAdministration> forShiftRecords(Connection c, long shiftId)
            throws SQLException {
        return Sql.query(c,
                "SELECT a.admin_id, a.medication_id, m.drug_name, m.dose, a.shift_id, "
              + "a.status, a.administered_at, a.reason, a.patient_words, "
              + "a.notified_coordinator, u.full_name AS by_name, a.recorded_at "
              + "FROM medication_administrations a "
              + "JOIN medications m ON m.medication_id = a.medication_id "
              + "JOIN users u ON u.user_id = a.recorded_by "
              + "WHERE a.shift_id = ? ORDER BY a.administered_at",
                MedicationDao::mapAdmin, shiftId);
    }

    public List<MedicationAdministration> historyOf(Connection c, long medicationId, int limit)
            throws SQLException {
        return Sql.query(c,
                "SELECT TOP (" + limit + ") a.admin_id, a.medication_id, m.drug_name, m.dose, "
              + "a.shift_id, a.status, a.administered_at, a.reason, a.patient_words, "
              + "a.notified_coordinator, u.full_name AS by_name, a.recorded_at "
              + "FROM medication_administrations a "
              + "JOIN medications m ON m.medication_id = a.medication_id "
              + "JOIN users u ON u.user_id = a.recorded_by "
              + "WHERE a.medication_id = ? ORDER BY a.administered_at DESC",
                MedicationDao::mapAdmin, medicationId);
    }

    public long insertAdministration(Connection c, long medicationId, long shiftId,
                                     AdministrationStatus status, LocalDateTime at,
                                     String reason, String patientWords, boolean notified,
                                     long recordedBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO medication_administrations (medication_id, shift_id, status, "
              + "administered_at, reason, patient_words, notified_coordinator, recorded_by) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                medicationId, shiftId, status.name(), Dates.toSql(at), reason, patientWords,
                notified, recordedBy);
    }

    public int unrecordedCount(Connection c, long shiftId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM medications m "
              + "JOIN shifts s ON s.patient_id = m.patient_id "
              + "WHERE s.shift_id = ? AND m.is_active = 1 "
              + "AND m.start_date <= CAST(s.start_datetime AS DATE) "
              + "AND (m.end_date IS NULL OR m.end_date >= CAST(s.start_datetime AS DATE)) "
              + "AND NOT EXISTS (SELECT 1 FROM medication_administrations a "
              + "     WHERE a.shift_id = s.shift_id AND a.medication_id = m.medication_id)",
                shiftId);
    }
}
