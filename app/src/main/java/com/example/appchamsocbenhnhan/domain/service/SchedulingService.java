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
import com.example.appchamsocbenhnhan.data.dao.CaregiverDao;
import com.example.appchamsocbenhnhan.data.dao.LeaveDao;
import com.example.appchamsocbenhnhan.data.dao.PreferenceDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.data.model.LeaveRequest;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SchedulingService {

    public static final int MAX_CA_MOT_NGAY = 300;

    private final ShiftDao shiftDao = new ShiftDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();
    private final PreferenceDao prefDao = new PreferenceDao();
    private final LeaveDao leaveDao = new LeaveDao();
    private final AvailabilityService availability = new AvailabilityService();
    private final com.example.appchamsocbenhnhan.data.dao.AvailabilityDao availabilityDao =
            new com.example.appchamsocbenhnhan.data.dao.AvailabilityDao();

    public List<CaregiverCandidate> candidatesFor(long shiftId) {
        Session.requireCoordinator();

        return Tx.read(c -> {
            Shift shift = shiftDao.byId(c, shiftId);
            if (shift == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }

            List<Caregiver> all = caregiverDao.assignableCandidates(c);
            List<CaregiverCandidate> out = new ArrayList<>();

            Map<Long, List<String>> thieuKyNang =
                    caregiverDao.missingSkillsForShiftAll(c, shiftId);
            Map<Long, ShiftDao.CaTrung> trungGio = shiftDao.conflictsForAll(
                    c, shift.startAt, shift.endAt, shiftId);
            Set<Long> conHanChungChi = caregiverDao.withValidCertificateAt(c, shift.startAt);
            Map<Long, Double> gioTrongNgay = shiftDao.assignedHoursOnDayAll(
                    c, shift.startAt.toLocalDate());
            Map<Long, Double> khoangNghi = shiftDao.shortestRestGapHoursAll(
                    c, shift.startAt, shift.endAt);
            Map<Long, PreferenceKind> danhDau = prefDao.kindsOfPatient(c, shift.patientId);
            Map<Long, LeaveRequest> nghiPhep = leaveDao.approvedCoveringAll(
                    c, shift.startAt.toLocalDate(), shift.endAt.toLocalDate());
            Set<Long> daKhaiGio = availabilityDao.withAnyWindow(c);
            Set<Long> trongGioDaKhai = shift.startAt.toLocalDate()
                    .equals(shift.endAt.toLocalDate())
                    ? availabilityDao.coveringAll(c, shift.startAt.toLocalDate(),
                            shift.startAt.toLocalTime(), shift.endAt.toLocalTime())
                    : java.util.Collections.<Long>emptySet();
            Map<Long, Integer> daLamCung =
                    prefDao.completedTogetherOfPatient(c, shift.patientId);

            for (Caregiver g : all) {
                CaregiverCandidate k = new CaregiverCandidate();
                k.caregiver = g;

                List<String> thieu = thieuKyNang.get(g.caregiverId);
                k.missingSkills = thieu != null ? thieu : new ArrayList<String>();
                k.hasAllSkills = k.missingSkills.isEmpty();

                ShiftDao.CaTrung conflict = trungGio.get(g.caregiverId);
                k.hasConflict = conflict != null;
                if (conflict != null) {
                    k.conflictDetail = "Đã có ca " + Dates.fmtRange(conflict.startAt, conflict.endAt)
                            + " ngày " + Dates.fmtDate(conflict.startAt.toLocalDate())
                            + " với " + conflict.patientName;
                }

                k.statusOk = g.status != null && g.status.canBeAssigned();

                k.certificateValid = conHanChungChi.contains(g.caregiverId);

                Double gio = gioTrongNgay.get(g.caregiverId);
                k.hoursThatDay = gio != null ? gio : 0;

                Double gap = khoangNghi.get(g.caregiverId);
                k.restTooShort = gap != null && gap < Rules.MIN_REST_HOURS_BETWEEN_SHIFTS;

                PreferenceKind pref = danhDau.get(g.caregiverId);
                k.blockedByPatient = pref == PreferenceKind.BLOCKED;
                k.preferredByPatient = pref == PreferenceKind.PREFERRED;

                LeaveRequest leave = nghiPhep.get(g.caregiverId);
                k.onApprovedLeave = leave != null;
                if (leave != null) {
                    k.leaveDetail = "Nghỉ phép đã duyệt " + Dates.fmtDate(leave.fromDate)
                            + " đến " + Dates.fmtDate(leave.toDate);
                }

                k.outsideDeclaredHours = daKhaiGio.contains(g.caregiverId)
                        && !trongGioDaKhai.contains(g.caregiverId);

                Integer soCa = daLamCung.get(g.caregiverId);
                k.completedWithPatient = soCa != null ? soCa : 0;

                out.add(k);
            }

            Collections.sort(out, new Comparator<CaregiverCandidate>() {
                @Override
                public int compare(CaregiverCandidate a, CaregiverCandidate b) {
                    if (a.isAssignable() != b.isAssignable()) {
                        return a.isAssignable() ? -1 : 1;
                    }
                    if (a.hasWarning() != b.hasWarning()) {
                        return a.hasWarning() ? 1 : -1;
                    }

                    if (a.preferredByPatient != b.preferredByPatient) {
                        return a.preferredByPatient ? -1 : 1;
                    }

                    if (a.completedWithPatient != b.completedWithPatient) {
                        return Integer.compare(b.completedWithPatient, a.completedWithPatient);
                    }
                    int byLoad = Double.compare(a.hoursThatDay, b.hoursThatDay);
                    if (byLoad != 0) {
                        return byLoad;
                    }
                    if (a.caregiver.hourlyRate != null && b.caregiver.hourlyRate != null) {
                        return a.caregiver.hourlyRate.compareTo(b.caregiver.hourlyRate);
                    }
                    return 0;
                }
            });
            return out;
        });
    }

    public void assign(long shiftId, long caregiverId) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Tx.writeVoid(c -> assignWithin(c, shiftId, caregiverId, actor));
    }

    public void assignWithin(Connection c, long shiftId, long caregiverId, long actor)
            throws SQLException {
        {
            Shift shift = shiftDao.byId(c, shiftId);
            if (shift == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            guardAssignable(c, shift);
            guardNotBlocked(c, shift, caregiverId);
            guardNotOnLeave(c, shift, caregiverId);

            Long previousCaregiverId = shiftDao.activeCaregiverId(c, shiftId);
            if (previousCaregiverId != null && previousCaregiverId == caregiverId) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Người này đang phụ trách ca. Không cần phân công lại.");
            }

            Sql.callVoid(c, "{call sp_assign_caregiver(?, ?, ?)}", shiftId, caregiverId, actor);

            String tenNguoiNhan = notifyAssigned(c, caregiverId, shift);

            if (previousCaregiverId != null) {
                notifyReplaced(c, previousCaregiverId, shift);
            }

            auditDao.log(c, actor, AuditDao.ASSIGN, "SHIFT", shiftId,
                    "Phân công cho " + (tenNguoiNhan != null
                            ? tenNguoiNhan : "người chăm sóc #" + caregiverId)
                  + (previousCaregiverId != null ? " (thay cho người phụ trách trước)" : ""));
        }
    }

    private String notifyAssigned(Connection c, long caregiverId, Shift shift)
            throws SQLException {

        final String[] hoTen = new String[1];
        Long userId = Sql.queryOne(c,
                "SELECT u.user_id, u.full_name FROM caregivers g "
              + "JOIN users u ON u.user_id = g.user_id WHERE g.caregiver_id = ?",
                rs -> {
                    hoTen[0] = rs.getString(2);
                    return rs.getLong(1);
                }, caregiverId);
        if (userId == null) {
            return null;
        }
        notifDao.push(c, userId,
                "Bạn có ca chăm sóc mới",
                "Ca " + Dates.fmtRange(shift.startAt, shift.endAt) + " ngày "
                        + Dates.fmtDate(shift.startAt.toLocalDate())
                        + " với " + shift.patientName + ". Vui lòng xác nhận để nhận ca.",
                NotificationDao.T_SHIFT_ASSIGNED, "SHIFT", shift.shiftId);
        return hoTen[0];
    }

    private void guardNotBlocked(Connection c, Shift shift, long caregiverId)
            throws SQLException {
        if (prefDao.kindOf(c, shift.patientId, caregiverId) == PreferenceKind.BLOCKED) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Người bệnh này đã được đánh dấu không phân công cho người chăm sóc "
                  + "đã chọn. Muốn phân công thì phải gỡ đánh dấu đó trước, "
                  + "và việc gỡ có ghi lại lý do.");
        }
    }

    private void guardNotOnLeave(Connection c, Shift shift, long caregiverId)
            throws SQLException {
        LeaveRequest leave = leaveDao.approvedCovering(c, caregiverId,
                shift.startAt.toLocalDate(), shift.endAt.toLocalDate());
        if (leave != null) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Người này đang có kỳ nghỉ đã duyệt từ " + Dates.fmtDate(leave.fromDate)
                  + " đến " + Dates.fmtDate(leave.toDate)
                  + ". Hãy chọn người khác, hoặc yêu cầu rút đơn nghỉ trước.");
        }
    }

    private void guardAssignable(Connection c, Shift shift) throws SQLException {
        if (shift.status == null) {
            throw new AppException(ErrorCode.UNEXPECTED, "Ca có trạng thái không hợp lệ.");
        }
        if (!shift.status.canAssign()) {
            if (shift.status == ShiftStatus.IN_PROGRESS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca đang được thực hiện nên không đổi người được. "
                      + "Nếu cần dừng, hãy liên hệ trực tiếp người đang làm.");
            }
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Ca đang ở trạng thái “" + shift.status.label()
                  + "” nên không phân công được.");
        }

        if (shift.endAt != null && shift.endAt.isBefore(ServerClock.now(c))) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Ca này đã kết thúc theo lịch. Không phân công cho ca đã qua.");
        }
    }

    private void notifyReplaced(Connection c, long previousCaregiverId, Shift shift)
            throws SQLException {
        Long userId = Sql.queryOne(c,
                "SELECT user_id FROM caregivers WHERE caregiver_id = ?",
                rs -> rs.getLong(1), previousCaregiverId);
        if (userId == null) {
            return;
        }
        notifDao.push(c, userId,
                "Bạn không còn phụ trách một ca",
                "Ca " + Dates.fmtRange(shift.startAt, shift.endAt) + " ngày "
                        + Dates.fmtDate(shift.startAt.toLocalDate())
                        + " với " + shift.patientName + " đã được chuyển cho người khác.",
                NotificationDao.T_SHIFT_REPLACED, "SHIFT", shift.shiftId);
    }

    public void unassign(long shiftId, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();
        String why = Validate.requiredMax(reason, 255, "lý do gỡ phân công");

        Tx.writeVoid(c -> {
            Shift shift = shiftDao.byId(c, shiftId);
            if (shift == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (shift.status == ShiftStatus.IN_PROGRESS || shift.status.isFinal()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca đang làm hoặc đã kết thúc thì không gỡ phân công được.");
            }
            Long cgId = shiftDao.activeCaregiverId(c, shiftId);
            if (cgId == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca này chưa có ai phụ trách.");
            }

            Sql.update(c,
                    "UPDATE shift_assignments SET is_active = 0, status = 'CANCELLED', "
                  + "reject_reason = ? WHERE shift_id = ? AND is_active = 1", why, shiftId);
            shiftDao.updateStatus(c, shiftId, ShiftStatus.CREATED);

            notifyReplaced(c, cgId, shift);
            auditDao.log(c, actor, AuditDao.CANCEL, "SHIFT_ASSIGNMENT", shiftId,
                    "Gỡ phân công: " + why);
        });
    }

    public void cancelShift(long shiftId, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();
        String why = Validate.requiredMax(reason, 255, "lý do huỷ ca");

        Tx.writeVoid(c -> {
            Shift shift = shiftDao.byId(c, shiftId);
            if (shift == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (!shift.status.canCancel()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca đã hoàn thành hoặc đã huỷ trước đó, không huỷ lại được.");
            }
            if (shift.status == ShiftStatus.IN_PROGRESS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca đang được thực hiện. Hãy đợi người chăm sóc kết thúc ca "
                      + "rồi mới xử lý, để không mất dữ liệu công việc đã làm.");
            }

            shiftDao.cancel(c, shiftId, why);
            Sql.update(c,
                    "UPDATE shift_assignments SET is_active = 0, status = 'CANCELLED' "
                  + "WHERE shift_id = ? AND is_active = 1", shiftId);

            if (shift.caregiverId != null) {
                notifyShiftCancelled(c, shift, why);
            }
            notifDao.pushToFamily(c, shift.patientId, "Ca chăm sóc đã bị huỷ",
                    Dates.friendlyDay(shift.startAt.toLocalDate()) + ", "
                            + Dates.fmtRange(shift.startAt, shift.endAt) + ". Lý do: " + why,
                    NotificationDao.T_SHIFT_CANCELLED, "SHIFT", shiftId);

            auditDao.log(c, actor, AuditDao.CANCEL, "SHIFT", shiftId, "Huỷ ca: " + why);
        });
    }

    private void notifyShiftCancelled(Connection c, Shift shift, String why) throws SQLException {
        Long userId = Sql.queryOne(c,
                "SELECT user_id FROM caregivers WHERE caregiver_id = ?",
                rs -> rs.getLong(1), shift.caregiverId);
        if (userId != null) {
            notifDao.push(c, userId, "Ca chăm sóc đã bị huỷ",
                    Dates.friendlyDay(shift.startAt.toLocalDate()) + ", "
                            + Dates.fmtRange(shift.startAt, shift.endAt)
                            + " với " + shift.patientName + ". Lý do: " + why,
                    NotificationDao.T_SHIFT_CANCELLED, "SHIFT", shift.shiftId);
        }
    }

    public void reschedule(long shiftId, LocalDateTime newStart, LocalDateTime newEnd) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.period(newStart, newEnd);
        guardShiftDuration(newStart, newEnd);

        Tx.writeVoid(c -> {
            Shift shift = shiftDao.byId(c, shiftId);
            if (shift == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (!shift.status.canReschedule()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca đang làm hoặc đã kết thúc thì không đổi giờ được.");
            }

            LocalDateTime muonNhat = ServerClock.now()
                    .minusMinutes(Rules.CHECK_IN_LATEST_MINUTES);
            if (newStart.isBefore(muonNhat)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Giờ mới đã quá xa trong quá khứ nên ca sẽ không bấm bắt đầu được "
                      + "nữa (chỉ cho bấm trong vòng " + Rules.CHECK_IN_LATEST_MINUTES
                      + " phút sau giờ bắt đầu). Nếu ca này đã không thực hiện, hãy huỷ ca "
                      + "kèm lý do thay vì dời giờ.");
            }

            Shift patientClash = shiftDao.findPatientOverlap(
                    c, shift.patientId, newStart, newEnd, shiftId);
            if (patientClash != null) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Người bệnh đã có ca khác trùng khung giờ này ("
                      + Dates.fmtRange(patientClash.startAt, patientClash.endAt) + ").");
            }

            if (shift.caregiverId != null) {
                Shift clash = shiftDao.findCaregiverConflict(
                        c, shift.caregiverId, newStart, newEnd, shiftId);
                if (clash != null) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            "Người đang phụ trách bận ở khung giờ mới: "
                          + Dates.fmtRange(clash.startAt, clash.endAt) + " ngày "
                          + Dates.fmtDate(clash.startAt.toLocalDate())
                          + ". Hãy gỡ phân công trước khi đổi giờ.");
                }
            }

            shiftDao.reschedule(c, shiftId, newStart, newEnd);
            auditDao.log(c, actor, AuditDao.UPDATE, "SHIFT", shiftId,
                    "Đổi giờ ca sang " + Dates.fmtDateTime(newStart)
                            + " – " + Dates.fmtTime(newEnd));
        });
    }

    public static class BulkResult {
        public int created;
        public final List<String> skipped = new ArrayList<>();

        public boolean hasSkipped() {
            return !skipped.isEmpty();
        }
    }

    public BulkResult generateShifts(long carePlanId, LocalDate from, LocalDate to,
                                     Set<DayOfWeek> weekdays, LocalTime startTime,
                                     LocalTime endTime, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Validate.dateRange(from, to);
        Validate.notNull(startTime, "giờ bắt đầu");
        Validate.notNull(endTime, "giờ kết thúc");
        if (weekdays == null || weekdays.isEmpty()) {
            throw Validate.error("Vui lòng chọn ít nhất một ngày trong tuần.");
        }
        if (!endTime.isAfter(startTime)) {
            throw Validate.error("Giờ kết thúc phải sau giờ bắt đầu. "
                    + "Ca qua đêm hiện chưa hỗ trợ, hãy tách thành hai ca.");
        }
        guardShiftDuration(from.atTime(startTime), from.atTime(endTime));

        int willCreate = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (weekdays.contains(d.getDayOfWeek())) {
                willCreate++;
            }
        }
        if (willCreate == 0) {
            throw Validate.business("Không có ngày nào trong khoảng đã chọn khớp với "
                    + "các thứ đã chọn.");
        }
        if (willCreate > Rules.MAX_BULK_SHIFTS) {
            throw Validate.business("Khoảng ngày này sẽ tạo " + willCreate + " ca, "
                    + "vượt mức an toàn " + Rules.MAX_BULK_SHIFTS + " ca một lần. "
                    + "Hãy chia thành nhiều đợt ngắn hơn.");
        }

        return Tx.write(c -> {
            Long patientId = Sql.queryOne(c,
                    "SELECT patient_id FROM care_plans WHERE care_plan_id = ?",
                    rs -> rs.getLong(1), carePlanId);
            if (patientId == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Kế hoạch chăm sóc không tồn tại.");
            }
            LocalDate planFrom = Sql.queryOne(c,
                    "SELECT effective_from FROM care_plans WHERE care_plan_id = ?",
                    rs -> Dates.toDate(rs.getDate(1)), carePlanId);
            LocalDate planTo = Sql.queryOne(c,
                    "SELECT effective_to FROM care_plans WHERE care_plan_id = ?",
                    rs -> Dates.toDate(rs.getDate(1)), carePlanId);

            BulkResult result = new BulkResult();

            for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                if (!weekdays.contains(d.getDayOfWeek())) {
                    continue;
                }
                if (planFrom != null && d.isBefore(planFrom)
                        || planTo != null && d.isAfter(planTo)) {
                    result.skipped.add(Dates.fmtDate(d) + ": ngoài thời hạn kế hoạch");
                    continue;
                }

                LocalDateTime s = d.atTime(startTime);
                LocalDateTime e = d.atTime(endTime);

                Shift clash = shiftDao.findPatientOverlap(c, patientId, s, e, null);
                if (clash != null) {
                    result.skipped.add(Dates.fmtDate(d) + ": đã có ca "
                            + Dates.fmtRange(clash.startAt, clash.endAt));
                    continue;
                }

                shiftDao.insert(c, carePlanId, patientId, s, e, note, actor);
                result.created++;
            }

            auditDao.log(c, actor, AuditDao.CREATE, "SHIFT", carePlanId,
                    "Sinh " + result.created + " ca từ kế hoạch #" + carePlanId);
            return result;
        });
    }

    public long createSingleShift(long carePlanId, LocalDateTime start, LocalDateTime end,
                                  String note) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.period(start, end);
        guardShiftDuration(start, end);

        return Tx.write(c -> {
            Long patientId = Sql.queryOne(c,
                    "SELECT patient_id FROM care_plans WHERE care_plan_id = ?",
                    rs -> rs.getLong(1), carePlanId);
            if (patientId == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Kế hoạch chăm sóc không tồn tại.");
            }
            Shift clash = shiftDao.findPatientOverlap(c, patientId, start, end, null);
            if (clash != null) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Người bệnh đã có ca " + Dates.fmtRange(clash.startAt, clash.endAt)
                      + " trùng khung giờ này.");
            }
            long id = shiftDao.insert(c, carePlanId, patientId, start, end, note, actor);
            auditDao.log(c, actor, AuditDao.CREATE, "SHIFT", id, "Tạo ca lẻ");
            return id;
        });
    }

    private void guardShiftDuration(LocalDateTime start, LocalDateTime end) {
        long minutes = java.time.Duration.between(start, end).toMinutes();
        if (minutes < Rules.MIN_SHIFT_MINUTES) {
            throw Validate.error("Ca quá ngắn. Tối thiểu "
                    + Rules.MIN_SHIFT_MINUTES + " phút.");
        }
        if (minutes > Rules.MAX_SHIFT_HOURS * 60L) {
            throw Validate.error("Ca dài quá " + Rules.MAX_SHIFT_HOURS
                    + " giờ. Hãy tách thành nhiều ca để người chăm sóc có thời gian nghỉ.");
        }
    }

    public List<Shift> scheduleForDay(LocalDate day, boolean onlyUnassigned) {
        return scheduleForDay(day, onlyUnassigned, false);
    }

    public List<Shift> scheduleForDay(LocalDate day, boolean onlyUnassigned,
                                      boolean chiDangThucHien) {
        Session.requireCoordinator();

        return Tx.read(c -> shiftDao.byDay(c, day, onlyUnassigned,
                chiDangThucHien ? ShiftStatus.IN_PROGRESS : null, MAX_CA_MOT_NGAY));
    }

    public Shift shiftDetail(long shiftId) {
        return Tx.read(c -> {
            Access.requireShift(c, shiftId);
            return shiftDao.byId(c, shiftId);
        });
    }
}
