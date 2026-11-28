package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.dao.CaregiverDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.CareRecord;
import com.example.appchamsocbenhnhan.data.model.Incident;
import com.example.appchamsocbenhnhan.data.model.LiveShiftStatus;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class FamilyService {

    private final PatientDao patientDao = new PatientDao();
    private final ShiftDao shiftDao = new ShiftDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();

    public List<Patient> myPatients() {
        Session.requireFamily();
        long uid = Session.userId();
        return Tx.read(c -> patientDao.forFamilyUser(c, uid));
    }

    public List<Shift> upcomingShifts(long patientId, int limit) {
        Session.requireFamily();
        return Tx.read(c -> {
            guardCanView(c, patientId);
            return shiftDao.upcomingForPatient(c, patientId, limit);
        });
    }

    public List<Shift> recentShifts(long patientId, int limit) {
        Session.requireFamily();
        return Tx.read(c -> {
            guardCanView(c, patientId);
            return shiftDao.forPatient(c, patientId, limit);
        });
    }

    public List<Shift> finishedShifts(long patientId, int limit) {
        Session.requireFamily();
        return Tx.read(c -> {
            guardCanView(c, patientId);
            return shiftDao.pastForPatient(c, patientId, limit);
        });
    }

    public Caregiver currentCaregiver(long patientId) {
        Session.requireFamily();
        return Tx.read(c -> {
            guardCanView(c, patientId);
            Long cgId = Sql.queryOne(c,
                    "SELECT TOP 1 a.caregiver_id FROM shifts s "
                  + "JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
                  + "WHERE s.patient_id = ? AND s.status NOT IN ('CANCELLED') "
                  + "ORDER BY ABS(DATEDIFF(MINUTE, s.start_datetime, SYSDATETIME()))",
                    rs -> rs.getLong(1), patientId);
            if (cgId == null) {
                return null;
            }
            Caregiver g = caregiverDao.byId(c, cgId);
            if (g != null) {

                g.hourlyRate = null;
            }
            return g;
        });
    }

    public static class ShiftReport {
        public Shift shift;
        public CareRecord record;
        public List<TaskRecord> tasks;
        public String handoverNote;
    }

    public ShiftReport shiftReport(long shiftId) {
        Session.requireFamily();
        return Tx.read(c -> {
            Shift s = shiftDao.byId(c, shiftId);
            if (s == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            guardCanView(c, s.patientId);

            ShiftReport r = new ShiftReport();
            r.shift = s;
            r.tasks = shiftDao.taskRecords(c, shiftId);
            r.record = shiftDao.careRecordOfShift(c, shiftId);
            if (r.record == null) {

                return r;
            }
            return r;
        });
    }

    public List<Incident> incidents(long patientId, int limit) {
        Session.requireFamily();
        return Tx.read(c -> {
            guardCanView(c, patientId);
            return new IncidentService().forPatient(patientId, limit);
        });
    }

    public LiveShiftStatus liveStatus(long patientId) {
        Session.requireFamily();
        return Tx.read(c -> {
            guardCanView(c, patientId);

            LiveShiftStatus s = new LiveShiftStatus();

            Shift active = Sql.queryOne(c,
                    "SELECT TOP (1) s.shift_id, u.full_name, s.start_datetime, "
                  + "s.end_datetime, e.check_in_at "
                  + "FROM shifts s "
                  + "JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
                  + "JOIN caregivers g ON g.caregiver_id = a.caregiver_id "
                  + "JOIN users u ON u.user_id = g.user_id "
                  + "LEFT JOIN shift_executions e ON e.shift_id = s.shift_id "
                  + "WHERE s.patient_id = ? AND s.status = 'IN_PROGRESS' "
                  + "ORDER BY s.start_datetime DESC",
                    rs -> {
                        Shift x = new Shift();
                        x.shiftId = rs.getLong(1);
                        x.caregiverName = rs.getString(2);
                        x.startAt = Dates.toDateTime(rs.getTimestamp(3));
                        x.endAt = Dates.toDateTime(rs.getTimestamp(4));
                        x.checkInAt = Dates.toDateTime(rs.getTimestamp(5));
                        return x;
                    }, patientId);

            if (active != null) {
                s.hasActiveShift = true;
                s.shiftId = active.shiftId;
                s.caregiverName = active.caregiverName;
                s.scheduledStart = active.startAt;
                s.scheduledEnd = active.endAt;
                s.checkInAt = active.checkInAt;

                s.totalTasks = (int) Sql.queryLong(c,
                        "SELECT COUNT(*) FROM shift_task_records WHERE shift_id = ?",
                        active.shiftId);
                s.doneTasks = (int) Sql.queryLong(c,
                        "SELECT COUNT(*) FROM shift_task_records "
                      + "WHERE shift_id = ? AND is_done = 1", active.shiftId);
                return s;
            }

            s.nextShiftStart = Sql.queryOne(c,
                    "SELECT TOP (1) s.start_datetime FROM shifts s "
                  + "WHERE s.patient_id = ? AND s.start_datetime > SYSDATETIME() "
                  + "AND s.status IN ('ASSIGNED','ACCEPTED') "
                  + "ORDER BY s.start_datetime",
                    rs -> Dates.toDateTime(rs.getTimestamp(1)), patientId);
            return s;
        });
    }

    private void guardCanView(Connection c, long patientId) throws SQLException {
        long uid = Session.userId();
        if (!patientDao.familyCanView(c, uid, patientId)) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Bạn không có quyền xem thông tin của người bệnh này.");
        }
    }
}
