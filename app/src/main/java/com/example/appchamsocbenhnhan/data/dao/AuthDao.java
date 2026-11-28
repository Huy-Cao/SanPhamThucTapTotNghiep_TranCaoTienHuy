package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.data.model.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;

public class AuthDao {

    public SessionUser login(String usernameOrEmail, String password) {
        return Tx.read(c -> Sql.call(c,
                "{call sp_login(?, ?)}",
                rs -> {
                    SessionUser u = new SessionUser();
                    u.userId = rs.getLong("user_id");
                    u.username = rs.getString("username");
                    u.email = rs.getString("email");
                    u.fullName = rs.getString("full_name");
                    u.phone = rs.getString("phone");
                    u.avatarUrl = rs.getString("avatar_url");
                    long cg = rs.getLong("caregiver_id");
                    u.caregiverId = rs.wasNull() ? null : cg;
                    u.addRolesFromCsv(rs.getString("roles"));
                    return u;
                },
                usernameOrEmail, password));
    }

    public void changePassword(long userId, String oldPassword, String newPassword) {
        Tx.writeVoid(c -> Sql.callVoid(c,
                "{call sp_change_password(?, ?, ?)}",
                userId, oldPassword, newPassword));
    }

    public void setPassword(Connection c, long userId, String password) throws SQLException {
        Sql.callVoid(c, "{call sp_set_password(?, ?)}", userId, password);
    }
}
