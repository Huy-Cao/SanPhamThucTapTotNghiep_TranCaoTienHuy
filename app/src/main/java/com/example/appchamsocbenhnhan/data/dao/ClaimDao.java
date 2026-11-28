package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.OpenShift;
import com.example.appchamsocbenhnhan.data.model.ShiftClaim;
import com.example.appchamsocbenhnhan.domain.model.ClaimStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class ClaimDao {

    private static final String COLS =
            "k.claim_id, k.shift_id, k.caregiver_id, u.full_name AS cg_name, "
          + "g.caregiver_code, g.years_of_exp, p.full_name AS patient_name, "
          + "st.service_name, s.start_datetime, s.end_datetime, k.note, k.status, "
          + "k.claimed_at, d.full_name AS decider_name, k.decided_at, k.decision_note";

    private static final String FROM =
            " FROM shift_claims k "
          + "JOIN caregivers g ON g.caregiver_id = k.caregiver_id "
          + "JOIN users u ON u.user_id = g.user_id "
          + "JOIN shifts s ON s.shift_id = k.shift_id "
          + "JOIN patients p ON p.patient_id = s.patient_id "
          + "JOIN care_plans cp ON cp.care_plan_id = s.care_plan_id "
          + "JOIN service_requests sr ON sr.request_id = cp.request_id "
          + "JOIN service_types st ON st.service_type_id = sr.service_type_id "

          + "LEFT JOIN users d ON d.user_id = k.decided_by ";

    private static ShiftClaim map(ResultSet rs) throws SQLException {
        ShiftClaim k = new ShiftClaim();
        k.claimId = rs.getLong("claim_id");
        k.shiftId = rs.getLong("shift_id");
        k.caregiverId = rs.getLong("caregiver_id");
        k.caregiverName = rs.getString("cg_name");
        k.caregiverCode = rs.getString("caregiver_code");
        k.caregiverYearsOfExp = rs.getInt("years_of_exp");
        k.patientName = rs.getString("patient_name");
        k.serviceName = rs.getString("service_name");
        k.shiftStart = Dates.toDateTime(rs.getTimestamp("start_datetime"));
        k.shiftEnd = Dates.toDateTime(rs.getTimestamp("end_datetime"));
        k.note = rs.getString("note");
        k.status = ClaimStatus.from(rs.getString("status"));
        k.claimedAt = Dates.toDateTime(rs.getTimestamp("claimed_at"));
        k.decidedByName = rs.getString("decider_name");
        k.decidedAt = Dates.toDateTime(rs.getTimestamp("decided_at"));
        k.decisionNote = rs.getString("decision_note");
        return k;
    }

    private static OpenShift mapOpen(ResultSet rs) throws SQLException {
        OpenShift o = new OpenShift();
        o.shiftId = rs.getLong("shift_id");
        o.patientId = rs.getLong("patient_id");
        o.patientName = rs.getString("patient_name");
        o.areaHint = rs.getString("area_hint");
        o.serviceName = rs.getString("service_name");
        o.startAt = Dates.toDateTime(rs.getTimestamp("start_datetime"));
        o.endAt = Dates.toDateTime(rs.getTimestamp("end_datetime"));
        o.note = rs.getString("note");
        o.pendingClaims = rs.getInt("pending_claims");
        return o;
    }

    public List<OpenShift> openShiftsFor(Connection c, long caregiverId, int limit)
            throws SQLException {
        return Sql.query(c,
                "SELECT TOP (" + limit + ") v.shift_id, v.patient_id, v.patient_name, "
              + "ISNULL(d.district_name, N'Chưa rõ khu vực') AS area_hint, "
              + "v.service_name, v.start_datetime, v.end_datetime, v.note, v.pending_claims, "
              + "CASE WHEN EXISTS (SELECT 1 FROM shift_claims k "
              + "     WHERE k.shift_id = v.shift_id AND k.caregiver_id = ? "
              + "       AND k.status = 'PENDING') THEN 1 ELSE 0 END AS already_claimed, "
              + "(SELECT COUNT(*) FROM shifts s2 "
              + "   JOIN shift_assignments a2 ON a2.shift_id = s2.shift_id "
              + "  WHERE s2.patient_id = v.patient_id AND a2.caregiver_id = ? "
              + "    AND a2.is_active = 1 AND s2.status = 'COMPLETED') AS familiarity "
              + "FROM v_open_shifts v "
              + "JOIN patients p ON p.patient_id = v.patient_id "
              + "LEFT JOIN districts d ON d.district_id = p.district_id "

              + "WHERE NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "     WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "       AND a.status IN ('PENDING','ACCEPTED') "
              + "       AND a.start_datetime < v.end_datetime "
              + "       AND v.start_datetime < a.end_datetime) "

              + "AND NOT EXISTS (SELECT 1 FROM leave_requests l "
              + "     WHERE l.caregiver_id = ? AND l.status = 'APPROVED' "
              + "       AND CAST(v.start_datetime AS DATE) <= l.to_date "
              + "       AND CAST(v.end_datetime AS DATE) >= l.from_date) "

              + "AND NOT EXISTS (SELECT 1 FROM patient_caregiver_preference f "
              + "     WHERE f.patient_id = v.patient_id AND f.caregiver_id = ? "
              + "       AND f.is_active = 1 AND f.kind = 'BLOCKED') "

              + "AND NOT EXISTS (SELECT 1 FROM service_type_required_skills rs "
              + "     WHERE rs.service_type_id = v.service_type_id "
              + "       AND NOT EXISTS (SELECT 1 FROM caregiver_skills cs "
              + "            WHERE cs.caregiver_id = ? AND cs.skill_id = rs.skill_id)) "
              + "ORDER BY v.start_datetime",
                rs -> {
                    OpenShift o = mapOpen(rs);
                    o.alreadyClaimed = rs.getInt("already_claimed") == 1;
                    o.previousShiftsWithPatient = rs.getInt("familiarity");
                    return o;
                },
                caregiverId, caregiverId, caregiverId, caregiverId, caregiverId, caregiverId);
    }

    public ShiftClaim byId(Connection c, long claimId) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE k.claim_id = ?",
                ClaimDao::map, claimId);
    }

    public List<ShiftClaim> pendingForShift(Connection c, long shiftId) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM
              + "WHERE k.shift_id = ? AND k.status = 'PENDING' ORDER BY k.claimed_at",
                ClaimDao::map, shiftId);
    }

    public List<ShiftClaim> allPending(Connection c, int limit) throws SQLException {
        return Sql.query(c,
                "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE k.status = 'PENDING' ORDER BY s.start_datetime, k.claimed_at",
                ClaimDao::map);
    }

    public List<ShiftClaim> forCaregiver(Connection c, long caregiverId, int limit)
            throws SQLException {
        return Sql.query(c,
                "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE k.caregiver_id = ? ORDER BY k.claimed_at DESC",
                ClaimDao::map, caregiverId);
    }

    public int countPendingOf(Connection c, long caregiverId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shift_claims WHERE caregiver_id = ? AND status = 'PENDING'",
                caregiverId);
    }

    public boolean hasPending(Connection c, long shiftId, long caregiverId) throws SQLException {
        return Sql.exists(c,
                "SELECT 1 FROM shift_claims WHERE shift_id = ? AND caregiver_id = ? "
              + "AND status = 'PENDING'", shiftId, caregiverId);
    }

    public long insert(Connection c, long shiftId, long caregiverId, String note)
            throws SQLException {
        return Sql.insert(c,
                "INSERT INTO shift_claims (shift_id, caregiver_id, note) VALUES (?, ?, ?)",
                shiftId, caregiverId, note);
    }

    public int decide(Connection c, long claimId, ClaimStatus to, long decidedBy, String note)
            throws SQLException {
        return Sql.update(c,
                "UPDATE shift_claims SET status = ?, decided_by = ?, "
              + "decided_at = SYSDATETIME(), decision_note = ? "
              + "WHERE claim_id = ? AND status = 'PENDING'",
                to.name(), decidedBy, note, claimId);
    }

    public int closeOthers(Connection c, long shiftId, long exceptClaimId, long decidedBy)
            throws SQLException {
        return Sql.update(c,
                "UPDATE shift_claims SET status = 'LOST', decided_by = ?, "
              + "decided_at = SYSDATETIME(), "
              + "decision_note = N'Ca đã được giao cho người khác.' "
              + "WHERE shift_id = ? AND claim_id <> ? AND status = 'PENDING'",
                decidedBy, shiftId, exceptClaimId);
    }

    public int withdraw(Connection c, long claimId, long caregiverId) throws SQLException {
        return Sql.update(c,
                "UPDATE shift_claims SET status = 'WITHDRAWN' "
              + "WHERE claim_id = ? AND caregiver_id = ? AND status = 'PENDING'",
                claimId, caregiverId);
    }

    public int completedTogetherForShift(Connection c, long shiftId, long caregiverId)
            throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts s2 "
              + "JOIN shift_assignments a ON a.shift_id = s2.shift_id "
              + "WHERE s2.patient_id = (SELECT patient_id FROM shifts WHERE shift_id = ?) "
              + "AND a.caregiver_id = ? AND a.is_active = 1 AND s2.status = 'COMPLETED'",
                shiftId, caregiverId);
    }
}
