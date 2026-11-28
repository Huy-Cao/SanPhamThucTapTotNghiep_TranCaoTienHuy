package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Availability;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AvailabilityDao {

    private static final String COLS =
            "availability_id, caregiver_id, day_of_week, "
          + "CONVERT(VARCHAR(8), start_time, 108) AS st, "
          + "CONVERT(VARCHAR(8), end_time, 108) AS et, "
          + "effective_from, effective_to, note";

    private static Availability map(ResultSet rs) throws SQLException {
        Availability a = new Availability();
        a.availabilityId = rs.getLong("availability_id");
        a.caregiverId = rs.getLong("caregiver_id");
        a.dayOfWeek = rs.getInt("day_of_week");
        a.startTime = Dates.toTime(rs.getString("st"));
        a.endTime = Dates.toTime(rs.getString("et"));
        a.effectiveFrom = Dates.toDate(rs.getDate("effective_from"));
        a.effectiveTo = Dates.toDate(rs.getDate("effective_to"));
        a.note = rs.getString("note");
        return a;
    }

    public List<Availability> openWindows(Connection c, long caregiverId) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + " FROM caregiver_availability "
              + "WHERE caregiver_id = ? AND effective_to IS NULL "
              + "ORDER BY day_of_week, start_time",
                AvailabilityDao::map, caregiverId);
    }

    public List<Availability> history(Connection c, long caregiverId) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + " FROM caregiver_availability "
              + "WHERE caregiver_id = ? ORDER BY availability_id DESC",
                AvailabilityDao::map, caregiverId);
    }

    public Availability byId(Connection c, long availabilityId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT " + COLS + " FROM caregiver_availability WHERE availability_id = ?",
                AvailabilityDao::map, availabilityId);
    }

    public List<Availability> openOnWeekday(Connection c, long caregiverId, int dayOfWeek,
                                            long excludeId) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + " FROM caregiver_availability "
              + "WHERE caregiver_id = ? AND day_of_week = ? AND effective_to IS NULL "
              + "AND availability_id <> ?",
                AvailabilityDao::map, caregiverId, dayOfWeek, excludeId);
    }

    public long insert(Connection c, long caregiverId, int dayOfWeek, LocalTime start,
                       LocalTime end, LocalDate from, String note, long createdBy)
            throws SQLException {
        return Sql.insert(c,
                "INSERT INTO caregiver_availability (caregiver_id, day_of_week, start_time, "
              + "end_time, effective_from, note, created_by) "
              + "VALUES (?, ?, CAST(? AS TIME(0)), CAST(? AS TIME(0)), ?, ?, ?)",
                caregiverId, dayOfWeek, Dates.toSqlTime(start), Dates.toSqlTime(end),
                Dates.toSql(from), note, createdBy);
    }

    public int close(Connection c, long availabilityId, LocalDate effectiveTo, long closedBy)
            throws SQLException {
        return Sql.update(c,
                "UPDATE caregiver_availability SET effective_to = ?, closed_by = ?, "
              + "closed_at = SYSDATETIME() WHERE availability_id = ? AND effective_to IS NULL",
                Dates.toSql(effectiveTo), closedBy, availabilityId);
    }

    public boolean covers(Connection c, long caregiverId, LocalDate day,
                          LocalTime from, LocalTime to) throws SQLException {
        return Sql.exists(c,
                "SELECT 1 FROM caregiver_availability "
              + "WHERE caregiver_id = ? AND day_of_week = ? "
              + "AND effective_from <= ? AND (effective_to IS NULL OR effective_to >= ?) "
              + "AND start_time <= CAST(? AS TIME(0)) AND end_time >= CAST(? AS TIME(0))",
                caregiverId, day.getDayOfWeek().getValue(),
                Dates.toSql(day), Dates.toSql(day),
                Dates.toSqlTime(from), Dates.toSqlTime(to));
    }

    public Set<Long> withAnyWindow(Connection c) throws SQLException {
        Set<Long> out = new HashSet<>();
        Sql.query(c,
                "SELECT DISTINCT caregiver_id FROM caregiver_availability "
              + "WHERE effective_to IS NULL",
                rs -> {
                    out.add(rs.getLong(1));
                    return null;
                });
        return out;
    }

    public Set<Long> coveringAll(Connection c, LocalDate day, LocalTime from, LocalTime to)
            throws SQLException {
        Set<Long> out = new HashSet<>();
        Sql.query(c,
                "SELECT DISTINCT caregiver_id FROM caregiver_availability "
              + "WHERE day_of_week = ? "
              + "AND effective_from <= ? AND (effective_to IS NULL OR effective_to >= ?) "
              + "AND start_time <= CAST(? AS TIME(0)) AND end_time >= CAST(? AS TIME(0))",
                rs -> {
                    out.add(rs.getLong(1));
                    return null;
                },
                day.getDayOfWeek().getValue(), Dates.toSql(day), Dates.toSql(day),
                Dates.toSqlTime(from), Dates.toSqlTime(to));
        return out;
    }

    public boolean hasAnyWindow(Connection c, long caregiverId) throws SQLException {
        return Sql.exists(c,
                "SELECT 1 FROM caregiver_availability "
              + "WHERE caregiver_id = ? AND effective_to IS NULL", caregiverId);
    }
}
