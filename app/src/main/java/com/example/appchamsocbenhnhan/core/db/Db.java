package com.example.appchamsocbenhnhan.core.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

public final class Db {

    private static final String DRIVER = "net.sourceforge.jtds.jdbc.Driver";

    private static final int LOGIN_TIMEOUT_SECONDS = 8;

    static final int QUERY_TIMEOUT_SECONDS = 20;

    private static volatile DbConfig config;
    private static volatile boolean driverLoaded;

    private Db() {
    }

    public static void init(DbConfig cfg) {
        config = cfg;
    }

    public static DbConfig config() {
        DbConfig c = config;
        if (c == null) {
            throw new IllegalStateException(
                    "Chưa gọi Db.init(). Phải nạp cấu hình trong Application.onCreate().");
        }
        return c;
    }

    private static final long MAX_IDLE_MS = 30_000;

    private static final ThreadLocal<Giu> DANG_GIU = new ThreadLocal<>();

    private static final class Giu {
        Connection conn;
        long lanCuoi;
        boolean dangDung;
    }

    public static final class Thue implements AutoCloseable {
        private final Connection conn;
        private final boolean dungChung;

        private Thue(Connection conn, boolean dungChung) {
            this.conn = conn;
            this.dungChung = dungChung;
        }

        public Connection conn() {
            return conn;
        }

        @Override
        public void close() {
            tra(this);
        }
    }

    public static Thue thue() throws SQLException {
        Giu g = DANG_GIU.get();
        if (g != null && !g.dangDung) {
            if (System.currentTimeMillis() - g.lanCuoi <= MAX_IDLE_MS && conSong(g.conn)) {
                g.dangDung = true;
                return new Thue(g.conn, true);
            }
            dongLang(g.conn);
            DANG_GIU.remove();
            g = null;
        }
        Connection c = open();
        if (g == null) {
            Giu moi = new Giu();
            moi.conn = c;
            moi.dangDung = true;
            DANG_GIU.set(moi);
            return new Thue(c, true);
        }

        return new Thue(c, false);
    }

    private static void tra(Thue t) {
        if (!t.dungChung) {
            dongLang(t.conn);
            return;
        }
        Giu g = DANG_GIU.get();
        boolean dungDuoc = true;
        try {

            if (!t.conn.getAutoCommit()) {
                t.conn.setAutoCommit(true);
            }
            t.conn.clearWarnings();
        } catch (SQLException e) {
            dungDuoc = false;
        }
        if (!dungDuoc) {
            dongLang(t.conn);
            if (g != null && g.conn == t.conn) {
                DANG_GIU.remove();
            }
            return;
        }
        if (g == null || g.conn != t.conn) {
            dongLang(t.conn);
            return;
        }
        g.dangDung = false;
        g.lanCuoi = System.currentTimeMillis();
    }

    private static boolean conSong(Connection c) {
        try {
            if (c.isClosed()) {
                return false;
            }
            try (Statement st = c.createStatement()) {
                st.setQueryTimeout(2);
                st.execute("SELECT 1");
            }
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private static void dongLang(Connection c) {
        try {
            c.close();
        } catch (SQLException ignored) {

        }
    }

    public static void thaKetNoiDangGiu() {
        Giu g = DANG_GIU.get();
        if (g == null || g.dangDung) {
            return;
        }
        dongLang(g.conn);
        DANG_GIU.remove();
    }

    public static Connection open() throws SQLException {
        ensureDriver();
        DbConfig c = config();

        Properties props = new Properties();
        props.setProperty("user", c.user);
        props.setProperty("password", c.password);

        props.setProperty("charset", "UTF-8");
        props.setProperty("sendStringParametersAsUnicode", "true");
        props.setProperty("loginTimeout", String.valueOf(LOGIN_TIMEOUT_SECONDS));
        props.setProperty("socketTimeout", String.valueOf(LOGIN_TIMEOUT_SECONDS * 4));
        if (c.instance != null && !c.instance.isEmpty()) {
            props.setProperty("instance", c.instance);
        }
        if (c.useSsl) {
            props.setProperty("ssl", "require");
        }

        DriverManager.setLoginTimeout(LOGIN_TIMEOUT_SECONDS);
        Connection conn = DriverManager.getConnection(c.jdbcUrl(), props);
        conn.setAutoCommit(true);
        return conn;
    }

    private static void ensureDriver() throws SQLException {
        if (driverLoaded) {
            return;
        }
        synchronized (Db.class) {
            if (driverLoaded) {
                return;
            }
            try {
                Class.forName(DRIVER);
                driverLoaded = true;
            } catch (ClassNotFoundException e) {
                throw new SQLException("Không nạp được trình điều khiển jTDS", e);
            }
        }
    }
}
