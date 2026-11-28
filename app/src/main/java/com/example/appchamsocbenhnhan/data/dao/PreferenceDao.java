package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.PatientPreference;
import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

public class PreferenceDao {

    private static final String COLS =
            "f.preference_id, f.patient_id, p.full_name AS patient_name, f.caregiver_id, "
          + "cu.full_name AS cg_name, g.caregiver_code, f.kind, f.reason, f.is_active, "
          + "au.full_name AS created_by_name, f.created_at, "
          + "ru.full_name AS revoked_by_name, f.revoked_at, f.revoke_reason";

    private static final String FROM =
            " FROM patient_caregiver_preference f "
          + "JOIN patients p ON p.patient_id = f.patient_id "
          + "JOIN caregivers g ON g.caregiver_id = f.caregiver_id "
          + "JOIN users cu ON cu.user_id = g.user_id "
          + "JOIN users au ON au.user_id = f.created_by "
          + "LEFT JOIN users ru ON ru.user_id = f.revoked_by ";

    private static PatientPreference map(ResultSet rs) throws SQLException {
        PatientPreference f = new PatientPreference();
        f.preferenceId = rs.getLong("preference_id");
        f.patientId = rs.getLong("patient_id");
        f.patientName = rs.getString("patient_name");
        f.caregiverId = rs.getLong("caregiver_id");
        f.caregiverName = rs.getString("cg_name");
        f.caregiverCode = rs.getString("caregiver_code");
        f.kind = PreferenceKind.from(rs.getString("kind"));
        f.reason = rs.getString("reason");
        f.active = rs.getInt("is_active") == 1;
        f.createdByName = rs.getString("created_by_name");
        f.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        f.revokedByName = rs.getString("revoked_by_name");
        f.revokedAt = Dates.toDateTime(rs.getTimestamp("revoked_at"));
        f.revokeReason = rs.getString("revoke_reason");
        return f;
    }

    public List<PatientPreference> activeForPatient(Connection c, long patientId)
            throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM + "WHERE f.patient_id = ? AND f.is_active = 1 "
              + "ORDER BY f.kind, cu.full_name",
                PreferenceDao::map, patientId);
    }

    public List<PatientPreference> historyForPatient(Connection c, long patientId)
            throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM + "WHERE f.patient_id = ? "
              + "ORDER BY f.preference_id DESC",
                PreferenceDao::map, patientId);
    }

    public PatientPreference active(Connection c, long patientId, long caregiverId)
            throws SQLException {
        return Sql.queryOne(c,
                "SELECT " + COLS + FROM
              + "WHERE f.patient_id = ? AND f.caregiver_id = ? AND f.is_active = 1",
                PreferenceDao::map, patientId, caregiverId);
    }

    public PatientPreference byId(Connection c, long preferenceId) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE f.preference_id = ?",
                PreferenceDao::map, preferenceId);
    }

    public PreferenceKind kindOf(Connection c, long patientId, long caregiverId)
            throws SQLException {
        String kind = Sql.queryOne(c,
                "SELECT kind FROM patient_caregiver_preference "
              + "WHERE patient_id = ? AND caregiver_id = ? AND is_active = 1",
                rs -> rs.getString(1), patientId, caregiverId);
        return PreferenceKind.from(kind);
    }

    public Map<Long, PreferenceKind> kindsOfPatient(Connection c, long patientId)
            throws SQLException {
        Map<Long, PreferenceKind> out = new HashMap<>();
        Sql.query(c,
                "SELECT caregiver_id, kind FROM patient_caregiver_preference "
              + "WHERE patient_id = ? AND is_active = 1",
                rs -> {
                    out.put(rs.getLong(1), PreferenceKind.from(rs.getString(2)));
                    return null;
                }, patientId);
        return out;
    }

    public Map<Long, Integer> completedTogetherOfPatient(Connection c, long patientId)
            throws SQLException {
        Map<Long, Integer> out = new HashMap<>();
        Sql.query(c,
                "SELECT a.caregiver_id, COUNT(*) FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
              + "WHERE s.patient_id = ? AND a.is_active = 1 AND s.status = 'COMPLETED' "
              + "GROUP BY a.caregiver_id",
                rs -> {
                    out.put(rs.getLong(1), rs.getInt(2));
                    return null;
                }, patientId);
        return out;
    }

    public long insert(Connection c, long patientId, long caregiverId, PreferenceKind kind,
                       String reason, long createdBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO patient_caregiver_preference (patient_id, caregiver_id, kind, "
              + "reason, created_by) VALUES (?, ?, ?, ?, ?)",
                patientId, caregiverId, kind.name(), reason, createdBy);
    }

    public int revoke(Connection c, long preferenceId, long revokedBy, String reason)
            throws SQLException {
        return Sql.update(c,
                "UPDATE patient_caregiver_preference SET is_active = 0, revoked_by = ?, "
              + "revoked_at = SYSDATETIME(), revoke_reason = ? "
              + "WHERE preference_id = ? AND is_active = 1",
                revokedBy, reason, preferenceId);
    }

    public int completedShiftsTogether(Connection c, long patientId, long caregiverId)
            throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
              + "WHERE s.patient_id = ? AND a.caregiver_id = ? AND a.is_active = 1 "
              + "AND s.status = 'COMPLETED'",
                patientId, caregiverId);
    }

    public int upcomingShiftsTogether(Connection c, long patientId, long caregiverId)
            throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
              + "WHERE s.patient_id = ? AND a.caregiver_id = ? AND a.is_active = 1 "
              + "AND a.status IN ('PENDING','ACCEPTED') "
              + "AND s.status IN ('ASSIGNED','ACCEPTED','IN_PROGRESS')",
                patientId, caregiverId);
    }
}
