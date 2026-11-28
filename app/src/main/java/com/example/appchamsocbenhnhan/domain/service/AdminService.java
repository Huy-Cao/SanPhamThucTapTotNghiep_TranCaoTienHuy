package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.AuthDao;
import com.example.appchamsocbenhnhan.data.model.AuditLog;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.model.UserStatus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class AdminService {

    private final AuthDao authDao = new AuthDao();
    private final AuditDao auditDao = new AuditDao();

    public static class UserRow {
        public long userId;
        public String username;
        public String email;
        public String fullName;
        public String phone;
        public UserStatus status;
        public String roles;
        public java.time.LocalDateTime lastLoginAt;
    }

    public List<UserRow> listUsers(String keyword, RoleCode role) {
        Session.requireAdmin();
        return Tx.read(c -> {
            StringBuilder sb = new StringBuilder(
                    "SELECT u.user_id, u.username, u.email, u.full_name, u.phone, u.status, "
                  + "u.last_login_at, STUFF((SELECT ',' + r.role_code FROM user_roles ur "
                  + "  JOIN roles r ON r.role_id = ur.role_id WHERE ur.user_id = u.user_id "
                  + "  FOR XML PATH('')), 1, 1, '') AS roles "
                  + "FROM users u WHERE u.deleted_at IS NULL");
            List<Object> args = new ArrayList<>();
            if (keyword != null && !keyword.trim().isEmpty()) {
                sb.append(" AND (u.full_name LIKE ? OR u.username LIKE ? OR u.email LIKE ?)");
                String like = "%" + keyword.trim() + "%";
                args.add(like);
                args.add(like);
                args.add(like);
            }
            if (role != null) {
                sb.append(" AND EXISTS (SELECT 1 FROM user_roles ur "
                        + "JOIN roles r ON r.role_id = ur.role_id "
                        + "WHERE ur.user_id = u.user_id AND r.role_code = ?)");
                args.add(role.name());
            }
            sb.append(" ORDER BY u.full_name");
            return Sql.query(c, sb.toString(), AdminService::mapUser, args.toArray());
        });
    }

    public long createUser(String fullName, String username, String email, String phone,
                           String password, Set<RoleCode> roles) {
        Session.requireAdmin();
        long actor = Session.userId();

        String name = Validate.requiredMax(fullName, 100, "họ tên");
        Validate.username(username);
        Validate.required(email, "email");
        Validate.email(email, "email");
        Validate.phone(phone, "số điện thoại");
        Validate.password(password);

        if (roles == null || roles.isEmpty()) {
            throw Validate.business("Tài khoản phải có ít nhất một vai trò.");
        }

        String user = Validate.clean(username);
        String mail = Validate.clean(email);

        return Tx.write(c -> {

            if (Sql.queryLong(c, "SELECT COUNT(*) FROM users WHERE username = ?", user) > 0) {
                throw new AppException(ErrorCode.CONFLICT, "Tên đăng nhập này đã có người dùng.");
            }
            if (Sql.queryLong(c, "SELECT COUNT(*) FROM users WHERE email = ?", mail) > 0) {
                throw new AppException(ErrorCode.CONFLICT, "Email này đã được đăng ký.");
            }

            long id = Sql.insert(c,
                    "INSERT INTO users (username, email, password_hash, full_name, phone, status) "
                  + "VALUES (?, ?, 'DB_HASHED', ?, ?, 'ACTIVE')",
                    user, mail, name, Validate.clean(phone));

            authDao.setPassword(c, id, password);

            for (RoleCode r : roles) {
                Sql.update(c,
                        "INSERT INTO user_roles (user_id, role_id) "
                      + "SELECT ?, role_id FROM roles WHERE role_code = ?", id, r.name());
            }

            auditDao.log(c, actor, AuditDao.CREATE, "USER", id,
                    "Tạo tài khoản " + user + " với vai trò " + roles);
            return id;
        });
    }

    public void setRoles(long userId, Set<RoleCode> roles) {
        Session.requireAdmin();
        long actor = Session.userId();
        if (roles == null || roles.isEmpty()) {
            throw Validate.business("Tài khoản phải có ít nhất một vai trò.");
        }

        if (userId == actor && !roles.contains(RoleCode.ADMIN)) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Không thể tự gỡ vai trò quản trị của chính mình.");
        }

        Tx.writeVoid(c -> {
            Sql.update(c, "DELETE FROM user_roles WHERE user_id = ?", userId);
            for (RoleCode r : roles) {
                Sql.update(c,
                        "INSERT INTO user_roles (user_id, role_id) "
                      + "SELECT ?, role_id FROM roles WHERE role_code = ?", userId, r.name());
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "USER", userId, "Đổi vai trò thành " + roles);
        });
    }

    public void setUserStatus(long userId, UserStatus status) {
        Session.requireAdmin();
        long actor = Session.userId();
        Validate.notNull(status, "trạng thái");

        if (userId == actor && status != UserStatus.ACTIVE) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Không thể tự khoá tài khoản của chính mình.");
        }

        Tx.writeVoid(c -> {
            if (status != UserStatus.ACTIVE) {
                long admins = Sql.queryLong(c,
                        "SELECT COUNT(*) FROM users u "
                      + "JOIN user_roles ur ON ur.user_id = u.user_id "
                      + "JOIN roles r ON r.role_id = ur.role_id "
                      + "WHERE r.role_code = 'ADMIN' AND u.status = 'ACTIVE' "
                      + "AND u.deleted_at IS NULL AND u.user_id <> ?", userId);
                boolean targetIsAdmin = Sql.queryLong(c,
                        "SELECT COUNT(*) FROM user_roles ur JOIN roles r ON r.role_id = ur.role_id "
                      + "WHERE ur.user_id = ? AND r.role_code = 'ADMIN'", userId) > 0;
                if (targetIsAdmin && admins == 0) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            "Đây là quản trị viên đang hoạt động duy nhất. "
                          + "Khoá tài khoản này sẽ khiến không ai quản trị được hệ thống.");
                }
            }
            Sql.update(c, "UPDATE users SET status = ?, updated_at = SYSDATETIME() "
                        + "WHERE user_id = ?", status.name(), userId);
            auditDao.log(c, actor, AuditDao.UPDATE, "USER", userId,
                    "Đổi trạng thái tài khoản sang " + status.name());
        });
    }

    public void resetPassword(long userId, String newPassword) {
        Session.requireAdmin();
        long actor = Session.userId();
        Validate.password(newPassword);

        Tx.writeVoid(c -> {
            authDao.setPassword(c, userId, newPassword);
            auditDao.log(c, actor, AuditDao.UPDATE, "USER", userId,
                    "Quản trị viên đặt lại mật khẩu");
        });
    }

    public List<AuditLog> auditLog(String action, String keyword, int limit) {
        Session.requireAdmin();
        return Tx.read(c -> auditDao.recent(c, action, keyword, limit));
    }

    private static UserRow mapUser(ResultSet rs) throws SQLException {
        UserRow u = new UserRow();
        u.userId = rs.getLong("user_id");
        u.username = rs.getString("username");
        u.email = rs.getString("email");
        u.fullName = rs.getString("full_name");
        u.phone = rs.getString("phone");
        u.status = UserStatus.from(rs.getString("status"));
        u.roles = rs.getString("roles");
        u.lastLoginAt = Dates.toDateTime(rs.getTimestamp("last_login_at"));
        return u;
    }
}
