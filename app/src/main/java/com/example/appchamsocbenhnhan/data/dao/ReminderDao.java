package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.domain.model.ReminderSeverity;
import com.example.appchamsocbenhnhan.domain.model.ReminderType;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

public class ReminderDao {

    public boolean alreadySent(Connection c, String dedupeKey) throws SQLException {
        return Sql.exists(c, "SELECT 1 FROM reminder_log WHERE dedupe_key = ?", dedupeKey);
    }

    public int sentTodayTo(Connection c, long userId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM reminder_log WHERE target_user_id = ? "
              + "AND sent_at >= CAST(CAST(SYSDATETIME() AS DATE) AS DATETIME2(0))",
                userId);
    }

    public long insert(Connection c, ReminderType type, long userId, String dedupeKey,
                       ReminderSeverity severity, String refType, Long refId)
            throws SQLException {
        return Sql.insert(c,
                "INSERT INTO reminder_log (reminder_type, target_user_id, dedupe_key, "
              + "severity, ref_entity_type, ref_entity_id) VALUES (?, ?, ?, ?, ?, ?)",
                type.name(), userId, dedupeKey, severity.name(), refType, refId);
    }

    public static class Candidate {
        public ReminderType type;
        public long userId;
        public String dedupeKey;
        public String title;
        public String message;
        public String refType;
        public Long refId;
    }

    public List<Candidate> unconfirmedShifts(Connection c, int withinHours)
            throws SQLException {
        return Sql.query(c,
                "SELECT s.shift_id, g.user_id, p.full_name, s.start_datetime "
              + "FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
              + "JOIN caregivers g ON g.caregiver_id = a.caregiver_id "
              + "JOIN patients p ON p.patient_id = s.patient_id "
              + "WHERE s.status = 'ASSIGNED' AND a.status = 'PENDING' "
              + "AND s.start_datetime > SYSDATETIME() "
              + "AND s.start_datetime <= DATEADD(HOUR, ?, SYSDATETIME())",
                rs -> {
                    Candidate k = new Candidate();
                    k.type = ReminderType.SHIFT_UNCONFIRMED;
                    long shiftId = rs.getLong(1);
                    k.userId = rs.getLong(2);
                    LocalDateTime start = Dates.toDateTime(rs.getTimestamp(4));
                    k.dedupeKey = "SHIFT_UNCONFIRMED:" + shiftId;
                    k.title = "Ca chưa xác nhận";
                    k.message = "Ca " + Dates.fmtDateTime(start) + " với " + rs.getString(3)
                            + " chưa được bạn xác nhận. Hãy nhận hoặc từ chối để điều phối "
                            + "viên kịp bố trí người.";
                    k.refType = "SHIFT";
                    k.refId = shiftId;
                    return k;
                }, withinHours);
    }

    public List<Candidate> upcomingShifts(Connection c, int withinHours) throws SQLException {
        return Sql.query(c,
                "SELECT s.shift_id, g.user_id, p.full_name, s.start_datetime, p.address_line "
              + "FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
              + "JOIN caregivers g ON g.caregiver_id = a.caregiver_id "
              + "JOIN patients p ON p.patient_id = s.patient_id "
              + "WHERE s.status = 'ACCEPTED' "
              + "AND s.start_datetime > SYSDATETIME() "
              + "AND s.start_datetime <= DATEADD(HOUR, ?, SYSDATETIME())",
                rs -> {
                    Candidate k = new Candidate();
                    k.type = ReminderType.SHIFT_UPCOMING;
                    long shiftId = rs.getLong(1);
                    k.userId = rs.getLong(2);
                    LocalDateTime start = Dates.toDateTime(rs.getTimestamp(4));
                    k.dedupeKey = "SHIFT_UPCOMING:" + shiftId;
                    k.title = "Ca sắp tới";
                    k.message = "Ca " + Dates.fmtDateTime(start) + " với " + rs.getString(3)
                            + (rs.getString(5) == null ? "" : " tại " + rs.getString(5)) + ".";
                    k.refType = "SHIFT";
                    k.refId = shiftId;
                    return k;
                }, withinHours);
    }

    public List<Candidate> expiringCertificates(Connection c, int withinDays)
            throws SQLException {
        return Sql.query(c,
                "SELECT ct.certificate_id, g.user_id, ct.certificate_name, ct.expiry_date "
              + "FROM caregiver_certificates ct "
              + "JOIN caregivers g ON g.caregiver_id = ct.caregiver_id "
              + "WHERE ct.expiry_date IS NOT NULL "
              + "AND ct.expiry_date >= CAST(SYSDATETIME() AS DATE) "
              + "AND ct.expiry_date <= DATEADD(DAY, ?, CAST(SYSDATETIME() AS DATE))",
                rs -> {
                    Candidate k = new Candidate();
                    k.type = ReminderType.CERT_EXPIRY;
                    long certId = rs.getLong(1);
                    k.userId = rs.getLong(2);
                    java.time.LocalDate exp = Dates.toDate(rs.getDate(4));
                    k.dedupeKey = "CERT_EXPIRY:" + certId + ":"
                            + java.time.LocalDate.now().withDayOfMonth(1);
                    k.title = "Chứng chỉ sắp hết hạn";
                    k.message = "Chứng chỉ " + rs.getString(3) + " hết hạn ngày "
                            + Dates.fmtDate(exp) + ". Hãy nộp lại giấy tờ trước ngày đó.";
                    k.refType = "CERTIFICATE";
                    k.refId = certId;
                    return k;
                }, withinDays);
    }

    public List<Candidate> staleAssessments(Connection c, int olderThanDays)
            throws SQLException {
        return Sql.query(c,
                "SELECT a.patient_id, p.full_name, a.assessed_at, u.user_id "
              + "FROM care_assessments a "
              + "JOIN patients p ON p.patient_id = a.patient_id "
              + "CROSS JOIN (SELECT TOP (1) u2.user_id FROM users u2 "
              + "   JOIN user_roles ur ON ur.user_id = u2.user_id "
              + "   JOIN roles r ON r.role_id = ur.role_id "
              + "  WHERE r.role_code = 'COORDINATOR' AND u2.status = 'ACTIVE' "
              + "  ORDER BY u2.user_id) u "
              + "WHERE a.is_current = 1 AND p.status = 'ACTIVE' "
              + "AND a.assessed_at < DATEADD(DAY, ?, SYSDATETIME())",
                rs -> {
                    Candidate k = new Candidate();
                    k.type = ReminderType.ASSESSMENT_DUE;
                    long patientId = rs.getLong(1);
                    k.userId = rs.getLong(4);
                    LocalDateTime at = Dates.toDateTime(rs.getTimestamp(3));
                    k.dedupeKey = "ASSESSMENT_DUE:" + patientId + ":"
                            + java.time.LocalDate.now().withDayOfMonth(1);
                    k.title = "Đánh giá quá hạn xem lại";
                    k.message = "Hồ sơ " + rs.getString(2) + " đánh giá lần cuối ngày "
                            + Dates.fmtDate(at.toLocalDate())
                            + ". Chăm sóc tại nhà nên đánh giá lại hằng tháng.";
                    k.refType = "PATIENT";
                    k.refId = patientId;
                    return k;
                }, -olderThanDays);
    }
}
