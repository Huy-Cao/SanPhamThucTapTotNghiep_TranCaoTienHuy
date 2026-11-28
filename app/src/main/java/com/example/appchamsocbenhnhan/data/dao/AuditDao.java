package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.AuditLog;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class AuditDao {

    public static final String CREATE = "CREATE";
    public static final String UPDATE = "UPDATE";
    public static final String DELETE = "DELETE";
    public static final String APPROVE = "APPROVE";
    public static final String REJECT = "REJECT";
    public static final String ASSIGN = "ASSIGN";
    public static final String CANCEL = "CANCEL";

    public void log(Connection c, long userId, String action, String entityType,
                    Long entityId, String detail) throws SQLException {
        Sql.update(c,
                "INSERT INTO audit_logs (user_id, action, entity_type, entity_id, detail) "
              + "VALUES (?, ?, ?, ?, ?)",
                userId, action, entityType, entityId, detail);
    }

    public List<AuditLog> recent(Connection c, String actionFilter, String keyword, int limit)
            throws SQLException {
        StringBuilder sb = new StringBuilder(
                "SELECT TOP (?) a.audit_id, a.user_id, u.full_name, a.action, "
              + "a.entity_type, a.entity_id, a.detail, a.created_at "
              + "FROM audit_logs a LEFT JOIN users u ON u.user_id = a.user_id WHERE 1 = 1");
        java.util.List<Object> args = new java.util.ArrayList<>();
        args.add(limit);
        if (actionFilter != null) {
            sb.append(" AND a.action = ?");
            args.add(actionFilter);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            sb.append(" AND (u.full_name LIKE ? OR a.detail LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }

        sb.append(" ORDER BY a.created_at DESC, a.audit_id DESC");
        return Sql.query(c, sb.toString(), AuditDao::map, args.toArray());
    }

    private static AuditLog map(java.sql.ResultSet rs) throws SQLException {
        AuditLog a = new AuditLog();
        a.auditId = rs.getLong("audit_id");
        long uid = rs.getLong("user_id");
        a.userId = rs.wasNull() ? null : uid;
        a.userName = rs.getString("full_name");
        a.action = rs.getString("action");
        a.entityType = rs.getString("entity_type");
        long eid = rs.getLong("entity_id");
        a.entityId = rs.wasNull() ? null : eid;
        a.detail = rs.getString("detail");
        a.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        return a;
    }
}
