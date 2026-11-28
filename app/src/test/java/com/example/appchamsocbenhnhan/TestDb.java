package com.example.appchamsocbenhnhan;

import com.example.appchamsocbenhnhan.core.db.Db;
import com.example.appchamsocbenhnhan.core.db.DbConfig;
import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;

import java.sql.Connection;
import java.sql.SQLException;

public final class TestDb {

    private static final String HOST = "localhost";
    private static final int PORT = 1433;
    private static final String USER = "homecare_app";
    private static final String PASS = "HomeCare#App2026";

    private static final String DB_NAME =
            System.getProperty("homecare.testdb", "HomeCareDB_sach");

    public static final String SEED_PASSWORD = "HomeCare@123";

    private static Boolean available;

    private TestDb() {
    }

    public static void init() {

        Db.init(new DbConfig(HOST, PORT, "", DB_NAME, USER, PASS, false));
    }

    public static boolean isAvailable() {
        if (available != null) {
            return available;
        }
        init();
        try (Connection c = Db.open()) {
            available = c != null && !c.isClosed();
        } catch (SQLException | RuntimeException e) {
            System.out.println("[BO QUA] Khong ket noi duoc SQL Server: " + e.getMessage());
            available = false;
        }
        return available;
    }

    public static void resetLoginState(String username) {
        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE users SET failed_login_count = 0, locked_until = NULL, "
              + "status = 'ACTIVE' WHERE username = ?", username));
    }

    public static long userIdOf(String username) {
        return Tx.read(c -> Sql.queryLong(c,
                "SELECT user_id FROM users WHERE username = ?", username));
    }
}
