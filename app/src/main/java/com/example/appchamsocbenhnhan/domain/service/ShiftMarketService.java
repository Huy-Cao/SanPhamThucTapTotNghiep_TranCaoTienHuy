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
import com.example.appchamsocbenhnhan.data.dao.ClaimDao;
import com.example.appchamsocbenhnhan.data.dao.LeaveDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.PreferenceDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.LeaveRequest;
import com.example.appchamsocbenhnhan.data.model.OpenShift;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.ShiftClaim;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.ClaimStatus;
import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ShiftMarketService {

    private final ClaimDao dao = new ClaimDao();
    private final ShiftDao shiftDao = new ShiftDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();
    private final PreferenceDao prefDao = new PreferenceDao();
    private final LeaveDao leaveDao = new LeaveDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();
    private final SchedulingService scheduling = new SchedulingService();

    public List<OpenShift> openShiftsForMe(int limit) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();

        return Tx.read(c -> {
            Caregiver g = caregiverDao.byId(c, cg);
            if (g == null || g.status == null || !g.status.canBeAssigned()) {

                return new ArrayList<OpenShift>();
            }
            return dao.openShiftsFor(c, cg, limit);
        });
    }

    public List<ShiftClaim> myClaims(int limit) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> dao.forCaregiver(c, cg, limit));
    }

    public long claim(long shiftId, String note) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();
        String cleanNote = Validate.maxLength(Validate.clean(note), 255, "ghi chú");

        return Tx.write(c -> {
            Shift s = shiftDao.byId(c, shiftId);
            if (s == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (s.status != ShiftStatus.CREATED) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Ca này không còn trống, đang ở trạng thái “" + s.status.label() + "”.");
            }
            if (s.startAt != null && !s.startAt.isAfter(ServerClock.now(c))) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca này đã tới giờ bắt đầu nên không nhận đơn nữa.");
            }
            if (dao.hasPending(c, shiftId, cg)) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Bạn đã nộp đơn cho ca này rồi, đang chờ điều phối viên duyệt.");
            }
            int pending = dao.countPendingOf(c, cg);
            if (pending >= Rules.MAX_PENDING_CLAIMS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Bạn đang có " + pending + " đơn chờ duyệt, đã đạt mức tối đa "
                      + Rules.MAX_PENDING_CLAIMS + ". Hãy rút bớt đơn cũ trước.");
            }

            String why = ineligibleReason(c, cg, shiftId, s.patientId, s.startAt, s.endAt);
            if (why != null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, why);
            }

            long id = dao.insert(c, shiftId, cg, cleanNote);

            Caregiver g = caregiverDao.byId(c, cg);
            notifDao.pushToCoordinators(c,
                    "Có người xin nhận ca trống",
                    (g != null && g.fullName != null ? g.fullName : "Một người chăm sóc")
                        + " xin nhận ca " + Dates.fmtRange(s.startAt, s.endAt)
                        + " ngày " + Dates.fmtDate(s.startAt.toLocalDate())
                        + " với " + s.patientName + ".",
                    NotificationDao.T_CLAIM_SUBMITTED, "SHIFT", shiftId);

            auditDao.log(c, actor, AuditDao.CREATE, "SHIFT_CLAIM", id,
                    "Xin nhận ca trống ngày " + Dates.fmtDate(s.startAt.toLocalDate()));
            return id;
        });
    }

    public void withdraw(long claimId) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            ShiftClaim k = dao.byId(c, claimId);
            if (k == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Đơn không tồn tại.");
            }
            if (k.caregiverId != cg) {
                throw new AppException(ErrorCode.PERMISSION,
                        "Bạn chỉ rút được đơn của chính mình.");
            }
            if (k.status != ClaimStatus.PENDING) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn này đã ở trạng thái “" + k.status.label() + "”.");
            }
            if (dao.withdraw(c, claimId, cg) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn vừa được xử lý ở nơi khác. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.CANCEL, "SHIFT_CLAIM", claimId, "Rút đơn xin nhận ca");
        });
    }

    public List<ShiftClaim> pendingClaims(int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.allPending(c, limit));
    }

    public List<ShiftClaim> claimsForShift(long shiftId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.pendingForShift(c, shiftId));
    }

    public void approve(long claimId, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();
        String cleanNote = Validate.maxLength(Validate.clean(note), 500, "ghi chú");

        Tx.writeVoid(c -> {
            ShiftClaim k = loadPendingClaim(c, claimId);

            Long myCg = Session.user().caregiverId;
            if (myCg != null && myCg == k.caregiverId) {
                throw new AppException(ErrorCode.PERMISSION,
                        "Không tự duyệt đơn xin ca của chính mình. "
                      + "Hãy nhờ một điều phối viên khác duyệt.");
            }

            Shift s = shiftDao.byId(c, k.shiftId);
            if (s == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
            }
            if (s.status != ShiftStatus.CREATED) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Ca này đã có người hoặc đã đổi trạng thái thành “"
                      + s.status.label() + "”. Đơn không còn duyệt được.");
            }

            String why = ineligibleReason(c, k.caregiverId, k.shiftId, s.patientId,
                    s.startAt, s.endAt);
            if (why != null) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Không duyệt được: " + why);
            }

            if (dao.decide(c, claimId, ClaimStatus.APPROVED, actor, cleanNote) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn vừa được người khác xử lý. Hãy mở lại danh sách.");
            }

            scheduling.assignWithin(c, k.shiftId, k.caregiverId, actor);
            dao.closeOthers(c, k.shiftId, claimId, actor);

            notifyLosers(c, k.shiftId, claimId, s);

            auditDao.log(c, actor, AuditDao.APPROVE, "SHIFT_CLAIM", claimId,
                    "Duyệt đơn xin ca của " + k.caregiverName);
        });
    }

    public void reject(long claimId, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do từ chối");
        if (why.length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do từ chối phải rõ ràng, ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự.");
        }

        Tx.writeVoid(c -> {
            ShiftClaim k = loadPendingClaim(c, claimId);
            if (dao.decide(c, claimId, ClaimStatus.REJECTED, actor, why) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đơn vừa được người khác xử lý. Hãy mở lại danh sách.");
            }
            long userId = Sql.queryLong(c,
                    "SELECT user_id FROM caregivers WHERE caregiver_id = ?", k.caregiverId);
            notifDao.push(c, userId,
                    "Đơn xin nhận ca không được duyệt",
                    "Ca ngày " + Dates.fmtDate(k.shiftStart.toLocalDate()) + ": " + why,
                    NotificationDao.T_CLAIM_REJECTED, "SHIFT", k.shiftId);
            auditDao.log(c, actor, AuditDao.REJECT, "SHIFT_CLAIM", claimId,
                    "Từ chối đơn xin ca của " + k.caregiverName);
        });
    }

    private ShiftClaim loadPendingClaim(Connection c, long claimId) throws SQLException {
        ShiftClaim k = dao.byId(c, claimId);
        if (k == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Đơn không tồn tại.");
        }
        if (k.status != ClaimStatus.PENDING) {
            throw new AppException(ErrorCode.CONFLICT,
                    "Đơn này đã ở trạng thái “" + k.status.label() + "”, không xử lý lại được.");
        }
        return k;
    }

    private String ineligibleReason(Connection c, long caregiverId, long shiftId, long patientId,
                                    LocalDateTime start, LocalDateTime end) throws SQLException {
        Caregiver g = caregiverDao.byId(c, caregiverId);
        if (g == null) {
            return "Hồ sơ người chăm sóc không tồn tại.";
        }
        if (g.status == null || !g.status.canBeAssigned()) {
            return "Trạng thái làm việc hiện tại (" + (g.status == null ? "không rõ"
                    : g.status.label().toLowerCase(java.util.Locale.ROOT))
                 + ") không nhận ca được.";
        }

        List<String> missing = caregiverDao.missingSkillsForShift(c, caregiverId, shiftId);
        if (!missing.isEmpty()) {
            return "Thiếu kỹ năng bắt buộc của dịch vụ: " + String.join(", ", missing) + ".";
        }

        Shift conflict = shiftDao.findCaregiverConflict(c, caregiverId, start, end, shiftId);
        if (conflict != null) {
            return "Trùng giờ với ca " + Dates.fmtRange(conflict.startAt, conflict.endAt)
                 + " ngày " + Dates.fmtDate(conflict.startAt.toLocalDate()) + ".";
        }

        LeaveRequest leave = leaveDao.approvedCovering(c, caregiverId,
                start.toLocalDate(), end.toLocalDate());
        if (leave != null) {
            return "Đang trong kỳ nghỉ đã duyệt từ " + Dates.fmtDate(leave.fromDate)
                 + " đến " + Dates.fmtDate(leave.toDate) + ".";
        }

        if (prefDao.kindOf(c, patientId, caregiverId) == PreferenceKind.BLOCKED) {
            return "Người bệnh này đã được đánh dấu không phân công cho bạn.";
        }
        return null;
    }

    private void notifyLosers(Connection c, long shiftId, long approvedClaimId, Shift s)
            throws SQLException {
        List<Long> userIds = Sql.query(c,
                "SELECT g.user_id FROM shift_claims k "
              + "JOIN caregivers g ON g.caregiver_id = k.caregiver_id "
              + "WHERE k.shift_id = ? AND k.claim_id <> ? AND k.status = 'LOST' "
              + "AND k.decided_at >= DATEADD(MINUTE, -1, SYSDATETIME())",
                rs -> rs.getLong(1), shiftId, approvedClaimId);

        for (Long uid : userIds) {
            notifDao.push(c, uid,
                    "Ca bạn xin đã có người khác nhận",
                    "Ca ngày " + Dates.fmtDate(s.startAt.toLocalDate()) + " "
                        + Dates.fmtRange(s.startAt, s.endAt)
                        + " đã được giao cho người khác. Cảm ơn bạn đã đăng ký.",
                    NotificationDao.T_CLAIM_LOST, "SHIFT", shiftId);
        }
    }
}
