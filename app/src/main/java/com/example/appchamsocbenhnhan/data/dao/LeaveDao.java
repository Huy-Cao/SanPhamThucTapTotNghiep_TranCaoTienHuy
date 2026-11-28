package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.LeaveRequest;
import com.example.appchamsocbenhnhan.domain.model.LeaveStatus;
import com.example.appchamsocbenhnhan.domain.model.LeaveType;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class LeaveDao {

    private static final String COLS =
            "l.leave_id, l.caregiver_id, u.full_name AS cg_name, g.caregiver_code, "
          + "l.from_date, l.to_date, l.leave_type, l.reason, l.status, l.requested_at, "
          + "d.full_name AS decider_name, l.decided_at, l.decision_note";

    private static final String FROM =
            " FROM leave_requests l "
          + "JOIN caregivers g ON g.caregiver_id = l.caregiver_id "
          + "JOIN users u ON u.user_id = g.user_id "
          + "LEFT JOIN users d ON d.user_id = l.decided_by ";

    private static LeaveRequest map(ResultSet rs) throws SQLException {
        LeaveRequest l = new LeaveRequest();
        l.leaveId = rs.getLong("leave_id");
        l.caregiverId = rs.getLong("caregiver_id");
        l.caregiverName = rs.getString("cg_name");
        l.caregiverCode = rs.getString("caregiver_code");
        l.fromDate = Dates.toDate(rs.getDate("from_date"));
        l.toDate = Dates.toDate(rs.getDate("to_date"));
        l.type = LeaveType.from(rs.getString("leave_type"));
        l.reason = rs.getString("reason");
        l.status = LeaveStatus.from(rs.getString("status"));
        l.requestedAt = Dates.toDateTime(rs.getTimestamp("requested_at"));
        l.decidedByName = rs.getString("decider_name");
        l.decidedAt = Dates.toDateTime(rs.getTimestamp("decided_at"));
        l.decisionNote = rs.getString("decision_note");
        return l;
    }

    public LeaveRequest byId(Connection c, long leaveId) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE l.leave_id = ?",
                LeaveDao::map, leaveId);
    }

    public List<LeaveRequest> forCaregiver(Connection c, long caregiverId, int limit)
            throws SQLException {
        return Sql.query(c,
                "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE l.caregiver_id = ? ORDER BY l.requested_at DESC",
                LeaveDao::map, caregiverId);
    }

    public List<LeaveRequest> pending(Connection c, int limit) throws SQLException {
        return Sql.query(c,
                "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE l.status = 'PENDING' ORDER BY l.from_date",
                LeaveDao::map);
    }

    public List<LeaveRequest> byStatus(Connection c, LeaveStatus status, int limit)
            throws SQLException {
        if (status == null) {
            return Sql.query(c,
                    "SELECT TOP (" + limit + ") " + COLS + FROM
                  + "ORDER BY l.requested_at DESC", LeaveDao::map);
        }
        return Sql.query(c,
                "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE l.status = ? ORDER BY l.from_date", LeaveDao::map, status.name());
    }

    public List<LeaveRequest> overlapping(Connection c, long caregiverId, LocalDate from,
                                          LocalDate to, long excludeLeaveId)
            throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM
              + "WHERE l.caregiver_id = ? AND l.status IN ('PENDING','APPROVED') "
              + "AND l.leave_id <> ? AND l.from_date <= ? AND l.to_date >= ? "
              + "ORDER BY l.from_date",
                LeaveDao::map, caregiverId, excludeLeaveId, Dates.toSql(to), Dates.toSql(from));
    }

    public LeaveRequest approvedCovering(Connection c, long caregiverId, LocalDate from,
                                         LocalDate to) throws SQLException {
        return Sql.queryOne(c,
                "SELECT TOP (1) " + COLS + FROM
              + "WHERE l.caregiver_id = ? AND l.status = 'APPROVED' "
              + "AND l.from_date <= ? AND l.to_date >= ? ORDER BY l.from_date",
                LeaveDao::map, caregiverId, Dates.toSql(to), Dates.toSql(from));
    }

    public Map<Long, LeaveRequest> approvedCoveringAll(Connection c, LocalDate from,
                                                       LocalDate to) throws SQLException {
        Map<Long, LeaveRequest> out = new HashMap<>();
        Sql.query(c,
                "SELECT " + COLS + FROM
              + "WHERE l.status = 'APPROVED' AND l.from_date <= ? AND l.to_date >= ? "
              + "ORDER BY l.from_date",
                rs -> {
                    LeaveRequest r = map(rs);

                    if (!out.containsKey(r.caregiverId)) {
                        out.put(r.caregiverId, r);
                    }
                    return null;
                }, Dates.toSql(to), Dates.toSql(from));
        return out;
    }

    public long insert(Connection c, long caregiverId, LocalDate from, LocalDate to,
                       LeaveType type, String reason, long requestedBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO leave_requests (caregiver_id, from_date, to_date, leave_type, "
              + "reason, requested_by) VALUES (?, ?, ?, ?, ?, ?)",
                caregiverId, Dates.toSql(from), Dates.toSql(to), type.name(), reason, requestedBy);
    }

    public int decide(Connection c, long leaveId, LeaveStatus to, long decidedBy, String note)
            throws SQLException {
        return Sql.update(c,
                "UPDATE leave_requests SET status = ?, decided_by = ?, "
              + "decided_at = SYSDATETIME(), decision_note = ? "
              + "WHERE leave_id = ? AND status = 'PENDING'",
                to.name(), decidedBy, note, leaveId);
    }

    public int cancel(Connection c, long leaveId, long byUser, String note) throws SQLException {
        return Sql.update(c,
                "UPDATE leave_requests SET status = 'CANCELLED', decided_by = ?, "
              + "decided_at = SYSDATETIME(), decision_note = ? "
              + "WHERE leave_id = ? AND status IN ('PENDING','APPROVED')",
                byUser, note, leaveId);
    }

    public int countPending(Connection c) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM leave_requests WHERE status = 'PENDING'");
    }
}
