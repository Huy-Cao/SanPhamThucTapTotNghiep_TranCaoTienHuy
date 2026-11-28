package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Timesheet;
import com.example.appchamsocbenhnhan.data.model.TimesheetLine;
import com.example.appchamsocbenhnhan.domain.model.TimesheetStatus;
import com.example.appchamsocbenhnhan.domain.model.VarianceFlag;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class TimesheetDao {

    private static final String COLS =
            "t.timesheet_id, t.caregiver_id, u.full_name AS cg_name, g.caregiver_code, "
          + "t.period_start, t.period_end, t.status, t.regular_hours, t.overtime_hours, "
          + "t.total_amount, t.note, gu.full_name AS gen_name, t.generated_at, "
          + "lu.full_name AS lock_name, t.locked_at";

    private static final String FROM =
            " FROM timesheets t "
          + "JOIN caregivers g ON g.caregiver_id = t.caregiver_id "
          + "JOIN users u ON u.user_id = g.user_id "
          + "JOIN users gu ON gu.user_id = t.generated_by "
          + "LEFT JOIN users lu ON lu.user_id = t.locked_by ";

    private static Timesheet map(ResultSet rs) throws SQLException {
        Timesheet t = new Timesheet();
        t.timesheetId = rs.getLong("timesheet_id");
        t.caregiverId = rs.getLong("caregiver_id");
        t.caregiverName = rs.getString("cg_name");
        t.caregiverCode = rs.getString("caregiver_code");
        t.periodStart = Dates.toDate(rs.getDate("period_start"));
        t.periodEnd = Dates.toDate(rs.getDate("period_end"));
        t.status = TimesheetStatus.from(rs.getString("status"));
        t.regularHours = rs.getBigDecimal("regular_hours");
        t.overtimeHours = rs.getBigDecimal("overtime_hours");
        t.totalAmount = rs.getBigDecimal("total_amount");
        t.note = rs.getString("note");
        t.generatedByName = rs.getString("gen_name");
        t.generatedAt = Dates.toDateTime(rs.getTimestamp("generated_at"));
        t.lockedByName = rs.getString("lock_name");
        t.lockedAt = Dates.toDateTime(rs.getTimestamp("locked_at"));
        return t;
    }

    private static TimesheetLine mapLine(ResultSet rs) throws SQLException {
        TimesheetLine l = new TimesheetLine();
        l.lineId = rs.getLong("line_id");
        l.timesheetId = rs.getLong("timesheet_id");
        l.shiftId = rs.getLong("shift_id");
        l.workDate = Dates.toDate(rs.getDate("work_date"));
        l.patientName = rs.getString("patient_name");
        l.scheduledHours = rs.getBigDecimal("scheduled_hours");
        l.actualHours = rs.getBigDecimal("actual_hours");
        l.payableHours = rs.getBigDecimal("payable_hours");
        l.agreedRate = rs.getBigDecimal("agreed_rate");
        l.amount = rs.getBigDecimal("amount");
        l.flag = VarianceFlag.from(rs.getString("variance_flag"));
        l.reviewNote = rs.getString("review_note");
        l.active = rs.getInt("is_active") == 1;
        return l;
    }

    public Timesheet byId(Connection c, long id) throws SQLException {
        Timesheet t = Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE t.timesheet_id = ?",
                TimesheetDao::map, id);
        if (t != null) {
            t.lines = linesOf(c, id);
        }
        return t;
    }

    public List<Timesheet> forCaregiver(Connection c, long caregiverId, int limit)
            throws SQLException {
        return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE t.caregiver_id = ? ORDER BY t.period_start DESC",
                TimesheetDao::map, caregiverId);
    }

    public List<Timesheet> byPeriod(Connection c, LocalDate periodStart) throws SQLException {
        return Sql.query(c, "SELECT " + COLS + FROM
              + "WHERE t.period_start = ? ORDER BY u.full_name",
                TimesheetDao::map, Dates.toSql(periodStart));
    }

    public Timesheet find(Connection c, long caregiverId, LocalDate periodStart)
            throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM
              + "WHERE t.caregiver_id = ? AND t.period_start = ?",
                TimesheetDao::map, caregiverId, Dates.toSql(periodStart));
    }

    public List<TimesheetLine> linesOf(Connection c, long timesheetId) throws SQLException {
        return Sql.query(c,
                "SELECT l.line_id, l.timesheet_id, l.shift_id, l.work_date, "
              + "p.full_name AS patient_name, l.scheduled_hours, l.actual_hours, "
              + "l.payable_hours, l.agreed_rate, l.amount, l.variance_flag, "
              + "l.review_note, l.is_active "
              + "FROM timesheet_lines l "
              + "JOIN shifts s ON s.shift_id = l.shift_id "
              + "JOIN patients p ON p.patient_id = s.patient_id "
              + "WHERE l.timesheet_id = ? AND l.is_active = 1 "
              + "ORDER BY l.work_date, l.line_id",
                TimesheetDao::mapLine, timesheetId);
    }

    public long insert(Connection c, long caregiverId, LocalDate from, LocalDate to,
                       long generatedBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO timesheets (caregiver_id, period_start, period_end, generated_by) "
              + "VALUES (?, ?, ?, ?)",
                caregiverId, Dates.toSql(from), Dates.toSql(to), generatedBy);
    }

    public int deactivateLines(Connection c, long timesheetId) throws SQLException {
        return Sql.update(c,
                "UPDATE timesheet_lines SET is_active = 0 "
              + "WHERE timesheet_id = ? AND is_active = 1", timesheetId);
    }

    public long insertLine(Connection c, long timesheetId, long shiftId, LocalDate workDate,
                           BigDecimal scheduled, BigDecimal actual, BigDecimal payable,
                           BigDecimal rate, BigDecimal amount, VarianceFlag flag)
            throws SQLException {
        return Sql.insert(c,
                "INSERT INTO timesheet_lines (timesheet_id, shift_id, work_date, "
              + "scheduled_hours, actual_hours, payable_hours, agreed_rate, amount, "
              + "variance_flag) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                timesheetId, shiftId, Dates.toSql(workDate), scheduled, actual, payable,
                rate, amount, flag == null ? null : flag.name());
    }

    public int setTotals(Connection c, long timesheetId, BigDecimal regular,
                         BigDecimal overtime, BigDecimal amount) throws SQLException {
        return Sql.update(c,
                "UPDATE timesheets SET regular_hours = ?, overtime_hours = ?, "
              + "total_amount = ?, generated_at = SYSDATETIME() "
              + "WHERE timesheet_id = ? AND status = 'DRAFT'",
                regular, overtime, amount, timesheetId);
    }

    public int setReviewNote(Connection c, long lineId, String note) throws SQLException {
        return Sql.update(c,
                "UPDATE timesheet_lines SET review_note = ? WHERE line_id = ? AND is_active = 1",
                note, lineId);
    }

    public int lock(Connection c, long timesheetId, long lockedBy) throws SQLException {
        return Sql.update(c,
                "UPDATE timesheets SET status = 'LOCKED', locked_by = ?, "
              + "locked_at = SYSDATETIME() WHERE timesheet_id = ? AND status = 'DRAFT'",
                lockedBy, timesheetId);
    }

    public List<Object[]> payableShifts(Connection c, long caregiverId, LocalDate from,
                                        LocalDate to) throws SQLException {
        return Sql.query(c,
                "SELECT shift_id, agreed_rate, start_datetime, end_datetime, "
              + "check_in_at, check_out_at "
              + "FROM v_payable_shifts WHERE caregiver_id = ? "
              + "AND CAST(start_datetime AS DATE) BETWEEN ? AND ? "
              + "ORDER BY start_datetime",
                rs -> new Object[] {
                        rs.getLong(1), rs.getBigDecimal(2),
                        Dates.toDateTime(rs.getTimestamp(3)),
                        Dates.toDateTime(rs.getTimestamp(4)),
                        Dates.toDateTime(rs.getTimestamp(5)),
                        Dates.toDateTime(rs.getTimestamp(6))
                },
                caregiverId, Dates.toSql(from), Dates.toSql(to));
    }
}
