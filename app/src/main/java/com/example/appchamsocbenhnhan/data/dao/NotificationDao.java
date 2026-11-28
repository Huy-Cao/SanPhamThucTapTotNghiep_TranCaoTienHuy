package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Notification;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class NotificationDao {

    public static final String T_SHIFT_ASSIGNED = "SHIFT_ASSIGNED";
    public static final String T_SHIFT_REPLACED = "SHIFT_REPLACED";
    public static final String T_SHIFT_REJECTED = "SHIFT_REJECTED";
    public static final String T_SHIFT_CANCELLED = "SHIFT_CANCELLED";
    public static final String T_INCIDENT = "INCIDENT";
    public static final String T_REQUEST_APPROVED = "REQUEST_APPROVED";
    public static final String T_REQUEST_REJECTED = "REQUEST_REJECTED";
    public static final String T_SHIFT_REPORT = "SHIFT_REPORT";
    public static final String T_LEAVE_REQUESTED = "LEAVE_REQUESTED";
    public static final String T_LEAVE_APPROVED = "LEAVE_APPROVED";
    public static final String T_LEAVE_REJECTED = "LEAVE_REJECTED";
    public static final String T_CLAIM_SUBMITTED = "CLAIM_SUBMITTED";
    public static final String T_CLAIM_APPROVED = "CLAIM_APPROVED";
    public static final String T_CLAIM_REJECTED = "CLAIM_REJECTED";
    public static final String T_CLAIM_LOST = "CLAIM_LOST";
    public static final String T_INVOICE_ISSUED = "INVOICE_ISSUED";
    public static final String T_MEDICATION_ALERT = "MEDICATION_ALERT";
    public static final String T_REMINDER = "REMINDER";
    public static final String T_FEEDBACK = "FEEDBACK";

    public void push(Connection c, long userId, String title, String message,
                     String type, String refType, Long refId) throws SQLException {
        Sql.update(c,
                "INSERT INTO notifications (user_id, title, message, notif_type, "
              + "ref_entity_type, ref_entity_id) VALUES (?, ?, ?, ?, ?, ?)",
                userId, title, message, type, refType, refId);
    }

    public void pushToCoordinators(Connection c, String title, String message,
                                   String type, String refType, Long refId) throws SQLException {
        Sql.update(c,
                "INSERT INTO notifications (user_id, title, message, notif_type, "
              + "ref_entity_type, ref_entity_id) "
              + "SELECT u.user_id, ?, ?, ?, ?, ? FROM users u "
              + "JOIN user_roles ur ON ur.user_id = u.user_id "
              + "JOIN roles r ON r.role_id = ur.role_id "
              + "WHERE r.role_code = 'COORDINATOR' AND u.status = 'ACTIVE' "
              + "AND u.deleted_at IS NULL",
                title, message, type, refType, refId);
    }

    public void pushToFamily(Connection c, long patientId, String title, String message,
                             String type, String refType, Long refId) throws SQLException {
        Sql.update(c,
                "INSERT INTO notifications (user_id, title, message, notif_type, "
              + "ref_entity_type, ref_entity_id) "
              + "SELECT pc.user_id, ?, ?, ?, ?, ? FROM patient_contacts pc "
              + "JOIN users u ON u.user_id = pc.user_id "
              + "WHERE pc.patient_id = ? AND pc.user_id IS NOT NULL "
              + "AND pc.can_view_care = 1 AND u.status = 'ACTIVE' AND u.deleted_at IS NULL",
                title, message, type, refType, refId, patientId);
    }

    public List<Notification> forUser(long userId, int limit) {
        return Tx.read(c -> Sql.query(c,
                "SELECT TOP (?) notification_id, user_id, title, message, notif_type, "
              + "ref_entity_type, ref_entity_id, is_read, created_at "
              + "FROM notifications WHERE user_id = ? "

              + "ORDER BY created_at DESC, notification_id DESC",
                NotificationDao::map, limit, userId));
    }

    public int unreadCount(long userId) {
        long n = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0",
                userId));
        return (int) n;
    }

    public void markRead(long notificationId, long userId) {

        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE notifications SET is_read = 1 WHERE notification_id = ? AND user_id = ?",
                notificationId, userId));
    }

    public void markAllRead(long userId) {
        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0",
                userId));
    }

    private static Notification map(java.sql.ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.notificationId = rs.getLong("notification_id");
        n.userId = rs.getLong("user_id");
        n.title = rs.getString("title");
        n.message = rs.getString("message");
        n.type = rs.getString("notif_type");
        n.refEntityType = rs.getString("ref_entity_type");
        long r = rs.getLong("ref_entity_id");
        n.refEntityId = rs.wasNull() ? null : r;
        n.read = rs.getInt("is_read") == 1;
        n.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        return n;
    }
}
