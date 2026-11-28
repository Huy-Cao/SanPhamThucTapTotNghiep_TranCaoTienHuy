package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.model.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;

final class Access {

    private Access() {
    }

    static boolean canViewPatient(Connection c, long patientId) throws SQLException {
        SessionUser u = Session.user();
        if (u.isAdmin() || u.isCoordinator()) {
            return true;
        }
        if (u.isCaregiver() && u.caregiverId != null) {
            boolean coCa = Sql.exists(c,
                    "SELECT 1 FROM shifts s "
                  + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
                  + "WHERE s.patient_id = ? AND a.caregiver_id = ?",
                    patientId, u.caregiverId);
            if (coCa) {
                return true;
            }
        }
        if (u.isFamily()) {
            return Sql.exists(c,
                    "SELECT 1 FROM patient_contacts "
                  + "WHERE user_id = ? AND patient_id = ? AND can_view_care = 1",
                    u.userId, patientId);
        }
        return false;
    }

    static void requirePatient(Connection c, long patientId) throws SQLException {
        if (!canViewPatient(c, patientId)) {
            throw khongCoPhan();
        }
    }

    static void requireShift(Connection c, long shiftId) throws SQLException {
        SessionUser u = Session.user();
        if (u.isAdmin() || u.isCoordinator()) {
            return;
        }
        Long chuCa = Sql.queryOne(c,
                "SELECT a.caregiver_id FROM shift_assignments a "
              + "WHERE a.shift_id = ? AND a.is_active = 1",
                rs -> {
                    long v = rs.getLong(1);
                    return rs.wasNull() ? null : v;
                }, shiftId);
        if (u.isCaregiver() && u.caregiverId != null
                && chuCa != null && chuCa.longValue() == u.caregiverId.longValue()) {
            return;
        }
        if (u.isFamily()) {
            Long nguoiBenh = Sql.queryOne(c,
                    "SELECT patient_id FROM shifts WHERE shift_id = ?",
                    rs -> rs.getLong(1), shiftId);
            if (nguoiBenh != null && canViewPatient(c, nguoiBenh)) {
                return;
            }
        }
        throw khongCoPhan();
    }

    private static AppException khongCoPhan() {
        return new AppException(ErrorCode.PERMISSION,
                "Bạn không có quyền xem dữ liệu này.");
    }
}
