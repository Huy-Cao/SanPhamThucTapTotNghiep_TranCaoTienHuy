package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.CaregiverRating;
import com.example.appchamsocbenhnhan.data.model.ShiftFeedback;
import com.example.appchamsocbenhnhan.domain.model.FeedbackStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class FeedbackDao {

    private static final String COLS =
            "f.feedback_id, f.shift_id, s.start_datetime, p.full_name AS patient_name, "
          + "cu.full_name AS cg_name, f.rated_by, ru.full_name AS rated_name, f.rating, "
          + "f.comment, f.status, hu.full_name AS handled_name, f.handled_at, "
          + "f.handling_note, f.created_at, f.updated_at";

    private static final String FROM =
            " FROM shift_feedback f "
          + "JOIN shifts s ON s.shift_id = f.shift_id "
          + "JOIN patients p ON p.patient_id = s.patient_id "
          + "LEFT JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
          + "LEFT JOIN caregivers g ON g.caregiver_id = a.caregiver_id "
          + "LEFT JOIN users cu ON cu.user_id = g.user_id "
          + "JOIN users ru ON ru.user_id = f.rated_by "
          + "LEFT JOIN users hu ON hu.user_id = f.handled_by ";

    private static ShiftFeedback map(ResultSet rs) throws SQLException {
        ShiftFeedback f = new ShiftFeedback();
        f.feedbackId = rs.getLong("feedback_id");
        f.shiftId = rs.getLong("shift_id");
        f.shiftStart = Dates.toDateTime(rs.getTimestamp("start_datetime"));
        f.patientName = rs.getString("patient_name");
        f.caregiverName = rs.getString("cg_name");
        f.ratedBy = rs.getLong("rated_by");
        f.ratedByName = rs.getString("rated_name");
        f.rating = rs.getInt("rating");
        f.comment = rs.getString("comment");
        f.status = FeedbackStatus.from(rs.getString("status"));
        f.handledByName = rs.getString("handled_name");
        f.handledAt = Dates.toDateTime(rs.getTimestamp("handled_at"));
        f.handlingNote = rs.getString("handling_note");
        f.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        f.updatedAt = Dates.toDateTime(rs.getTimestamp("updated_at"));
        return f;
    }

    public ShiftFeedback byId(Connection c, long id) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE f.feedback_id = ?",
                FeedbackDao::map, id);
    }

    public ShiftFeedback forShiftAndUser(Connection c, long shiftId, long userId)
            throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM
              + "WHERE f.shift_id = ? AND f.rated_by = ?",
                FeedbackDao::map, shiftId, userId);
    }

    public List<ShiftFeedback> needingAttention(Connection c, int limit) throws SQLException {
        return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE f.rating <= 2 AND f.status <> 'RESOLVED' "
              + "ORDER BY f.rating, f.created_at DESC", FeedbackDao::map);
    }

    public List<ShiftFeedback> byStatus(Connection c, FeedbackStatus status, int limit)
            throws SQLException {
        if (status == null) {
            return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
                  + "ORDER BY f.created_at DESC", FeedbackDao::map);
        }
        return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE f.status = ? ORDER BY f.created_at DESC",
                FeedbackDao::map, status.name());
    }

    public List<ShiftFeedback> forCaregiver(Connection c, long caregiverId, int limit)
            throws SQLException {
        return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE a.caregiver_id = ? ORDER BY f.created_at DESC",
                FeedbackDao::map, caregiverId);
    }

    public long insert(Connection c, long shiftId, long ratedBy, int rating, String comment)
            throws SQLException {
        return Sql.insert(c,
                "INSERT INTO shift_feedback (shift_id, rated_by, rating, comment) "
              + "VALUES (?, ?, ?, ?)", shiftId, ratedBy, rating, comment);
    }

    public int update(Connection c, long feedbackId, int rating, String comment)
            throws SQLException {
        return Sql.update(c,
                "UPDATE shift_feedback SET rating = ?, comment = ?, "
              + "updated_at = SYSDATETIME() WHERE feedback_id = ? AND status = 'NEW'",
                rating, comment, feedbackId);
    }

    public int handle(Connection c, long feedbackId, FeedbackStatus to, long by, String note)
            throws SQLException {
        return Sql.update(c,
                "UPDATE shift_feedback SET status = ?, handled_by = ?, "
              + "handled_at = SYSDATETIME(), handling_note = ? "
              + "WHERE feedback_id = ? AND status <> 'RESOLVED'",
                to.name(), by, note, feedbackId);
    }

    public CaregiverRating ratingOf(Connection c, long caregiverId) throws SQLException {
        CaregiverRating r = Sql.queryOne(c,
                "SELECT caregiver_id, rating_count, avg_rating, low_count "
              + "FROM v_caregiver_rating WHERE caregiver_id = ?",
                rs -> {
                    CaregiverRating x = new CaregiverRating();
                    x.caregiverId = rs.getLong(1);
                    x.ratingCount = rs.getInt(2);
                    x.avgRating = rs.getBigDecimal(3);
                    x.lowCount = rs.getInt(4);
                    return x;
                }, caregiverId);
        if (r == null) {
            r = new CaregiverRating();
            r.caregiverId = caregiverId;
        }
        return r;
    }
}
