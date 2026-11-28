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
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.LeaveRequest;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.LeaveStatus;
import com.example.appchamsocbenhnhan.domain.model.LeaveType;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;

import java.time.LocalDate;
import java.util.List;

public class LeaveService {

    private final LeaveDao dao = new LeaveDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();

    public LeaveRequest byId(long leaveId) {
        return Tx.read(c -> {
            LeaveRequest l = dao.byId(c, leaveId);
            if (l == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Đơn xin nghỉ không tồn tại.");
            }
            requireCanView(l.caregiverId);
            return l;
        });
    }

    public List<LeaveRequest> myRequests(int limit) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> dao.forCaregiver(c, cg, limit));
    }

    public List<LeaveRequest> pending(int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.pending(c, limit));
    }

    public List<LeaveRequest> list(LeaveStatus status, int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.byStatus(c, status, limit));
    }

    public int countPending() {
        Session.requireCoordinator();
        return Tx.read(dao::countPending);
    }

    public long request(LocalDate from, LocalDate to, LeaveType type, String reason) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Validate.notNull(type, "loại nghỉ");
        Validate.dateRange(from, to);
        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do xin nghỉ");

        LocalDate today = ServerClock.today();
        if (from.isBefore(today)) {
            if (!type.allowBackdating()) {
                throw Validate.business("Nghỉ loại “" + type.label() + "” phải xin trước. "
                        + "Nếu là nghỉ ốm hoặc việc đột xuất, hãy chọn đúng loại đó.");
            }
            long daysBack = today.toEpochDay() - from.toEpochDay();
            if (daysBack > Rules.LEAVE_MAX_BACKDATE_DAYS) {
                throw Validate.business("Chỉ khai bù được trong vòng "
                        + Rules.LEAVE_MAX_BACKDATE_DAYS + " ngày. "
                        + "Ngày bắt đầu bạn chọn đã qua " + daysBack + " ngày. "
                        + "Hãy liên hệ điều phối viên để xử lý riêng.");
            }
        }

        int days = (int) (to.toEpochDay() - from.toEpochDay()) + 1;
        if (days > Rules.LEAVE_MAX_DAYS) {
            throw Validate.business("Một đơn xin nghỉ tối đa " + Rules.LEAVE_MAX_DAYS
                    + " ngày, đơn này là " + days + " ngày. "
                    + "Nghỉ dài hơn cần xử lý bằng thủ tục nhân sự riêng.");
        }

        return Tx.write(c -> {
            Caregiver g = caregiverDao.byId(c, cg);
            if (g != null && g.status == CaregiverStatus.INACTIVE) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hồ sơ đã ngừng làm việc nên không nộp đơn được.");
            }

            List<LeaveRequest> clash = dao.overlapping(c, cg, from, to, 0L);
            if (!clash.isEmpty()) {
                LeaveRequest k = clash.get(0);
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Bạn đã có đơn " + k.status.label().toLowerCase(java.util.Locale.ROOT)
                      + " cho khoảng " + Dates.fmtDate(k.fromDate) + " đến "
                      + Dates.fmtDate(k.toDate) + ". Hãy rút đơn cũ trước khi nộp đơn mới.");
            }

            long id = dao.insert(c, cg, from, to, type, why, actor);

            notifDao.pushToCoordinators(c,
                    "Có đơn xin nghỉ mới",
                    (g != null && g.fullName != null ? g.fullName : "Một người chăm sóc")
                        + " xin nghỉ " + Dates.fmtDate(from) + " đến " + Dates.fmtDate(to)
                        + " (" + type.label().toLowerCase(java.util.Locale.ROOT) + ").",
                    NotificationDao.T_LEAVE_REQUESTED, "LEAVE", id);

            auditDao.log(c, actor, AuditDao.CREATE, "LEAVE", id,
                    "Xin nghỉ " + Dates.fmtDate(from) + " đến " + Dates.fmtDate(to));
            return id;
        });
    }

    public void decide(long leaveId, LeaveStatus to, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();

        if (to != LeaveStatus.APPROVED && to != LeaveStatus.REJECTED) {
            throw Validate.error("Chỉ duyệt hoặc từ chối được ở bước này.");
        }
        String cleanNote = Validate.maxLength(Validate.clean(note), 500, "ghi chú quyết định");
        if (to == LeaveStatus.REJECTED
                && (cleanNote == null || cleanNote.length() < Rules.MIN_REASON_LENGTH)) {
            throw Validate.error("Từ chối phải nêu lý do rõ ràng (ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự) để người xin biết đường xử lý.");
        }

        Tx.writeVoid(c -> {
            LeaveRequest l = dao.byId(c, leaveId);
            if (l == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Đơn xin nghỉ không tồn tại.");
            }
            if (l.status != LeaveStatus.PENDING) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn này đã ở trạng thái “" + l.status.label() + "”, không xử lý lại được.");
            }
            if (!l.status.canMoveTo(to)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Không chuyển từ “" + l.status.label() + "” sang “" + to.label() + "” được.");
            }

            Long myCg = Session.user().caregiverId;
            if (myCg != null && myCg == l.caregiverId) {
                throw new AppException(ErrorCode.PERMISSION,
                        "Không tự duyệt đơn nghỉ của chính mình. "
                      + "Hãy nhờ một điều phối viên khác duyệt.");
            }

            if (to == LeaveStatus.APPROVED) {
                guardNoShiftsInPeriod(c, l);
            }

            if (dao.decide(c, leaveId, to, actor, cleanNote) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn vừa được người khác xử lý. Hãy mở lại danh sách.");
            }

            long cgUserId = Sql.queryLong(c,
                    "SELECT user_id FROM caregivers WHERE caregiver_id = ?", l.caregiverId);
            notifDao.push(c, cgUserId,
                    to == LeaveStatus.APPROVED ? "Đơn xin nghỉ đã được duyệt"
                                               : "Đơn xin nghỉ không được duyệt",
                    "Kỳ nghỉ " + Dates.fmtDate(l.fromDate) + " đến " + Dates.fmtDate(l.toDate)
                        + (cleanNote != null && !cleanNote.isEmpty() ? ". " + cleanNote : "."),
                    to == LeaveStatus.APPROVED ? NotificationDao.T_LEAVE_APPROVED
                                               : NotificationDao.T_LEAVE_REJECTED,
                    "LEAVE", leaveId);

            auditDao.log(c, actor,
                    to == LeaveStatus.APPROVED ? AuditDao.APPROVE : AuditDao.REJECT,
                    "LEAVE", leaveId,
                    (to == LeaveStatus.APPROVED ? "Duyệt" : "Từ chối") + " đơn nghỉ của "
                        + l.caregiverName);
        });
    }

    private void guardNoShiftsInPeriod(java.sql.Connection c, LeaveRequest l)
            throws java.sql.SQLException {
        long count = Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "AND a.status IN ('PENDING','ACCEPTED') "
              + "AND s.status IN ('ASSIGNED','ACCEPTED','IN_PROGRESS') "
              + "AND CAST(s.start_datetime AS DATE) BETWEEN ? AND ?",
                l.caregiverId, Dates.toSql(l.fromDate), Dates.toSql(l.toDate));

        if (count == 0) {
            return;
        }

        String firstDay = Sql.queryOne(c,
                "SELECT TOP (1) CONVERT(VARCHAR(10), s.start_datetime, 103) FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "AND a.status IN ('PENDING','ACCEPTED') "
              + "AND s.status IN ('ASSIGNED','ACCEPTED','IN_PROGRESS') "
              + "AND CAST(s.start_datetime AS DATE) BETWEEN ? AND ? "
              + "ORDER BY s.start_datetime",
                rs -> rs.getString(1),
                l.caregiverId, Dates.toSql(l.fromDate), Dates.toSql(l.toDate));

        throw new AppException(ErrorCode.BUSINESS_RULE,
                l.caregiverName + " còn " + count + " ca chưa kết thúc trong khoảng nghỉ này"
              + (firstDay != null ? ", sớm nhất là ngày " + firstDay : "")
              + ". Hãy phân công lại những ca đó cho người khác rồi mới duyệt, "
              + "nếu không đến ngày sẽ không có ai tới nhà người bệnh.");
    }

    public void cancel(long leaveId, String note) {
        long actor = Session.userId();
        String cleanNote = Validate.maxLength(Validate.clean(note), 500, "lý do rút đơn");

        Tx.writeVoid(c -> {
            LeaveRequest l = dao.byId(c, leaveId);
            if (l == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Đơn xin nghỉ không tồn tại.");
            }
            requireOwnerOrCoordinator(l.caregiverId);

            if (l.status.isFinal()) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn này đã ở trạng thái “" + l.status.label() + "”.");
            }
            if (!l.status.canMoveTo(LeaveStatus.CANCELLED)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Đơn ở trạng thái “" + l.status.label() + "” không rút được.");
            }
            if (l.status == LeaveStatus.APPROVED && l.hasStarted()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Kỳ nghỉ đã bắt đầu từ ngày " + Dates.fmtDate(l.fromDate)
                      + " nên không rút được nữa. Hãy báo điều phối viên nếu bạn đi làm lại sớm.");
            }

            if (dao.cancel(c, leaveId, actor, cleanNote) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn vừa được xử lý ở nơi khác. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.CANCEL, "LEAVE", leaveId,
                    "Rút đơn nghỉ " + Dates.fmtDate(l.fromDate) + " đến "
                  + Dates.fmtDate(l.toDate));
        });
    }

    public LeaveRequest approvedLeaveFor(java.sql.Connection c, long caregiverId,
                                         LocalDate from, LocalDate to)
            throws java.sql.SQLException {
        return dao.approvedCovering(c, caregiverId, from, to);
    }

    private static void requireCanView(long caregiverId) {
        com.example.appchamsocbenhnhan.data.model.SessionUser u = Session.user();
        if (u.hasRole(RoleCode.ADMIN) || u.hasRole(RoleCode.COORDINATOR)) {
            return;
        }
        Session.requireCaregiver();
        if (Session.caregiverId() != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION, "Bạn chỉ xem được đơn của chính mình.");
        }
    }

    private static void requireOwnerOrCoordinator(long caregiverId) {
        com.example.appchamsocbenhnhan.data.model.SessionUser u = Session.user();
        if (u.hasRole(RoleCode.ADMIN) || u.hasRole(RoleCode.COORDINATOR)) {
            return;
        }
        Session.requireCaregiver();
        if (Session.caregiverId() != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION, "Bạn chỉ rút được đơn của chính mình.");
        }
    }
}
