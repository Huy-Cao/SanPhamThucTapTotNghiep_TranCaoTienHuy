package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.GeoPoint;
import com.example.appchamsocbenhnhan.data.model.CareRecord;
import com.example.appchamsocbenhnhan.data.model.Handover;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.NoteSource;
import com.example.appchamsocbenhnhan.domain.model.AssignmentStatus;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ShiftExecutionService {

    private final ShiftDao shiftDao = new ShiftDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();
    private final com.example.appchamsocbenhnhan.data.dao.PatientDao patientDao =
            new com.example.appchamsocbenhnhan.data.dao.PatientDao();

    public List<Shift> myShifts(LocalDate from, LocalDate to) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> shiftDao.forCaregiver(c, cg, from, to));
    }

    public List<Shift> myShiftsToday() {
        LocalDate today = LocalDate.now();
        return myShifts(today, today);
    }

    public List<Shift> myShiftsByStatus(List<ShiftStatus> statuses, int limit) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> shiftDao.forCaregiverByStatus(c, cg, statuses, limit));
    }

    public Shift myShiftDetail(long shiftId) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> {
            Shift s = shiftDao.byId(c, shiftId);
            if (s == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (s.caregiverId == null || s.caregiverId != cg) {
                throw new AppException(ErrorCode.PERMISSION,
                        "Bạn không phụ trách ca này nên không xem được chi tiết.");
            }

            LocalDateTime somNhat = s.startAt.minusMinutes(Rules.CHECK_IN_EARLIEST_MINUTES);
            LocalDateTime muonNhat = s.startAt.plusMinutes(Rules.CHECK_IN_LATEST_MINUTES);
            LocalDateTime bayGio = ServerClock.now(c);
            s.canCheckInNow = !bayGio.isBefore(somNhat) && !bayGio.isAfter(muonNhat);
            s.checkInWindowHint = "Bấm bắt đầu được từ " + Dates.fmtTime(somNhat)
                    + " đến " + Dates.fmtTime(muonNhat)
                    + " ngày " + Dates.fmtDate(s.startAt.toLocalDate());

            com.example.appchamsocbenhnhan.core.db.Sql.queryOne(c,
                    "SELECT TOP (1) full_name, relationship, phone FROM patient_contacts "
                  + "WHERE patient_id = ? ORDER BY is_primary DESC, contact_id",
                    rs -> {
                        s.contactName = rs.getString(1);
                        s.contactRelationship = rs.getString(2);
                        s.contactPhone = rs.getString(3);
                        return null;
                    }, s.patientId);
            return s;
        });
    }

    public void acceptShift(long shiftId) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            Shift s = requireMyPendingAssignment(c, shiftId, cg);

            if (s.endAt.isBefore(ServerClock.now(c))) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca này đã qua giờ kết thúc, không nhận được nữa. "
                      + "Hãy báo điều phối viên.");
            }

            int n = shiftDao.respondToAssignment(
                    c, s.assignmentId, cg, AssignmentStatus.ACCEPTED, null);
            if (n == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Ca này vừa được chuyển cho người khác hoặc đã được trả lời. "
                      + "Hãy tải lại danh sách.");
            }
            shiftDao.updateStatus(c, shiftId, ShiftStatus.ACCEPTED);
            auditDao.log(c, actor, AuditDao.UPDATE, "SHIFT", shiftId, "Người chăm sóc nhận ca");
        });
    }

    public void rejectShift(long shiftId, String reason) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();
        String why = Validate.requiredMax(reason, 255, "lý do từ chối");

        Tx.writeVoid(c -> {
            Shift s = requireMyPendingAssignment(c, shiftId, cg);

            int n = shiftDao.respondToAssignment(
                    c, s.assignmentId, cg, AssignmentStatus.REJECTED, why);
            if (n == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Ca này vừa được chuyển cho người khác hoặc đã được trả lời.");
            }

            shiftDao.updateStatus(c, shiftId, ShiftStatus.CREATED);

            notifDao.pushToCoordinators(c,
                    "Ca bị từ chối",
                    Session.user().displayName() + " đã từ chối ca "
                            + Dates.fmtRange(s.startAt, s.endAt) + " ngày "
                            + Dates.fmtDate(s.startAt.toLocalDate())
                            + " với " + s.patientName + ". Lý do: " + why,
                    NotificationDao.T_SHIFT_REJECTED, "SHIFT", shiftId);

            auditDao.log(c, actor, AuditDao.REJECT, "SHIFT", shiftId, "Từ chối ca: " + why);
        });
    }

    private Shift requireMyPendingAssignment(java.sql.Connection c, long shiftId, long cg)
            throws java.sql.SQLException {
        Shift s = shiftDao.byId(c, shiftId);
        if (s == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
        }
        if (s.caregiverId == null || s.caregiverId != cg || s.assignmentId == null) {
            throw new AppException(ErrorCode.PERMISSION, "Bạn không được phân công ca này.");
        }
        if (s.assignmentStatus != AssignmentStatus.PENDING) {
            throw new AppException(ErrorCode.CONFLICT,
                    "Bạn đã trả lời ca này rồi (" + s.assignmentStatus.label() + ").");
        }
        if (s.status == ShiftStatus.CANCELLED) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Ca này đã bị huỷ.");
        }
        return s;
    }

    public void checkIn(long shiftId) {
        checkIn(shiftId, null, null);
    }

    public void checkIn(long shiftId, GeoPoint at, String locationNote) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            Shift s = shiftDao.byId(c, shiftId);
            if (s == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (s.caregiverId == null || s.caregiverId != cg) {
                throw new AppException(ErrorCode.PERMISSION, "Bạn không phụ trách ca này.");
            }
            if (s.status != ShiftStatus.ACCEPTED) {
                if (s.status == ShiftStatus.IN_PROGRESS) {
                    throw new AppException(ErrorCode.CONFLICT, "Bạn đã bắt đầu ca này rồi.");
                }
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Phải bấm nhận ca trước khi bắt đầu. "
                      + "Trạng thái hiện tại: " + s.status.label() + ".");
            }

            LocalDateTime now = ServerClock.now(c);
            long minutesEarly = Duration.between(now, s.startAt).toMinutes();
            if (minutesEarly > Rules.CHECK_IN_EARLIEST_MINUTES) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Chưa đến giờ bắt đầu ca. Bạn chỉ bấm bắt đầu được từ "
                      + Rules.CHECK_IN_EARLIEST_MINUTES + " phút trước giờ ca, tức là sau "
                      + Dates.fmtTime(s.startAt.minusMinutes(Rules.CHECK_IN_EARLIEST_MINUTES))
                      + ".");
            }
            long minutesLate = Duration.between(s.startAt, now).toMinutes();
            if (minutesLate > Rules.CHECK_IN_LATEST_MINUTES) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Đã quá " + Dates.humanDuration(minutesLate) + " so với giờ ca. "
                      + "Ca này cần điều phối viên xác nhận trước khi bắt đầu.");
            }

            Shift other = shiftDao.findShiftInProgress(c, cg);
            if (other != null) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Bạn đang có ca chưa kết thúc với " + other.patientName
                      + " (bắt đầu " + Dates.fmtTime(other.checkInAt)
                      + "). Hãy kết thúc ca đó trước.");
            }

            Sql.callVoid(c, "{call sp_check_in(?, ?, ?, ?)}", shiftId, cg,
                    Rules.CHECK_IN_EARLIEST_MINUTES, Rules.CHECK_IN_LATEST_MINUTES);
            recordCheckInLocation(c, s, at, locationNote);
            auditDao.log(c, actor, AuditDao.UPDATE, "SHIFT", shiftId,
                    "Bắt đầu ca lúc " + Dates.fmtDateTime(now));
        });
    }

    private void recordCheckInLocation(java.sql.Connection c, Shift s, GeoPoint at,
                                       String locationNote) throws java.sql.SQLException {
        if (at == null) {
            return;
        }
        Patient p = patientDao.byId(c, s.patientId);
        VisitVerification.Result v = VisitVerification.verify(
                p == null ? null : p.latitude, p == null ? null : p.longitude, at);

        String note = Validate.maxLength(Validate.clean(locationNote), 500, "lý do về vị trí");
        if (v.needsReview() && (note == null || note.trim().isEmpty())) {
            throw new AppException(ErrorCode.VALIDATION,
                    "Vị trí lúc bấm bắt đầu ca: " + VisitVerification.describe(v)
                  + ". Hãy ghi một dòng lý do trước khi tiếp tục — bản ghi không có "
                  + "lời giải thích sẽ bất lợi cho chính bạn khi cần đối chiếu.");
        }

        shiftDao.saveCheckInLocation(c, s.shiftId, at, v.status, v.distanceM, note);

        if (v.needsReview()) {
            notifDao.pushToCoordinators(c,
                    "Vị trí bấm ca cần rà soát",
                    s.patientName + " · ca " + Dates.fmtRange(s.startAt, s.endAt)
                            + " ngày " + Dates.fmtDate(s.startAt.toLocalDate())
                            + ". " + VisitVerification.describe(v)
                            + ". Lý do người chăm sóc nêu: " + note,
                    NotificationDao.T_SHIFT_REPORT, "SHIFT", s.shiftId);
        }
    }

    public void syncOfflineCheckIn(long shiftId, LocalDateTime deviceAt, String reason,
                                   String clientActionId) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Validate.notNull(deviceAt, "giờ bấm trên máy");
        String why = Validate.requiredMax(Validate.clean(reason), 500,
                "lý do bấm khi mất mạng");
        if (why.trim().length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do phải có ít nhất " + Rules.MIN_REASON_LENGTH
                    + " ký tự. Bản ghi ngoại tuyến không có lời giải thích sẽ bất lợi "
                    + "cho chính bạn khi đối chiếu bảng công.");
        }
        String actionId = Validate.maxLength(Validate.clean(clientActionId), 36,
                "mã thao tác");
        if (actionId == null || actionId.trim().isEmpty()) {
            throw Validate.error("Thiếu mã thao tác. Không có mã thì không chặn được "
                    + "việc gửi trùng khi mạng chập chờn.");
        }
        if (!OfflineSync.allowedOffline("CHECK_IN")) {
            throw Validate.business("Thao tác này không được phép làm khi mất mạng.");
        }

        Tx.writeVoid(c -> {
            if (shiftDao.actionAlreadySynced(c, actionId)) {

                return;
            }

            Shift s = shiftDao.byId(c, shiftId);
            if (s == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (s.caregiverId == null || s.caregiverId != cg) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Trong lúc bạn mất mạng, ca này đã được chuyển cho người khác. "
                      + "Hãy báo điều phối viên để xử lý phần việc bạn đã làm.");
            }
            if (s.status == ShiftStatus.CANCELLED) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Ca này đã bị huỷ trong lúc bạn mất mạng. "
                      + "Hãy báo điều phối viên.");
            }
            if (s.status != ShiftStatus.ACCEPTED) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Ca đang ở trạng thái “" + s.status.label()
                      + "” nên không đồng bộ được lần bấm bắt đầu này.");
            }

            LocalDateTime serverNow = ServerClock.now(c);
            OfflineSync.Result r = OfflineSync.reconcile(deviceAt, serverNow,
                    s.startAt, s.endAt);

            Sql.callVoid(c, "{call sp_check_in(?, ?, ?, ?)}", shiftId, cg, 0, 0);

            Sql.update(c, "UPDATE shift_executions SET check_in_at = ? WHERE shift_id = ?",
                    deviceAt, shiftId);

            shiftDao.saveCaptureMode(c, shiftId, r.mode, deviceAt, serverNow,
                    r.skewSeconds, why, actionId);

            if (r.needsReview) {
                notifDao.pushToCoordinators(c,
                        "Chấm công ngoại tuyến cần duyệt",
                        s.patientName + " · ca " + Dates.fmtRange(s.startAt, s.endAt)
                                + " ngày " + Dates.fmtDate(s.startAt.toLocalDate())
                                + ". " + r.reviewReason
                                + " Lý do người chăm sóc nêu: " + why,
                        NotificationDao.T_SHIFT_REPORT, "SHIFT", shiftId);
            }

            auditDao.log(c, actor, AuditDao.UPDATE, "SHIFT", shiftId,
                    "Đồng bộ bắt đầu ca ngoại tuyến. Giờ máy " + Dates.fmtDateTime(deviceAt)
                  + ", giờ máy chủ " + Dates.fmtDateTime(serverNow)
                  + ", lệch " + r.skewSeconds + " giây"
                  + (r.needsReview ? " — CẦN DUYỆT" : ""));
        });
    }

    public List<TaskRecord> tasksOf(long shiftId) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> {
            guardOwnShift(c, shiftId, cg);
            return shiftDao.taskRecords(c, shiftId);
        });
    }

    public void setTaskDone(long shiftId, long taskRecordId, boolean done, String note) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        Validate.maxLength(note, 500, "ghi chú công việc");

        Tx.writeVoid(c -> {
            Shift s = guardOwnShift(c, shiftId, cg);
            if (s.status != ShiftStatus.IN_PROGRESS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Chỉ tích được công việc khi ca đang diễn ra.");
            }
            shiftDao.setTaskDone(c, taskRecordId, shiftId, done, note);
        });
    }

    public void completeShift(long shiftId, ConditionCode condition, Integer systolic,
                              Integer diastolic, Integer pulse, BigDecimal temperature,
                              String note) {
        completeShift(shiftId, condition, systolic, diastolic, pulse, temperature, note,
                null, null);
    }

    public void completeShift(long shiftId, ConditionCode condition, Integer systolic,
                              Integer diastolic, Integer pulse, BigDecimal temperature,
                              String note, GeoPoint at, String locationNote) {
        completeShift(shiftId, condition, systolic, diastolic, pulse, temperature, note,
                at, locationNote, null, null);
    }

    public void completeShift(long shiftId, ConditionCode condition, Integer systolic,
                              Integer diastolic, Integer pulse, BigDecimal temperature,
                              String note, GeoPoint at, String locationNote,
                              NoteSource source, String voiceRaw) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Validate.notNull(condition, "tình trạng người bệnh");
        Validate.maxLength(note, 1000, "ghi chú");
        validateVitals(systolic, diastolic, pulse, temperature);
        validateVoiceNote(source, note, voiceRaw);

        Tx.writeVoid(c -> {
            Shift s = guardOwnShift(c, shiftId, cg);
            if (s.status != ShiftStatus.IN_PROGRESS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca không ở trạng thái đang làm nên không kết thúc được.");
            }

            int unfinished = shiftDao.countUnfinishedMandatory(c, shiftId);
            if (unfinished > 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Còn " + unfinished + " công việc bắt buộc chưa hoàn thành. "
                      + "Nếu không làm được, hãy ghi rõ lý do vào ghi chú công việc "
                      + "rồi báo điều phối viên.");
            }

            CareRecord r = new CareRecord();
            r.shiftId = shiftId;
            r.caregiverId = cg;
            r.patientId = s.patientId;
            r.condition = condition;
            r.systolicBp = systolic;
            r.diastolicBp = diastolic;
            r.pulse = pulse;
            r.temperatureC = temperature;
            r.note = note;
            r.noteSource = source;
            r.voiceRawText = source == NoteSource.VOICE
                    ? Validate.maxLength(Validate.clean(voiceRaw), 2000, "bản chép giọng nói")
                    : null;
            shiftDao.insertCareRecord(c, r);

            Sql.update(c,
                    "UPDATE shift_executions SET check_out_at = "
                  + "CASE WHEN CAST(SYSDATETIME() AS DATETIME2(0)) > check_in_at "
                  + "     THEN CAST(SYSDATETIME() AS DATETIME2(0)) "
                  + "     ELSE DATEADD(SECOND, 1, check_in_at) END "
                  + "WHERE shift_id = ?",
                    shiftId);
            shiftDao.updateStatus(c, shiftId, ShiftStatus.COMPLETED);

            recordCheckOutLocation(c, s, at, locationNote);

            LocalDateTime checkIn = shiftDao.checkInTime(c, shiftId);
            flagIfAbnormalDuration(c, s, checkIn);

            if (condition.needsAttention()) {
                notifDao.pushToCoordinators(c,
                        "Tình trạng người bệnh cần chú ý",
                        s.patientName + " được ghi nhận “" + condition.label()
                                + "” sau ca " + Dates.fmtRange(s.startAt, s.endAt) + ".",
                        NotificationDao.T_SHIFT_REPORT, "SHIFT", shiftId);
            }
            notifDao.pushToFamily(c, s.patientId,
                    "Đã có báo cáo ca chăm sóc",
                    Dates.friendlyDay(s.startAt.toLocalDate()) + ", "
                            + Dates.fmtRange(s.startAt, s.endAt)
                            + ". Tình trạng: " + condition.label() + ".",
                    NotificationDao.T_SHIFT_REPORT, "SHIFT", shiftId);

            auditDao.log(c, actor, AuditDao.UPDATE, "SHIFT", shiftId,
                    "Kết thúc ca, tình trạng: " + condition.label());
        });
    }

    private void recordCheckOutLocation(java.sql.Connection c, Shift s, GeoPoint at,
                                        String locationNote) throws java.sql.SQLException {
        if (at == null) {
            return;
        }
        Patient p = patientDao.byId(c, s.patientId);
        VisitVerification.Result v = VisitVerification.verify(
                p == null ? null : p.latitude, p == null ? null : p.longitude, at);

        String note = Validate.maxLength(Validate.clean(locationNote), 500, "lý do về vị trí");
        if (v.needsReview() && (note == null || note.trim().isEmpty())) {
            throw new AppException(ErrorCode.VALIDATION,
                    "Vị trí lúc bấm kết thúc ca: " + VisitVerification.describe(v)
                  + ". Hãy ghi một dòng lý do trước khi kết thúc ca.");
        }

        shiftDao.saveCheckOutLocation(c, s.shiftId, at, v.status, v.distanceM, note);

        if (v.needsReview()) {
            notifDao.pushToCoordinators(c,
                    "Vị trí kết thúc ca cần rà soát",
                    s.patientName + " · ca " + Dates.fmtRange(s.startAt, s.endAt)
                            + " ngày " + Dates.fmtDate(s.startAt.toLocalDate())
                            + ". " + VisitVerification.describe(v)
                            + ". Lý do người chăm sóc nêu: " + note,
                    NotificationDao.T_SHIFT_REPORT, "SHIFT", s.shiftId);
        }
    }

    private void flagIfAbnormalDuration(java.sql.Connection c, Shift s, LocalDateTime checkIn)
            throws java.sql.SQLException {
        if (checkIn == null) {
            return;
        }
        LocalDateTime now = ServerClock.now(c);
        long overMinutes = Duration.between(s.endAt, now).toMinutes();
        double actualHours = Duration.between(checkIn, now).toMinutes() / 60.0;

        if (overMinutes > Rules.CHECK_OUT_REVIEW_MINUTES
                || actualHours > Rules.SHIFT_MAX_REASONABLE_HOURS) {
            notifDao.pushToCoordinators(c,
                    "Giờ làm bất thường cần rà soát",
                    s.patientName + " · ca " + Dates.fmtRange(s.startAt, s.endAt)
                            + " ngày " + Dates.fmtDate(s.startAt.toLocalDate())
                            + ". Thực tế làm " + String.format(java.util.Locale.US, "%.1f", actualHours)
                            + " giờ, kết thúc muộn hơn lịch "
                            + Dates.humanDuration(Math.max(0, overMinutes)) + ".",
                    NotificationDao.T_SHIFT_REPORT, "SHIFT", s.shiftId);
        }
    }

    private void validateVoiceNote(NoteSource source, String note, String voiceRaw) {
        if (source != NoteSource.VOICE) {
            if (voiceRaw != null && !voiceRaw.trim().isEmpty()) {
                throw Validate.error("Có bản chép giọng nói nhưng ghi chú lại không được "
                        + "đánh dấu là nhập bằng giọng nói. Hai thông tin này phải khớp "
                        + "nhau, nếu không hồ sơ sẽ nói sai về nguồn gốc của chính nó.");
            }
            return;
        }
        if (note == null || note.trim().isEmpty()) {
            throw Validate.error("Ghi chú nhập bằng giọng nói đang trống. "
                    + "Hãy xem lại nội dung máy nghe được rồi xác nhận trước khi lưu.");
        }
        if (note.trim().length() < Rules.VOICE_MIN_LENGTH) {
            throw Validate.error("Nội dung nhận được quá ngắn (" + note.trim().length()
                    + " ký tự). Bản chép quá ngắn gần như luôn là máy nghe hụt "
                    + "chứ không phải bạn nói ngắn gọn. Hãy đọc lại hoặc gõ tay.");
        }
        if (voiceRaw == null || voiceRaw.trim().isEmpty()) {
            throw Validate.error("Thiếu bản chép thô của máy. Bản thô được giữ lại để "
                    + "khi cần đối chiếu thì biết máy nghe ra gì và bạn đã sửa thành gì.");
        }
    }

    private void validateVitals(Integer systolic, Integer diastolic, Integer pulse,
                                BigDecimal temperature) {
        if (systolic != null && (systolic < 50 || systolic > 300)) {
            throw Validate.error("Huyết áp tâm thu phải trong khoảng 50 đến 300 mmHg.");
        }
        if (diastolic != null && (diastolic < 30 || diastolic > 200)) {
            throw Validate.error("Huyết áp tâm trương phải trong khoảng 30 đến 200 mmHg.");
        }
        if (systolic != null && diastolic != null && systolic <= diastolic) {
            throw Validate.error("Huyết áp tâm thu phải lớn hơn tâm trương. "
                    + "Có thể bạn đã nhập ngược hai ô.");
        }
        if (pulse != null && (pulse < 20 || pulse > 250)) {
            throw Validate.error("Mạch phải trong khoảng 20 đến 250 lần mỗi phút.");
        }
        if (temperature != null) {
            double t = temperature.doubleValue();
            if (t < 30.0 || t > 45.0) {
                throw Validate.error("Nhiệt độ phải trong khoảng 30 đến 45 độ C.");
            }
        }
    }

    public Handover previousHandover(long shiftId) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> {
            guardOwnShift(c, shiftId, cg);
            return shiftDao.previousHandoverFor(c, shiftId);
        });
    }

    public void createHandover(long shiftId, String note) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();
        String text = Validate.requiredMax(note, 1000, "nội dung bàn giao");

        Tx.writeVoid(c -> {
            Shift s = guardOwnShift(c, shiftId, cg);
            if (s.status != ShiftStatus.COMPLETED && s.status != ShiftStatus.IN_PROGRESS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Chỉ bàn giao được ca đang làm hoặc đã hoàn thành.");
            }
            if (shiftDao.handoverOfShift(c, shiftId) != null) {
                throw new AppException(ErrorCode.CONFLICT, "Ca này đã được bàn giao rồi.");
            }
            shiftDao.insertHandover(c, shiftId, null, text, actor);
            auditDao.log(c, actor, AuditDao.CREATE, "HANDOVER", shiftId, "Tạo bàn giao ca");
        });
    }

    private Shift guardOwnShift(java.sql.Connection c, long shiftId, long caregiverId)
            throws java.sql.SQLException {
        Shift s = shiftDao.byId(c, shiftId);
        if (s == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
        }
        if (s.caregiverId == null || s.caregiverId != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION, "Bạn không phụ trách ca này.");
        }
        return s;
    }

    public static class MyStats {
        public int shiftsThisWeek;
        public double hoursThisMonth;
        public int completedThisMonth;
    }

    public MyStats myStats() {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        LocalDate monthStart = today.withDayOfMonth(1);

        return Tx.read(c -> {
            MyStats s = new MyStats();
            s.shiftsThisWeek = (int) Sql.queryLong(c,
                    "SELECT COUNT(*) FROM shift_assignments a "
                  + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
                  + "AND a.start_datetime >= ? AND a.start_datetime <= ?",
                    cg, Dates.startOfDay(weekStart), Dates.endOfDay(weekStart.plusDays(6)));

            Double hours = Sql.queryOne(c,
                    "SELECT ISNULL(SUM(DATEDIFF(MINUTE, e.check_in_at, e.check_out_at)), 0) / 60.0 "
                  + "FROM shift_executions e "
                  + "JOIN shift_assignments a ON a.assignment_id = e.assignment_id "
                  + "JOIN shifts sh ON sh.shift_id = e.shift_id "
                  + "WHERE a.caregiver_id = ? AND e.check_out_at IS NOT NULL "
                  + "AND sh.start_datetime >= ? AND sh.start_datetime <= ?",
                    rs -> rs.getDouble(1), cg, Dates.startOfDay(monthStart),
                    Dates.endOfDay(monthStart.withDayOfMonth(
                            monthStart.lengthOfMonth())));
            s.hoursThisMonth = hours == null ? 0 : Math.round(hours * 10) / 10.0;

            s.completedThisMonth = (int) Sql.queryLong(c,
                    "SELECT COUNT(*) FROM shifts sh "
                  + "JOIN shift_assignments a ON a.shift_id = sh.shift_id AND a.is_active = 1 "
                  + "WHERE a.caregiver_id = ? AND sh.status = 'COMPLETED' "
                  + "AND sh.start_datetime >= ? AND sh.start_datetime <= ?",
                    cg, Dates.startOfDay(monthStart),
                    Dates.endOfDay(monthStart.withDayOfMonth(
                            monthStart.lengthOfMonth())));
            return s;
        });
    }

    public List<Shift> myPendingInvitations() {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        List<ShiftStatus> st = new ArrayList<>();
        st.add(ShiftStatus.ASSIGNED);
        return Tx.read(c -> shiftDao.forCaregiverByStatus(c, cg, st, 20));
    }
}
