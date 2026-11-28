package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.Proficiency;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CaregiverDao {

    private static final String COLS =
            "c.caregiver_id, c.user_id, c.caregiver_code, u.full_name, u.phone, u.avatar_url, "
          + "c.hire_date, c.years_of_exp, c.hourly_rate, c.bio, c.status, "
          + "(SELECT COUNT(*) FROM caregiver_skills cs WHERE cs.caregiver_id = c.caregiver_id) "
          + "  AS skill_count, "
          + "(SELECT MIN(cc.expiry_date) FROM caregiver_certificates cc "
          + "  WHERE cc.caregiver_id = c.caregiver_id AND cc.expiry_date IS NOT NULL) "
          + "  AS nearest_expiry";

    private static final String FROM = " FROM caregivers c JOIN users u ON u.user_id = c.user_id ";

    public List<Caregiver> search(Connection c, String keyword, CaregiverStatus status, int limit)
            throws SQLException {
        StringBuilder sb = new StringBuilder("SELECT TOP (?) " + COLS + FROM + "WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        args.add(limit);
        if (keyword != null && !keyword.trim().isEmpty()) {
            sb.append(" AND (u.full_name LIKE ? OR c.caregiver_code LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (status != null) {
            sb.append(" AND c.status = ?");
            args.add(status.name());
        }
        sb.append(" ORDER BY u.full_name");
        return Sql.query(c, sb.toString(), CaregiverDao::map, args.toArray());
    }

    public Caregiver byId(Connection c, long caregiverId) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE c.caregiver_id = ?",
                CaregiverDao::map, caregiverId);
    }

    public Caregiver byUserId(Connection c, long userId) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE c.user_id = ?",
                CaregiverDao::map, userId);
    }

    public List<Caregiver> assignableCandidates(Connection c) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM
              + "WHERE c.status IN ('AVAILABLE', 'BUSY') AND u.status = 'ACTIVE' "
              + "AND u.deleted_at IS NULL ORDER BY u.full_name",
                CaregiverDao::map);
    }

    public long insert(Connection c, Caregiver g) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO caregivers (user_id, caregiver_code, hire_date, years_of_exp, "
              + "hourly_rate, bio, status) VALUES (?, ?, ?, ?, ?, ?, ?)",
                g.userId, g.caregiverCode, g.hireDate, g.yearsOfExp, g.hourlyRate, g.bio,
                g.status == null ? CaregiverStatus.AVAILABLE.name() : g.status.name());
    }

    public void update(Connection c, Caregiver g) throws SQLException {
        Sql.update(c,
                "UPDATE caregivers SET caregiver_code = ?, hire_date = ?, years_of_exp = ?, "
              + "hourly_rate = ?, bio = ?, updated_at = SYSDATETIME() WHERE caregiver_id = ?",
                g.caregiverCode, g.hireDate, g.yearsOfExp, g.hourlyRate, g.bio, g.caregiverId);
    }

    public void changeStatus(Connection c, long caregiverId, CaregiverStatus to,
                             String reason, long changedBy) throws SQLException {
        String from = Sql.queryOne(c,
                "SELECT status FROM caregivers WHERE caregiver_id = ?",
                rs -> rs.getString(1), caregiverId);

        if (from != null && from.equals(to.name())) {
            return;
        }

        Sql.update(c,
                "UPDATE caregiver_status_history "
              + "   SET effective_to = CASE "
              + "         WHEN CAST(SYSDATETIME() AS DATETIME2(0)) > effective_from "
              + "         THEN CAST(SYSDATETIME() AS DATETIME2(0)) "
              + "         ELSE DATEADD(SECOND, 1, effective_from) END "
              + " WHERE caregiver_id = ? AND effective_to IS NULL", caregiverId);

        Sql.update(c,
                "UPDATE caregivers SET status = ?, updated_at = SYSDATETIME() "
              + "WHERE caregiver_id = ?", to.name(), caregiverId);

        Sql.update(c,
                "INSERT INTO caregiver_status_history (caregiver_id, from_status, to_status, "
              + "        effective_from, reason, changed_by) "
              + "SELECT ?, ?, ?, "
              + "       CASE WHEN m.moc IS NULL "
              + "              OR m.moc <= CAST(SYSDATETIME() AS DATETIME2(0)) "
              + "            THEN CAST(SYSDATETIME() AS DATETIME2(0)) ELSE m.moc END, "
              + "       ?, ? "
              + "  FROM (SELECT MAX(effective_to) AS moc FROM caregiver_status_history "
              + "         WHERE caregiver_id = ?) m",
                caregiverId, from, to.name(), reason, changedBy, caregiverId);
    }

    public List<Skill> skillMatrix(Connection c, long caregiverId) throws SQLException {
        return Sql.query(c,
                "SELECT s.skill_id, s.skill_code, s.skill_name, s.is_active, "
              + "cs.proficiency, CASE WHEN cs.caregiver_id IS NULL THEN 0 ELSE 1 END AS owned "
              + "FROM skills s "
              + "LEFT JOIN caregiver_skills cs ON cs.skill_id = s.skill_id "
              + "  AND cs.caregiver_id = ? "
              + "WHERE s.is_active = 1 ORDER BY s.skill_name",
                rs -> {
                    Skill s = new Skill();
                    s.skillId = rs.getInt("skill_id");
                    s.skillCode = rs.getString("skill_code");
                    s.skillName = rs.getString("skill_name");
                    s.active = rs.getInt("is_active") == 1;
                    s.proficiency = Proficiency.from(rs.getString("proficiency"));
                    s.owned = rs.getInt("owned") == 1;
                    return s;
                }, caregiverId);
    }

    public List<Skill> skillsOf(Connection c, long caregiverId) throws SQLException {
        return Sql.query(c,
                "SELECT s.skill_id, s.skill_code, s.skill_name, s.is_active, cs.proficiency "
              + "FROM caregiver_skills cs JOIN skills s ON s.skill_id = cs.skill_id "
              + "WHERE cs.caregiver_id = ? ORDER BY s.skill_name",
                rs -> {
                    Skill s = new Skill();
                    s.skillId = rs.getInt("skill_id");
                    s.skillCode = rs.getString("skill_code");
                    s.skillName = rs.getString("skill_name");
                    s.active = rs.getInt("is_active") == 1;
                    s.proficiency = Proficiency.from(rs.getString("proficiency"));
                    s.owned = true;
                    return s;
                }, caregiverId);
    }

    public void setSkill(Connection c, long caregiverId, int skillId, Proficiency p)
            throws SQLException {
        int n = Sql.update(c,
                "UPDATE caregiver_skills SET proficiency = ? WHERE caregiver_id = ? AND skill_id = ?",
                p.name(), caregiverId, skillId);
        if (n == 0) {
            Sql.update(c,
                    "INSERT INTO caregiver_skills (caregiver_id, skill_id, proficiency) "
                  + "VALUES (?, ?, ?)", caregiverId, skillId, p.name());
        }
    }

    public void removeSkill(Connection c, long caregiverId, int skillId) throws SQLException {
        Sql.update(c, "DELETE FROM caregiver_skills WHERE caregiver_id = ? AND skill_id = ?",
                caregiverId, skillId);
    }

    public List<String> missingSkillsForShift(Connection c, long caregiverId, long shiftId)
            throws SQLException {
        return Sql.query(c,
                "SELECT s.skill_name FROM shifts sh "
              + "JOIN care_plans cp ON cp.care_plan_id = sh.care_plan_id "
              + "JOIN service_requests sr ON sr.request_id = cp.request_id "
              + "JOIN service_type_required_skills rs ON rs.service_type_id = sr.service_type_id "
              + "JOIN skills s ON s.skill_id = rs.skill_id "
              + "WHERE sh.shift_id = ? AND NOT EXISTS ("
              + "  SELECT 1 FROM caregiver_skills cs "
              + "  WHERE cs.caregiver_id = ? AND cs.skill_id = rs.skill_id)",
                rs -> rs.getString(1), shiftId, caregiverId);
    }

    public Map<Long, List<String>> missingSkillsForShiftAll(Connection c, long shiftId)
            throws SQLException {
        Map<Long, List<String>> out = new HashMap<>();
        Sql.query(c,
                "SELECT cg.caregiver_id, s.skill_name FROM shifts sh "
              + "JOIN care_plans cp ON cp.care_plan_id = sh.care_plan_id "
              + "JOIN service_requests sr ON sr.request_id = cp.request_id "
              + "JOIN service_type_required_skills rs ON rs.service_type_id = sr.service_type_id "
              + "JOIN skills s ON s.skill_id = rs.skill_id "
              + "CROSS JOIN caregivers cg "
              + "WHERE sh.shift_id = ? AND NOT EXISTS ("
              + "  SELECT 1 FROM caregiver_skills cs "
              + "  WHERE cs.caregiver_id = cg.caregiver_id AND cs.skill_id = rs.skill_id)",
                rs -> {
                    long id = rs.getLong(1);
                    List<String> ds = out.get(id);
                    if (ds == null) {
                        ds = new ArrayList<>();
                        out.put(id, ds);
                    }
                    ds.add(rs.getString(2));
                    return null;
                }, shiftId);
        return out;
    }

    public List<Certificate> certificates(Connection c, long caregiverId) throws SQLException {
        return Sql.query(c,
                "SELECT certificate_id, caregiver_id, certificate_name, issued_by, "
              + "issue_date, expiry_date, file_url FROM caregiver_certificates "
              + "WHERE caregiver_id = ? ORDER BY expiry_date",
                rs -> {
                    Certificate t = new Certificate();
                    t.certificateId = rs.getLong("certificate_id");
                    t.caregiverId = rs.getLong("caregiver_id");
                    t.certificateName = rs.getString("certificate_name");
                    t.issuedBy = rs.getString("issued_by");
                    t.issueDate = Dates.toDate(rs.getDate("issue_date"));
                    t.expiryDate = Dates.toDate(rs.getDate("expiry_date"));
                    t.fileUrl = rs.getString("file_url");
                    return t;
                }, caregiverId);
    }

    public long insertCertificate(Connection c, Certificate t) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO caregiver_certificates (caregiver_id, certificate_name, issued_by, "
              + "issue_date, expiry_date, file_url) VALUES (?, ?, ?, ?, ?, ?)",
                t.caregiverId, t.certificateName, t.issuedBy, t.issueDate, t.expiryDate, t.fileUrl);
    }

    public boolean hasValidCertificate(Connection c, long caregiverId, LocalDateTime when)
            throws SQLException {
        return Sql.queryLong(c,
                "SELECT COUNT(*) FROM caregiver_certificates WHERE caregiver_id = ? "
              + "AND (expiry_date IS NULL OR expiry_date >= CAST(? AS DATE))",
                caregiverId, when) > 0;
    }

    public Set<Long> withValidCertificateAt(Connection c, LocalDateTime when)
            throws SQLException {
        Set<Long> out = new HashSet<>();
        Sql.query(c,
                "SELECT DISTINCT caregiver_id FROM caregiver_certificates "
              + "WHERE expiry_date IS NULL OR expiry_date >= CAST(? AS DATE)",
                rs -> {
                    out.add(rs.getLong(1));
                    return null;
                }, when);
        return out;
    }

    public int countAvailable(Connection c) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM caregivers WHERE status = 'AVAILABLE'");
    }

    static Caregiver map(ResultSet rs) throws SQLException {
        Caregiver g = new Caregiver();
        g.caregiverId = rs.getLong("caregiver_id");
        g.userId = rs.getLong("user_id");
        g.caregiverCode = rs.getString("caregiver_code");
        g.fullName = rs.getString("full_name");
        g.phone = rs.getString("phone");
        g.avatarUrl = rs.getString("avatar_url");
        g.hireDate = Dates.toDate(rs.getDate("hire_date"));
        g.yearsOfExp = rs.getInt("years_of_exp");
        g.hourlyRate = rs.getBigDecimal("hourly_rate");
        g.bio = rs.getString("bio");
        g.status = CaregiverStatus.from(rs.getString("status"));
        g.skillCount = rs.getInt("skill_count");
        g.nearestCertExpiry = Dates.toDate(rs.getDate("nearest_expiry"));
        return g;
    }
}
