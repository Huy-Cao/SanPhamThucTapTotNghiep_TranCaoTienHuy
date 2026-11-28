package com.example.appchamsocbenhnhan.core.db;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;

import java.sql.Connection;
import java.sql.SQLException;

public final class Tx {

    public interface Work<T> {
        T run(Connection c) throws SQLException;
    }

    public interface VoidWork {
        void run(Connection c) throws SQLException;
    }

    private Tx() {
    }

    public static <T> T read(Work<T> work) {
        try (Db.Thue t = Db.thue()) {
            return work.run(t.conn());
        } catch (SQLException e) {
            throw SqlErrors.translate(e);
        }
    }

    public static <T> T write(Work<T> work) {
        Db.Thue t = null;
        Connection c = null;
        try {
            t = Db.thue();
            c = t.conn();
            c.setAutoCommit(false);

            T result = work.run(c);
            c.commit();
            return result;
        } catch (SQLException e) {
            rollbackQuietly(c);
            throw SqlErrors.translate(e);
        } catch (AppException e) {
            rollbackQuietly(c);
            throw e;
        } catch (RuntimeException e) {
            rollbackQuietly(c);
            throw new AppException(ErrorCode.UNEXPECTED,
                    "Thao tác không hoàn tất, dữ liệu đã được giữ nguyên.", e);
        } finally {
            traLai(t);
        }
    }

    public static void writeVoid(VoidWork work) {
        write(c -> {
            work.run(c);
            return null;
        });
    }

    private static void rollbackQuietly(Connection c) {
        if (c == null) {
            return;
        }
        try {
            c.rollback();
        } catch (SQLException ignored) {

        }
    }

    private static void traLai(Db.Thue t) {
        if (t != null) {
            t.close();
        }
    }
}
