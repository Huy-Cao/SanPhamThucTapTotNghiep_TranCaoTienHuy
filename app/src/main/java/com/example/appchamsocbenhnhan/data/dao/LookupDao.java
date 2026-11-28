package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.AdlLevel;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class LookupDao {

    public static class Item {
        public final int id;
        public final String name;

        public Item(int id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public List<Item> provinces() {
        return Tx.read(c -> Sql.query(c,
                "SELECT province_id, province_name FROM provinces ORDER BY province_name",
                rs -> new Item(rs.getInt(1), rs.getString(2))));
    }

    public List<Item> districts(int provinceId) {
        return Tx.read(c -> Sql.query(c,
                "SELECT district_id, district_name FROM districts "
              + "WHERE province_id = ? ORDER BY district_name",
                rs -> new Item(rs.getInt(1), rs.getString(2)), provinceId));
    }

    public List<Skill> allSkills() {
        return Tx.read(c -> Sql.query(c,
                "SELECT skill_id, skill_code, skill_name, is_active FROM skills "
              + "WHERE is_active = 1 ORDER BY skill_name",
                LookupDao::mapSkill));
    }

    public List<AdlDomain> adlDomains() {
        return Tx.read(c -> Sql.query(c,
                "SELECT domain_id, domain_code, domain_name, display_order FROM adl_domains "
              + "WHERE is_active = 1 ORDER BY display_order",
                rs -> {
                    AdlDomain d = new AdlDomain();
                    d.domainId = rs.getInt("domain_id");
                    d.domainCode = rs.getString("domain_code");
                    d.domainName = rs.getString("domain_name");
                    d.displayOrder = rs.getInt("display_order");
                    d.level = AdlLevel.INDEPENDENT;
                    return d;
                }));
    }

    public List<ServiceType> serviceTypes(boolean onlyActive) {
        return Tx.read(c -> {
            List<ServiceType> list = Sql.query(c,
                    "SELECT service_type_id, service_code, service_name, description, "
                  + "default_hourly_rate, is_active FROM service_types "
                  + (onlyActive ? "WHERE is_active = 1 " : "")
                  + "ORDER BY service_name",
                    LookupDao::mapService);
            for (ServiceType st : list) {
                st.requiredSkills = requiredSkills(c, st.serviceTypeId);
            }
            return list;
        });
    }

    public List<Skill> requiredSkills(Connection c, int serviceTypeId) throws SQLException {
        return Sql.query(c,
                "SELECT s.skill_id, s.skill_code, s.skill_name, s.is_active "
              + "FROM service_type_required_skills rs "
              + "JOIN skills s ON s.skill_id = rs.skill_id "
              + "WHERE rs.service_type_id = ? ORDER BY s.skill_name",
                LookupDao::mapSkill, serviceTypeId);
    }

    public List<Skill> requiredSkillsForShift(Connection c, long shiftId) throws SQLException {
        return Sql.query(c,
                "SELECT s.skill_id, s.skill_code, s.skill_name, s.is_active "
              + "FROM shifts sh "
              + "JOIN care_plans cp ON cp.care_plan_id = sh.care_plan_id "
              + "JOIN service_requests sr ON sr.request_id = cp.request_id "
              + "JOIN service_type_required_skills rs ON rs.service_type_id = sr.service_type_id "
              + "JOIN skills s ON s.skill_id = rs.skill_id "
              + "WHERE sh.shift_id = ?",
                LookupDao::mapSkill, shiftId);
    }

    private static Skill mapSkill(ResultSet rs) throws SQLException {
        Skill s = new Skill();
        s.skillId = rs.getInt("skill_id");
        s.skillCode = rs.getString("skill_code");
        s.skillName = rs.getString("skill_name");
        s.active = rs.getInt("is_active") == 1;
        return s;
    }

    private static ServiceType mapService(ResultSet rs) throws SQLException {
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

    public static String nextCode(Connection c, String table, String column, String prefix,
                                  int digits) throws SQLException {
        StringBuilder pattern = new StringBuilder(prefix);
        for (int i = 0; i < digits; i++) {
            pattern.append("[0-9]");
        }
        String sql = "SELECT MAX(" + column + ") FROM " + table + " WHERE " + column + " LIKE ?";
        String max = Sql.queryOne(c, sql, rs -> rs.getString(1), pattern.toString());

        long next = 1;
        if (max != null && max.length() == prefix.length() + digits) {
            try {
                next = Long.parseLong(max.substring(prefix.length())) + 1;
            } catch (NumberFormatException ignored) {
                next = 1;
            }
        }
        return prefix + String.format(java.util.Locale.ROOT, "%0" + digits + "d", next);
    }

    @SuppressWarnings("unused")
    private static BigDecimal unusedKeepImport() {
        return BigDecimal.ZERO;
    }
}
