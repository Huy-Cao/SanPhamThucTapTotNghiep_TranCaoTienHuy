package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.GeoPoint;
import com.example.appchamsocbenhnhan.data.model.CareRecord;
import com.example.appchamsocbenhnhan.data.model.Handover;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.model.CaptureMode;
import com.example.appchamsocbenhnhan.domain.model.LocationStatus;
import com.example.appchamsocbenhnhan.domain.model.AssignmentStatus;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ShiftDao {

    private static final String COLS =
            "s.shift_id, s.care_plan_id, s.patient_id, p.full_name AS patient_name, "
          + "p.address_line AS patient_address, st.service_name, "
          + "s.start_datetime, s.end_datetime, s.status, s.cancel_reason, s.note, "
          + "a.assignment_id, a.caregiver_id, cu.full_name AS caregiver_name, "
          + "a.status AS assignment_status, a.agreed_rate, "
          + "e.check_in_at, e.check_out_at";

    private static final String FROM =
            " FROM shifts s "
          + " JOIN patients p ON p.patient_id = s.patient_id "
          + " JOIN care_plans cp ON cp.care_plan_id = s.care_plan_id "
          + " JOIN service_requests sr ON sr.request_id = cp.request_id "
          + " JOIN service_types st ON st.service_type_id = sr.service_type_id "
          + " LEFT JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
          + " LEFT JOIN caregivers cg ON cg.caregiver_id = a.caregiver_id "
          + " LEFT JOIN users cu ON cu.user_id = cg.user_id "
          + " LEFT JOIN shift_executions e ON e.shift_id = s.shift_id ";

    public Shift byId(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE s.shift_id = ?",
                ShiftDao::map, shiftId);
    }

    public List<Shift> forCaregiver(Connection c, long caregiverId,
                                    LocalDate from, LocalDate to) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "AND s.start_datetime >= ? AND s.start_datetime <= ? "
              + "ORDER BY s.start_datetime",
                ShiftDao::map, caregiverId, Dates.startOfDay(from), Dates.endOfDay(to));
    }

    public List<Shift> forCaregiverByStatus(Connection c, long caregiverId,
                                            List<ShiftStatus> statuses, int limit)
            throws SQLException {
        if (statuses == null || statuses.isEmpty()) {
            return new ArrayList<>();
        }
        StringBuilder in = new StringBuilder();
        List<Object> args = new ArrayList<>();
        args.add(limit);
        args.add(caregiverId);
        for (ShiftStatus s : statuses) {
            in.append(in.length() == 0 ? "?" : ", ?");
            args.add(s.name());
        }
        return Sql.query(c,
                "SELECT TOP (?) " + COLS + FROM
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "AND s.status IN (" + in + ") ORDER BY s.start_datetime DESC",
                ShiftDao::map, args.toArray());
    }

    public List<Shift> forPatient(Connection c, long patientId, int limit) throws SQLException {
        return Sql.query(c,
                "SELECT TOP (?) " + COLS + FROM
              + "WHERE s.patient_id = ? ORDER BY s.start_datetime DESC",
                ShiftDao::map, limit, patientId);
    }

    public List<Shift> pastForPatient(Connection c, long patientId, int limit)
            throws SQLException {
        return Sql.query(c,
                "SELECT TOP (?) " + COLS + FROM
              + "WHERE s.patient_id = ? AND s.start_datetime <= SYSDATETIME() "
              + "ORDER BY s.start_datetime DESC",
                ShiftDao::map, limit, patientId);
    }

    public List<Shift> byDay(Connection c, LocalDate day, boolean onlyUnassigned, int limit)
            throws SQLException {
        return byDay(c, day, onlyUnassigned, null, limit);
    }

    public List<Shift> byDay(Connection c, LocalDate day, boolean onlyUnassigned,
                             ShiftStatus chiTrangThai, int limit) throws SQLException {
        StringBuilder sb = new StringBuilder("SELECT TOP (?) " + COLS + FROM
              + "WHERE s.start_datetime >= ? AND s.start_datetime <= ? ");
        List<Object> args = new ArrayList<>();
        args.add(limit);
        args.add(Dates.startOfDay(day));
        args.add(Dates.endOfDay(day));
        if (onlyUnassigned) {
            sb.append("AND a.assignment_id IS NULL ");
        }
        if (chiTrangThai != null) {
            sb.append("AND s.status = ? ");
            args.add(chiTrangThai.name());
        } else {
            sb.append("AND s.status <> 'CANCELLED' ");
        }
        sb.append("ORDER BY s.start_datetime");
        return Sql.query(c, sb.toString(), ShiftDao::map, args.toArray());
    }

    public List<Shift> upcomingForPatient(Connection c, long patientId, int limit)
            throws SQLException {
        return Sql.query(c,
                "SELECT TOP (?) " + COLS + FROM
              + "WHERE s.patient_id = ? AND s.start_datetime >= SYSDATETIME() "
              + "AND s.status NOT IN ('CANCELLED') ORDER BY s.start_datetime",
                ShiftDao::map, limit, patientId);
    }

    public long insert(Connection c, long carePlanId, long patientId,
                       LocalDateTime start, LocalDateTime end, String note, long createdBy)
            throws SQLException {
        return Sql.insert(c,
                "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, end_datetime, "
              + "status, note, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?, ?)",
                carePlanId, patientId, start, end, note, createdBy);
    }

    public void updateStatus(Connection c, long shiftId, ShiftStatus status) throws SQLException {
        Sql.update(c,
                "UPDATE shifts SET status = ?, updated_at = SYSDATETIME() WHERE shift_id = ?",
                status.name(), shiftId);
    }

    public void cancel(Connection c, long shiftId, String reason) throws SQLException {
        Sql.update(c,
                "UPDATE shifts SET status = 'CANCELLED', cancel_reason = ?, "
              + "updated_at = SYSDATETIME() WHERE shift_id = ?", reason, shiftId);
    }

    public void reschedule(Connection c, long shiftId, LocalDateTime start, LocalDateTime end)
            throws SQLException {
        Sql.update(c,
                "UPDATE shifts SET start_datetime = ?, end_datetime = ?, "
              + "updated_at = SYSDATETIME() WHERE shift_id = ?", start, end, shiftId);
        Sql.update(c,
                "UPDATE shift_assignments SET start_datetime = ?, end_datetime = ? "
              + "WHERE shift_id = ? AND is_active = 1", start, end, shiftId);
    }

    public Shift findPatientOverlap(Connection c, long patientId, LocalDateTime start,
                                    LocalDateTime end, Long excludeShiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT TOP 1 " + COLS + FROM
              + "WHERE s.patient_id = ? AND s.status <> 'CANCELLED' "
              + "AND s.start_datetime < ? AND ? < s.end_datetime "
              + "AND (? IS NULL OR s.shift_id <> ?) "

              + "ORDER BY s.start_datetime",
                ShiftDao::map, patientId, end, start, excludeShiftId, excludeShiftId);
    }

    public Shift findCaregiverConflict(Connection c, long caregiverId, LocalDateTime start,
                                       LocalDateTime end, Long excludeShiftId)
            throws SQLException {
        return Sql.queryOne(c,
                "SELECT TOP 1 " + COLS + FROM
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "AND a.status IN ('PENDING', 'ACCEPTED') "
              + "AND a.start_datetime < ? AND ? < a.end_datetime "
              + "AND (? IS NULL OR s.shift_id <> ?) "

              + "ORDER BY a.start_datetime",
                ShiftDao::map, caregiverId, end, start, excludeShiftId, excludeShiftId);
    }

    public static final class CaTrung {
        public long shiftId;
        public LocalDateTime startAt;
        public LocalDateTime endAt;
        public String patientName;
    }

    public Map<Long, CaTrung> conflictsForAll(Connection c, LocalDateTime start,
                                              LocalDateTime end, Long excludeShiftId)
            throws SQLException {

        Map<Long, Long> caTheoNguoi = new LinkedHashMap<>();
        Sql.query(c,
                "SELECT t.cg_id, t.sid FROM ("
              + "  SELECT a.caregiver_id AS cg_id, a.shift_id AS sid, "
              + "         ROW_NUMBER() OVER (PARTITION BY a.caregiver_id "
              + "                            ORDER BY a.start_datetime) AS rn "
              + "    FROM shift_assignments a "
              + "   WHERE a.is_active = 1 AND a.status IN ('PENDING', 'ACCEPTED') "
              + "     AND a.start_datetime < ? AND ? < a.end_datetime "
              + "     AND (? IS NULL OR a.shift_id <> ?)"
              + ") t WHERE t.rn = 1",
                rs -> {
                    caTheoNguoi.put(rs.getLong("cg_id"), rs.getLong("sid"));
                    return null;
                }, end, start, excludeShiftId, excludeShiftId);

        Map<Long, CaTrung> out = new HashMap<>();
        if (caTheoNguoi.isEmpty()) {
            return out;
        }

        Set<Long> dsCa = new LinkedHashSet<>(caTheoNguoi.values());
        StringBuilder cho = new StringBuilder();
        for (int i = 0; i < dsCa.size(); i++) {
            cho.append(i == 0 ? "?" : ",?");
        }
        Map<Long, CaTrung> theoCa = new HashMap<>();
        Sql.query(c,
                "SELECT s.shift_id, s.start_datetime, s.end_datetime, "
              + "       p.full_name AS patient_name "
              + "  FROM shifts s "
              + "  JOIN patients p ON p.patient_id = s.patient_id "
              + " WHERE s.shift_id IN (" + cho + ")",
                rs -> {
                    CaTrung t = new CaTrung();
                    t.shiftId = rs.getLong("shift_id");
                    t.startAt = Dates.toDateTime(rs.getTimestamp("start_datetime"));
                    t.endAt = Dates.toDateTime(rs.getTimestamp("end_datetime"));
                    t.patientName = rs.getString("patient_name");
                    theoCa.put(t.shiftId, t);
                    return null;
                }, dsCa.toArray());

        for (Map.Entry<Long, Long> e : caTheoNguoi.entrySet()) {
            CaTrung t = theoCa.get(e.getValue());
            if (t != null) {
                out.put(e.getKey(), t);
            }
        }
        return out;
    }

    public Map<Long, Double> assignedHoursOnDayAll(Connection c, LocalDate day)
            throws SQLException {
        Map<Long, Double> out = new HashMap<>();
        Sql.query(c,
                "SELECT a.caregiver_id, "
              + "       SUM(DATEDIFF(MINUTE, a.start_datetime, a.end_datetime)) / 60.0 "
              + "  FROM shift_assignments a "
              + " WHERE a.is_active = 1 AND a.status IN ('PENDING', 'ACCEPTED') "
              + "   AND a.start_datetime >= ? AND a.start_datetime <= ? "
              + " GROUP BY a.caregiver_id",
                rs -> {
                    out.put(rs.getLong(1), rs.getDouble(2));
                    return null;
                }, Dates.startOfDay(day), Dates.endOfDay(day));
        return out;
    }

    public Map<Long, Double> shortestRestGapHoursAll(Connection c, LocalDateTime start,
                                                     LocalDateTime end) throws SQLException {
        Map<Long, Double> out = new HashMap<>();
        Sql.query(c,
                "SELECT caregiver_id, MIN(gap) FROM ("
              + "  SELECT a.caregiver_id, DATEDIFF(MINUTE, a.end_datetime, ?) / 60.0 AS gap "
              + "    FROM shift_assignments a "
              + "   WHERE a.is_active = 1 AND a.status IN ('PENDING','ACCEPTED') "
              + "     AND a.end_datetime <= ? "
              + "  UNION ALL "
              + "  SELECT a.caregiver_id, DATEDIFF(MINUTE, ?, a.start_datetime) / 60.0 AS gap "
              + "    FROM shift_assignments a "
              + "   WHERE a.is_active = 1 AND a.status IN ('PENDING','ACCEPTED') "
              + "     AND a.start_datetime >= ? "
              + ") t GROUP BY caregiver_id",
                rs -> {
                    out.put(rs.getLong(1), rs.getDouble(2));
                    return null;
                }, start, start, end, end);
        return out;
    }

    public double assignedHoursOnDay(Connection c, long caregiverId, LocalDate day)
            throws SQLException {
        Double v = Sql.queryOne(c,
                "SELECT ISNULL(SUM(DATEDIFF(MINUTE, a.start_datetime, a.end_datetime)), 0) / 60.0 "
              + "FROM shift_assignments a "
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "AND a.status IN ('PENDING', 'ACCEPTED') "
              + "AND a.start_datetime >= ? AND a.start_datetime <= ?",
                rs -> rs.getDouble(1), caregiverId, Dates.startOfDay(day), Dates.endOfDay(day));
        return v == null ? 0 : v;
    }

    public double shortestRestGapHours(Connection c, long caregiverId, LocalDateTime start,
                                       LocalDateTime end) throws SQLException {
        Double v = Sql.queryOne(c,
                "SELECT MIN(gap) FROM ("
              + "  SELECT DATEDIFF(MINUTE, a.end_datetime, ?) / 60.0 AS gap "
              + "    FROM shift_assignments a "
              + "   WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "     AND a.status IN ('PENDING','ACCEPTED') AND a.end_datetime <= ? "
              + "  UNION ALL "
              + "  SELECT DATEDIFF(MINUTE, ?, a.start_datetime) / 60.0 AS gap "
              + "    FROM shift_assignments a "
              + "   WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "     AND a.status IN ('PENDING','ACCEPTED') AND a.start_datetime >= ? "
              + ") t",
                rs -> {
                    double d = rs.getDouble(1);
                    return rs.wasNull() ? null : d;
                },
                start, caregiverId, start, end, caregiverId, end);
        return v == null ? Double.MAX_VALUE : v;
    }

    public Long activeAssignmentId(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT assignment_id FROM shift_assignments WHERE shift_id = ? AND is_active = 1",
                rs -> rs.getLong(1), shiftId);
    }

    public Long activeCaregiverId(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT caregiver_id FROM shift_assignments WHERE shift_id = ? AND is_active = 1",
                rs -> rs.getLong(1), shiftId);
    }

    public int respondToAssignment(Connection c, long assignmentId, long caregiverId,
                                   AssignmentStatus to, String rejectReason) throws SQLException {
        return Sql.update(c,
                "UPDATE shift_assignments SET status = ?, responded_at = SYSDATETIME(), "
              + "reject_reason = ?, is_active = CASE WHEN ? = 'REJECTED' THEN 0 ELSE 1 END "
              + "WHERE assignment_id = ? AND caregiver_id = ? AND is_active = 1 "
              + "AND status = 'PENDING'",
                to.name(), rejectReason, to.name(), assignmentId, caregiverId);
    }

    public LocalDateTime checkInTime(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT check_in_at FROM shift_executions WHERE shift_id = ?",
                rs -> Dates.toDateTime(rs.getTimestamp(1)), shiftId);
    }

    public Shift findShiftInProgress(Connection c, long caregiverId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT TOP 1 " + COLS + FROM
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 AND s.status = 'IN_PROGRESS' "
              + "ORDER BY s.start_datetime",
                ShiftDao::map, caregiverId);
    }

    public List<TaskRecord> taskRecords(Connection c, long shiftId) throws SQLException {
        return Sql.query(c,
                "SELECT r.task_record_id, r.shift_id, r.plan_task_id, t.task_name, "
              + "t.is_mandatory, r.is_done, r.done_at, r.note "
              + "FROM shift_task_records r "
              + "JOIN care_plan_tasks t ON t.plan_task_id = r.plan_task_id "
              + "WHERE r.shift_id = ? ORDER BY t.display_order, t.plan_task_id",
                rs -> {
                    TaskRecord t = new TaskRecord();
                    t.taskRecordId = rs.getLong("task_record_id");
                    t.shiftId = rs.getLong("shift_id");
                    t.planTaskId = rs.getLong("plan_task_id");
                    t.taskName = rs.getString("task_name");
                    t.mandatory = rs.getInt("is_mandatory") == 1;
                    t.done = rs.getInt("is_done") == 1;
                    t.doneAt = Dates.toDateTime(rs.getTimestamp("done_at"));
                    t.note = rs.getString("note");
                    return t;
                }, shiftId);
    }

    public void setTaskDone(Connection c, long taskRecordId, long shiftId,
                            boolean done, String note) throws SQLException {
        Sql.update(c,
                "UPDATE shift_task_records SET is_done = ?, "
              + "done_at = CASE WHEN ? = 1 THEN SYSDATETIME() ELSE NULL END, note = ? "
              + "WHERE task_record_id = ? AND shift_id = ?",
                done, done, note, taskRecordId, shiftId);
    }

    public int countUnfinishedMandatory(Connection c, long shiftId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shift_task_records r "
              + "JOIN care_plan_tasks t ON t.plan_task_id = r.plan_task_id "
              + "WHERE r.shift_id = ? AND t.is_mandatory = 1 AND r.is_done = 0", shiftId);
    }

    public int saveCaptureMode(Connection c, long shiftId, CaptureMode mode,
                               LocalDateTime deviceAt, LocalDateTime serverAt,
                               Integer skewSeconds, String reason, String clientActionId)
            throws SQLException {
        return Sql.update(c,
                "UPDATE shift_executions SET capture_mode = ?, device_check_in_at = ?, "
              + "synced_at = ?, clock_skew_seconds = ?, capture_reason = ?, "
              + "client_action_id = ? WHERE shift_id = ?",
                mode == null ? null : mode.name(), deviceAt, serverAt, skewSeconds,
                reason, clientActionId, shiftId);
    }

    public CaptureMode captureModeOf(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT capture_mode FROM shift_executions WHERE shift_id = ?",
                rs -> CaptureMode.from(rs.getString(1)), shiftId);
    }

    public Integer clockSkewOf(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT clock_skew_seconds FROM shift_executions WHERE shift_id = ?",
                rs -> {
                    int v = rs.getInt(1);
                    return rs.wasNull() ? null : v;
                }, shiftId);
    }

    public boolean actionAlreadySynced(Connection c, String clientActionId)
            throws SQLException {
        if (clientActionId == null) {
            return false;
        }
        return Sql.exists(c,
                "SELECT 1 FROM shift_executions WHERE client_action_id = ?", clientActionId);
    }

    public int[] captureCounts(Connection c, long caregiverId) throws SQLException {
        int[] out = new int[3];
        Sql.query(c,
                "SELECT online_count, offline_count, manual_count "
              + "FROM v_capture_mode_rate WHERE caregiver_id = ?",
                rs -> {
                    out[0] = rs.getInt(1);
                    out[1] = rs.getInt(2);
                    out[2] = rs.getInt(3);
                    return Boolean.TRUE;
                }, caregiverId);
        return out;
    }

    public int saveCheckInLocation(Connection c, long shiftId, GeoPoint at,
                                   LocationStatus status, Integer distanceM, String note)
            throws SQLException {
        return Sql.update(c,
                "UPDATE shift_executions SET check_in_lat = ?, check_in_lng = ?, "
              + "check_in_accuracy_m = ?, check_in_distance_m = ?, check_in_loc_status = ?, "
              + "location_note = ? WHERE shift_id = ?",
                at == null ? null : at.latitude,
                at == null ? null : at.longitude,
                at == null ? null : at.accuracyM,
                distanceM,
                status == null ? null : status.name(),
                note, shiftId);
    }

    public int saveCheckOutLocation(Connection c, long shiftId, GeoPoint at,
                                    LocationStatus status, Integer distanceM, String note)
            throws SQLException {
        return Sql.update(c,
                "UPDATE shift_executions SET check_out_lat = ?, check_out_lng = ?, "
              + "check_out_accuracy_m = ?, check_out_distance_m = ?, check_out_loc_status = ?, "
              + "location_note = CASE WHEN ? IS NULL THEN location_note "
              + "                     WHEN location_note IS NULL THEN ? "
              + "                     ELSE LEFT(location_note + ' | ' + ?, 500) END "
              + "WHERE shift_id = ?",
                at == null ? null : at.latitude,
                at == null ? null : at.longitude,
                at == null ? null : at.accuracyM,
                distanceM,
                status == null ? null : status.name(),
                note, note, note, shiftId);
    }

    public LocationStatus checkInLocationStatus(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT check_in_loc_status FROM shift_executions WHERE shift_id = ?",
                rs -> LocationStatus.from(rs.getString(1)), shiftId);
    }

    public Integer checkInDistance(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT check_in_distance_m FROM shift_executions WHERE shift_id = ?",
                rs -> {
                    int v = rs.getInt(1);
                    return rs.wasNull() ? null : v;
                }, shiftId);
    }

    public long insertCareRecord(Connection c, CareRecord r) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO care_records (shift_id, caregiver_id, patient_id, condition_code, "
              + "systolic_bp, diastolic_bp, pulse, temperature_c, note, note_source, "
              + "voice_raw_text) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                r.shiftId, r.caregiverId, r.patientId, r.condition.name(),
                r.systolicBp, r.diastolicBp, r.pulse, r.temperatureC, r.note,
                r.noteSource == null ? null : r.noteSource.name(), r.voiceRawText);
    }

    public CareRecord careRecordOfShift(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT care_record_id, shift_id, caregiver_id, patient_id, condition_code, "
              + "systolic_bp, diastolic_bp, pulse, temperature_c, note, recorded_at "
              + "FROM care_records WHERE shift_id = ?",
                rs -> {
                    CareRecord r = new CareRecord();
                    r.careRecordId = rs.getLong("care_record_id");
                    r.shiftId = rs.getLong("shift_id");
                    r.caregiverId = rs.getLong("caregiver_id");
                    r.patientId = rs.getLong("patient_id");
                    r.condition = ConditionCode.from(rs.getString("condition_code"));
                    r.systolicBp = nullableInt(rs, "systolic_bp");
                    r.diastolicBp = nullableInt(rs, "diastolic_bp");
                    r.pulse = nullableInt(rs, "pulse");
                    r.temperatureC = rs.getBigDecimal("temperature_c");
                    r.note = rs.getString("note");
                    r.recordedAt = Dates.toDateTime(rs.getTimestamp("recorded_at"));
                    return r;
                }, shiftId);
    }

    public long insertHandover(Connection c, long fromShiftId, Long toShiftId,
                               String note, long createdBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO shift_handovers (from_shift_id, to_shift_id, handover_note, created_by) "
              + "VALUES (?, ?, ?, ?)", fromShiftId, toShiftId, note, createdBy);
    }

    public Handover handoverOfShift(Connection c, long fromShiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT h.handover_id, h.from_shift_id, h.to_shift_id, h.handover_note, "
              + "h.created_by, u.full_name, h.created_at, h.acknowledged_by, h.acknowledged_at "
              + "FROM shift_handovers h JOIN users u ON u.user_id = h.created_by "
              + "WHERE h.from_shift_id = ?",
                rs -> {
                    Handover h = new Handover();
                    h.handoverId = rs.getLong("handover_id");
                    h.fromShiftId = rs.getLong("from_shift_id");
                    long t = rs.getLong("to_shift_id");
                    h.toShiftId = rs.wasNull() ? null : t;
                    h.handoverNote = rs.getString("handover_note");
                    h.createdBy = rs.getLong("created_by");
                    h.createdByName = rs.getString("full_name");
                    h.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
                    long ack = rs.getLong("acknowledged_by");
                    h.acknowledgedBy = rs.wasNull() ? null : ack;
                    h.acknowledgedAt = Dates.toDateTime(rs.getTimestamp("acknowledged_at"));
                    return h;
                }, fromShiftId);
    }

    public Handover previousHandoverFor(Connection c, long shiftId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT TOP 1 h.handover_id, h.from_shift_id, h.to_shift_id, h.handover_note, "
              + "h.created_by, u.full_name, h.created_at, h.acknowledged_by, h.acknowledged_at "
              + "FROM shifts cur "
              + "JOIN shifts prev ON prev.patient_id = cur.patient_id "
              + "  AND prev.start_datetime < cur.start_datetime "
              + "JOIN shift_handovers h ON h.from_shift_id = prev.shift_id "
              + "JOIN users u ON u.user_id = h.created_by "
              + "WHERE cur.shift_id = ? ORDER BY prev.start_datetime DESC",
                rs -> {
                    Handover h = new Handover();
                    h.handoverId = rs.getLong("handover_id");
                    h.fromShiftId = rs.getLong("from_shift_id");
                    long t = rs.getLong("to_shift_id");
                    h.toShiftId = rs.wasNull() ? null : t;
                    h.handoverNote = rs.getString("handover_note");
                    h.createdBy = rs.getLong("created_by");
                    h.createdByName = rs.getString("full_name");
                    h.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
                    return h;
                }, shiftId);
    }

    public int countUnassignedFrom(Connection c, LocalDate from) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts s "
              + "WHERE s.status = 'CREATED' AND s.start_datetime >= ? "
              + "AND NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "                WHERE a.shift_id = s.shift_id AND a.is_active = 1)",
                Dates.startOfDay(from));
    }

    public int countByStatusToday(Connection c, ShiftStatus status) throws SQLException {
        LocalDate today = LocalDate.now();
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts WHERE status = ? "
              + "AND start_datetime >= ? AND start_datetime <= ?",
                status.name(), Dates.startOfDay(today), Dates.endOfDay(today));
    }

    public List<Shift> findStuckInProgress(Connection c, int olderThanHours) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM
              + "WHERE s.status = 'IN_PROGRESS' "
              + "AND DATEDIFF(HOUR, e.check_in_at, SYSDATETIME()) > ? "
              + "ORDER BY e.check_in_at",
                ShiftDao::map, olderThanHours);
    }

    private static Integer nullableInt(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }

    static Shift map(ResultSet rs) throws SQLException {
        Shift s = new Shift();
        s.shiftId = rs.getLong("shift_id");
        s.carePlanId = rs.getLong("care_plan_id");
        s.patientId = rs.getLong("patient_id");
        s.patientName = rs.getString("patient_name");
        s.patientAddress = rs.getString("patient_address");
        s.serviceName = rs.getString("service_name");
        s.startAt = Dates.toDateTime(rs.getTimestamp("start_datetime"));
        s.endAt = Dates.toDateTime(rs.getTimestamp("end_datetime"));
        s.status = ShiftStatus.from(rs.getString("status"));
        s.cancelReason = rs.getString("cancel_reason");
        s.note = rs.getString("note");
        long aid = rs.getLong("assignment_id");
        s.assignmentId = rs.wasNull() ? null : aid;
        long cid = rs.getLong("caregiver_id");
        s.caregiverId = rs.wasNull() ? null : cid;
        s.caregiverName = rs.getString("caregiver_name");
        s.assignmentStatus = AssignmentStatus.from(rs.getString("assignment_status"));
        s.agreedRate = rs.getBigDecimal("agreed_rate");
        s.checkInAt = Dates.toDateTime(rs.getTimestamp("check_in_at"));
        s.checkOutAt = Dates.toDateTime(rs.getTimestamp("check_out_at"));
        return s;
    }

    @SuppressWarnings("unused")
    private static BigDecimal keepImport() {
        return BigDecimal.ZERO;
    }
}
