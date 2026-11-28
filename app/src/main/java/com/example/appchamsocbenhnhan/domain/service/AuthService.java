package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuthDao;
import com.example.appchamsocbenhnhan.data.model.SessionUser;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;

public class AuthService {

    private final AuthDao dao = new AuthDao();

    public SessionUser login(String usernameOrEmail, String password) {
        String user = Validate.required(usernameOrEmail, "tên đăng nhập");
        if (password == null || password.isEmpty()) {
            throw Validate.error("Vui lòng nhập mật khẩu.");
        }

        SessionUser u = dao.login(user, password);
        if (u == null) {
            throw Validate.error("Tên đăng nhập hoặc mật khẩu không đúng.");
        }
        if (u.roles().isEmpty()) {
            throw Validate.business("Tài khoản chưa được gán vai trò. "
                    + "Liên hệ quản trị viên để được cấp quyền.");
        }
        Session.set(u);
        return u;
    }

    public void logout() {
        Session.clear();
    }

    public void changeMyPassword(String oldPassword, String newPassword, String confirm) {
        long uid = Session.userId();

        if (oldPassword == null || oldPassword.isEmpty()) {
            throw Validate.error("Vui lòng nhập mật khẩu hiện tại.");
        }
        Validate.password(newPassword);
        if (!newPassword.equals(confirm)) {
            throw Validate.error("Hai lần nhập mật khẩu mới không khớp nhau.");
        }
        dao.changePassword(uid, oldPassword, newPassword);

    }

    public RoleCode landingRole() {
        return Session.user().primaryRole();
    }
}
