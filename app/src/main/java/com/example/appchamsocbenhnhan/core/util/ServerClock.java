package com.example.appchamsocbenhnhan.core.util;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class ServerClock {

    private ServerClock() {
    }

    public static LocalDateTime now(Connection c) throws SQLException {
        LocalDateTime t = Sql.queryOne(c,
                "SELECT CAST(SYSDATETIME() AS DATETIME2(0)) AS t",
                rs -> Dates.toDateTime(rs.getTimestamp("t")));
        if (t == null) {

            return LocalDateTime.now();
        }
        return t;
    }

    public static LocalDate today(Connection c) throws SQLException {
        return now(c).toLocalDate();
    }

    public static LocalDateTime now() {
        return Tx.read(ServerClock::now);
    }

    public static LocalDate today() {
        return now().toLocalDate();
    }
}
