package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.Assessment;
import com.example.appchamsocbenhnhan.domain.model.AdlLevel;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class AssessmentDao {

    private static final String COLS = "a.assessment_id, a.patient_id, a.version_no, a.assessed_by, u.full_name, "
            + "a.assessed_at, a.summary, a.is_current";

    private static final String FROM = " FROM care_assessments a JOIN users u ON u.user_id = a.assessed_by ";

    public Assessment current(Connection c, long patientId) throws SQLException {
        Assessment a = Sql.queryOne(c,
                "SELECT " + COLS + FROM + "WHERE a.patient_id = ? AND a.is_current = 1",
                AssessmentDao::map, patientId);
        if (a != null) {
            a.items = itemsOf(c, a.assessmentId);
        }
        return a;
    }

    public List<Assessment> history(Connection c, long patientId) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM + "WHERE a.patient_id = ? ORDER BY a.version_no DESC",
                AssessmentDao::map, patientId);
    }

    public Assessment byId(Connection c, long assessmentId) throws SQLException {
        Assessment a = Sql.queryOne(c,
                "SELECT " + COLS + FROM + "WHERE a.assessment_id = ?",
                AssessmentDao::map, assessmentId);
        if (a != null) {
            a.items = itemsOf(c, a.assessmentId);
        }
        return a;
    }

    public List<AdlDomain> itemsOf(Connection c, long assessmentId) throws SQLException {
        return Sql.query(c,
                "SELECT d.domain_id, d.domain_code, d.domain_name, d.display_order, "
                        + "i.level_code, i.note "
                        + "FROM adl_domains d "
                        + "LEFT JOIN care_assessment_items i ON i.domain_id = d.domain_id "
                        + "  AND i.assessment_id = ? "
                        + "WHERE d.is_active = 1 ORDER BY d.display_order",
                rs -> {
                    AdlDomain d = new AdlDomain();
                    d.domainId = rs.getInt("domain_id");
                    d.domainCode = rs.getString("domain_code");
                    d.domainName = rs.getString("domain_name");
                    d.displayOrder = rs.getInt("display_order");
                    d.level = AdlLevel.from(rs.getString("level_code"));
                    d.note = rs.getString("note");
                    return d;
                }, assessmentId);
    }

    public void clearCurrent(Connection c, long patientId) throws SQLException {
        Sql.update(c,
                "UPDATE care_assessments SET is_current = 0 "
                        + "WHERE patient_id = ? AND is_current = 1",
                patientId);
    }

    public int nextVersion(Connection c, long patientId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT ISNULL(MAX(version_no), 0) + 1 FROM care_assessments WHERE patient_id = ?",
                patientId);
    }

    public long insert(Connection c, long patientId, int version, long assessedBy,
            String summary) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO care_assessments (patient_id, version_no, assessed_by, summary, "
                        + "is_current) VALUES (?, ?, ?, ?, 1)",
                patientId, version, assessedBy, summary);
    }

    public void insertItem(Connection c, long assessmentId, int domainId, AdlLevel level,
            String note) throws SQLException {
        Sql.update(c,
                "INSERT INTO care_assessment_items (assessment_id, domain_id, level_code, note) "
                        + "VALUES (?, ?, ?, ?)",
                assessmentId, domainId, level.name(), note);
    }

    public List<Long> patientsNeedingReassessment(Connection c, int staleDays)
            throws SQLException {
        return Sql.query(c,
                "SELECT p.patient_id FROM patients p "
                        + "WHERE p.status = 'ACTIVE' AND ("
                        + "   NOT EXISTS (SELECT 1 FROM care_assessments a "
                        + "               WHERE a.patient_id = p.patient_id AND a.is_current = 1) "
                        + "   OR EXISTS (SELECT 1 FROM care_assessments a "
                        + "              WHERE a.patient_id = p.patient_id AND a.is_current = 1 "
                        + "              AND a.assessed_at < DATEADD(DAY, -?, SYSDATETIME())))",
                rs -> rs.getLong(1), staleDays);
    }

    static Assessment map(ResultSet rs) throws SQLException {
        Assessment a = new Assessment();
        a.assessmentId = rs.getLong("assessment_id");
        a.patientId = rs.getLong("patient_id");
        a.versionNo = rs.getInt("version_no");
        a.assessedBy = rs.getLong("assessed_by");
        a.assessorName = rs.getString("full_name");
        a.assessedAt = Dates.toDateTime(rs.getTimestamp("assessed_at"));
        a.summary = rs.getString("summary");
        a.current = rs.getInt("is_current") == 1;
        return a;
    }
}
