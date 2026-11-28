package com.example.appchamsocbenhnhan.core.session;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.data.model.SessionUser;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;

public final class Session {

    private static volatile SessionUser current;

    private static final ThreadLocal<SessionUser> perRequest = new ThreadLocal<>();

    private Session() {
    }

    public static void beginRequest(SessionUser u) {
        perRequest.set(u);
    }

    public static void endRequest() {
        perRequest.remove();
    }

    public static void set(SessionUser user) {
        current = user;
    }

    public static void clear() {
        current = null;
    }

    public static boolean isLoggedIn() {
        return userOrNull() != null;
    }

    public static SessionUser userOrNull() {
        SessionUser perThread = perRequest.get();
        return perThread != null ? perThread : current;
    }

    public static SessionUser user() {
        SessionUser u = userOrNull();
        if (u == null) {
            throw new AppException(ErrorCode.AUTH,
                    "Phiên đăng nhập đã kết thúc. Vui lòng đăng nhập lại.");
        }
        return u;
    }

    public static long userId() {
        return user().userId;
    }

    public static long caregiverId() {
        SessionUser u = user();
        if (u.caregiverId == null) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Tài khoản này không phải hồ sơ người chăm sóc.");
        }
        return u.caregiverId;
    }

    public static void requireRole(RoleCode... allowed) {
        SessionUser u = user();
        for (RoleCode r : allowed) {
            if (u.hasRole(r)) {
                return;
            }
        }
        throw new AppException(ErrorCode.PERMISSION,
                "Bạn không có quyền thực hiện thao tác này.");
    }

    public static void requireAdmin() {
        requireRole(RoleCode.ADMIN);
    }

    public static void requireCoordinator() {
        requireRole(RoleCode.COORDINATOR, RoleCode.ADMIN);
    }

    public static void requireCaregiver() {
        requireRole(RoleCode.CAREGIVER);
    }

    public static void requireFamily() {
        requireRole(RoleCode.FAMILY);
    }
}
