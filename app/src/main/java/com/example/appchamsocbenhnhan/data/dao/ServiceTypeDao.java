package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Skill;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ServiceTypeDao {

    private static final String COLS =
            "st.service_type_id, st.service_code, st.service_name, st.description, "
          + "st.default_hourly_rate, st.is_active";

    public List<ServiceType> all(Connection c, boolean onlyActive) throws SQLException {
        List<ServiceType> list = Sql.query(c,
                "SELECT " + COLS + " FROM service_types st "
              + (onlyActive ? "WHERE st.is_active = 1 " : "")
              + "ORDER BY st.is_active DESC, st.service_name",
                ServiceTypeDao::map);
        for (ServiceType t : list) {
            t.requiredSkills = requiredSkills(c, t.serviceTypeId);
        }
        return list;
    }

    public ServiceType byId(Connection c, int id) throws SQLException {
        ServiceType t = Sql.queryOne(c,
                "SELECT " + COLS + " FROM service_types st WHERE st.service_type_id = ?",
                ServiceTypeDao::map, id);
        if (t != null) {
            t.requiredSkills = requiredSkills(c, id);
        }
        return t;
    }

    public List<Skill> skillMatrix(Connection c, int serviceTypeId) throws SQLException {
        return Sql.query(c,
                "SELECT s.skill_id, s.skill_code, s.skill_name, s.is_active, "
              + "CASE WHEN rs.skill_id IS NULL THEN 0 ELSE 1 END AS required "
              + "FROM skills s "
              + "LEFT JOIN service_type_required_skills rs ON rs.skill_id = s.skill_id "
              + "  AND rs.service_type_id = ? "
              + "WHERE s.is_active = 1 ORDER BY s.skill_name",
                rs -> {
                    Skill s = new Skill();
                    s.skillId = rs.getInt("skill_id");
                    s.skillCode = rs.getString("skill_code");
                    s.skillName = rs.getString("skill_name");
                    s.active = rs.getInt("is_active") == 1;
                    s.owned = rs.getInt("required") == 1;
                    return s;
                }, serviceTypeId);
    }

    public List<Skill> requiredSkills(Connection c, int serviceTypeId) throws SQLException {
        return Sql.query(c,
                "SELECT s.skill_id, s.skill_code, s.skill_name, s.is_active "
              + "FROM service_type_required_skills rs "
              + "JOIN skills s ON s.skill_id = rs.skill_id "
              + "WHERE rs.service_type_id = ? ORDER BY s.skill_name",
                rs -> {
                    Skill s = new Skill();
                    s.skillId = rs.getInt("skill_id");
                    s.skillCode = rs.getString("skill_code");
                    s.skillName = rs.getString("skill_name");
                    s.active = rs.getInt("is_active") == 1;
                    s.owned = true;
                    return s;
                }, serviceTypeId);
    }

    public int insert(Connection c, ServiceType t) throws SQLException {
        return (int) Sql.insert(c,
                "INSERT INTO service_types (service_code, service_name, description, "
              + "default_hourly_rate, is_active) VALUES (?, ?, ?, ?, 1)",
                t.serviceCode, t.serviceName, t.description, t.defaultHourlyRate);
    }

    public void update(Connection c, ServiceType t) throws SQLException {
        Sql.update(c,
                "UPDATE service_types SET service_name = ?, description = ?, "
              + "default_hourly_rate = ? WHERE service_type_id = ?",
                t.serviceName, t.description, t.defaultHourlyRate, t.serviceTypeId);
    }

    public void setActive(Connection c, int serviceTypeId, boolean active) throws SQLException {
        Sql.update(c, "UPDATE service_types SET is_active = ? WHERE service_type_id = ?",
                active, serviceTypeId);
    }

    public void addRequiredSkill(Connection c, int serviceTypeId, int skillId)
            throws SQLException {
        Sql.update(c,
                "INSERT INTO service_type_required_skills (service_type_id, skill_id) "
              + "SELECT ?, ? WHERE NOT EXISTS (SELECT 1 FROM service_type_required_skills "
              + "  WHERE service_type_id = ? AND skill_id = ?)",
                serviceTypeId, skillId, serviceTypeId, skillId);
    }

    public void removeRequiredSkill(Connection c, int serviceTypeId, int skillId)
            throws SQLException {
        Sql.update(c,
                "DELETE FROM service_type_required_skills "
              + "WHERE service_type_id = ? AND skill_id = ?", serviceTypeId, skillId);
    }

    public int countLiveRequests(Connection c, int serviceTypeId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM service_requests WHERE service_type_id = ? "
              + "AND status NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED')", serviceTypeId);
    }

    public List<String> caregiversMissingSkill(Connection c, int serviceTypeId, int skillId)
            throws SQLException {
        return Sql.query(c,
                "SELECT DISTINCT u.full_name FROM shift_assignments a "
              + "JOIN shifts s ON s.shift_id = a.shift_id "
              + "JOIN care_plans cp ON cp.care_plan_id = s.care_plan_id "
              + "JOIN service_requests sr ON sr.request_id = cp.request_id "
              + "JOIN caregivers cg ON cg.caregiver_id = a.caregiver_id "
              + "JOIN users u ON u.user_id = cg.user_id "
              + "WHERE sr.service_type_id = ? AND a.is_active = 1 "
              + "AND a.status IN ('PENDING', 'ACCEPTED') "
              + "AND s.start_datetime > SYSDATETIME() "
              + "AND NOT EXISTS (SELECT 1 FROM caregiver_skills cs "
              + "  WHERE cs.caregiver_id = a.caregiver_id AND cs.skill_id = ?)",
                rs -> rs.getString(1), serviceTypeId, skillId);
    }

    static ServiceType map(ResultSet rs) throws SQLException {
        ServiceType t = new ServiceType();
        t.serviceTypeId = rs.getInt("service_type_id");
        t.serviceCode = rs.getString("service_code");
        t.serviceName = rs.getString("service_name");
        t.description = rs.getString("description");
        t.defaultHourlyRate = rs.getBigDecimal("default_hourly_rate");
        t.active = rs.getInt("is_active") == 1;
        t.requiredSkills = new ArrayList<>();
        return t;
    }

    @SuppressWarnings("unused")
    private static BigDecimal keepImport() {
        return BigDecimal.ZERO;
    }
}
