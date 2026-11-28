package com.example.appchamsocbenhnhan.core.db;

import com.example.appchamsocbenhnhan.core.util.Dates;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class Sql {

    private Sql() {
    }

    public static <T> List<T> query(Connection c, String sql, RowMapper<T> mapper, Object... args)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            ps.setQueryTimeout(Db.QUERY_TIMEOUT_SECONDS);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
                return out;
            }
        }
    }

    public static <T> T queryOne(Connection c, String sql, RowMapper<T> mapper, Object... args)
            throws SQLException {
        List<T> list = query(c, sql, mapper, args);
        return list.isEmpty() ? null : list.get(0);
    }

    public static long queryLong(Connection c, String sql, Object... args) throws SQLException {
        Long v = queryOne(c, sql, rs -> rs.getLong(1), args);
        return v == null ? 0L : v;
    }

    public static boolean exists(Connection c, String sql, Object... args) throws SQLException {
        return queryOne(c, sql, rs -> Boolean.TRUE, args) != null;
    }

    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            ps.setQueryTimeout(Db.QUERY_TIMEOUT_SECONDS);
            return ps.executeUpdate();
        }
    }

    public static long insert(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, args);
            ps.setQueryTimeout(Db.QUERY_TIMEOUT_SECONDS);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            return 0L;
        }
    }

    public static <T> T call(Connection c, String sql, RowMapper<T> mapper, Object... args)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            ps.setQueryTimeout(Db.QUERY_TIMEOUT_SECONDS);
            boolean hasResult = ps.execute();
            while (!hasResult && ps.getUpdateCount() != -1) {
                hasResult = ps.getMoreResults();
            }
            if (hasResult) {
                try (ResultSet rs = ps.getResultSet()) {
                    if (rs.next()) {
                        return mapper.map(rs);
                    }
                }
            }
            return null;
        }
    }

    public static void callVoid(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            ps.setQueryTimeout(Db.QUERY_TIMEOUT_SECONDS);
            ps.execute();
        }
    }

    private static void bind(PreparedStatement ps, Object[] args) throws SQLException {
        if (args == null) {
            return;
        }
        for (int i = 0; i < args.length; i++) {
            Object a = args[i];
            int idx = i + 1;
            if (a == null) {
                ps.setNull(idx, Types.NULL);
            } else if (a instanceof LocalDateTime) {

                ps.setString(idx, Dates.toSql((LocalDateTime) a));
            } else if (a instanceof LocalDate) {
                ps.setString(idx, Dates.toSql((LocalDate) a));
            } else if (a instanceof Boolean) {

                ps.setInt(idx, ((Boolean) a) ? 1 : 0);
            } else if (a instanceof Enum) {
                ps.setString(idx, ((Enum<?>) a).name());
            } else {
                ps.setObject(idx, a);
            }
        }
    }
}
