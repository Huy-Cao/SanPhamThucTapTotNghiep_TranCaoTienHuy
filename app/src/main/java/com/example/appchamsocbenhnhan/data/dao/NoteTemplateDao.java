package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.NoteTemplate;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class NoteTemplateDao {

    private static final String COLS =
            "t.template_id, t.service_type_id, st.service_name, t.title, t.body, "
          + "t.is_active, cu.full_name AS created_name, t.created_at, "
          + "ru.full_name AS retired_name, t.retired_at, t.retire_reason";

    private static final String FROM =
            " FROM note_templates t "
          + "LEFT JOIN service_types st ON st.service_type_id = t.service_type_id "
          + "JOIN users cu ON cu.user_id = t.created_by "
          + "LEFT JOIN users ru ON ru.user_id = t.retired_by ";

    private static NoteTemplate map(ResultSet rs) throws SQLException {
        NoteTemplate t = new NoteTemplate();
        t.templateId = rs.getLong("template_id");
        int sid = rs.getInt("service_type_id");
        t.serviceTypeId = rs.wasNull() ? null : sid;
        t.serviceName = rs.getString("service_name");
        t.title = rs.getString("title");
        t.body = rs.getString("body");
        t.active = rs.getInt("is_active") == 1;
        t.createdByName = rs.getString("created_name");
        t.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        t.retiredByName = rs.getString("retired_name");
        t.retiredAt = Dates.toDateTime(rs.getTimestamp("retired_at"));
        t.retireReason = rs.getString("retire_reason");
        return t;
    }

    public NoteTemplate byId(Connection c, long id) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE t.template_id = ?",
                NoteTemplateDao::map, id);
    }

    public List<NoteTemplate> activeFor(Connection c, Integer serviceTypeId)
            throws SQLException {
        if (serviceTypeId == null) {
            return Sql.query(c, "SELECT " + COLS + FROM
                  + "WHERE t.is_active = 1 ORDER BY t.service_type_id, t.title",
                    NoteTemplateDao::map);
        }
        return Sql.query(c, "SELECT " + COLS + FROM
              + "WHERE t.is_active = 1 AND (t.service_type_id IS NULL "
              + "OR t.service_type_id = ?) ORDER BY t.service_type_id, t.title",
                NoteTemplateDao::map, serviceTypeId);
    }

    public List<NoteTemplate> forShift(Connection c, long shiftId) throws SQLException {
        return Sql.query(c, "SELECT " + COLS + FROM
              + "WHERE t.is_active = 1 AND (t.service_type_id IS NULL OR t.service_type_id = "
              + "(SELECT sr.service_type_id FROM shifts s "
              + "   JOIN care_plans cp ON cp.care_plan_id = s.care_plan_id "
              + "   JOIN service_requests sr ON sr.request_id = cp.request_id "
              + "  WHERE s.shift_id = ?)) ORDER BY t.service_type_id, t.title",
                NoteTemplateDao::map, shiftId);
    }

    public List<NoteTemplate> history(Connection c) throws SQLException {
        return Sql.query(c, "SELECT " + COLS + FROM + "ORDER BY t.is_active DESC, "
              + "t.template_id DESC", NoteTemplateDao::map);
    }

    public long insert(Connection c, Integer serviceTypeId, String title, String body,
                       long createdBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO note_templates (service_type_id, title, body, created_by) "
              + "VALUES (?, ?, ?, ?)", serviceTypeId, title, body, createdBy);
    }

    public int retire(Connection c, long id, long by, String reason) throws SQLException {
        return Sql.update(c,
                "UPDATE note_templates SET is_active = 0, retired_by = ?, "
              + "retired_at = SYSDATETIME(), retire_reason = ? "
              + "WHERE template_id = ? AND is_active = 1", by, reason, id);
    }

    public int copiedTemplateCount(Connection c, long caregiverId, int days)
            throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM care_records r "
              + "WHERE r.caregiver_id = ? "
              + "AND r.recorded_at >= DATEADD(DAY, ?, SYSDATETIME()) "
              + "AND EXISTS (SELECT 1 FROM note_templates t WHERE t.body = r.note)",
                caregiverId, -days);
    }
}
