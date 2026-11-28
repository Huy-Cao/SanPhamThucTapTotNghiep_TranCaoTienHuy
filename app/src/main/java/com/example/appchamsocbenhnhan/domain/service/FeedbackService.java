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
import com.example.appchamsocbenhnhan.data.dao.FeedbackDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.CaregiverRating;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.ShiftFeedback;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.FeedbackStatus;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

public class FeedbackService {

    private final FeedbackDao dao = new FeedbackDao();
    private final ShiftDao shiftDao = new ShiftDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();

    public long submit(long shiftId, int rating, String comment) {
        Session.requireFamily();
        long actor = Session.userId();

        if (rating < 1 || rating > 5) {
            throw Validate.error("Điểm đánh giá phải từ 1 đến 5 sao.");
        }
        String cleanComment = Validate.maxLength(Validate.clean(comment), 1000, "nhận xét");
        if (rating <= 3 && (cleanComment == null || cleanComment.trim().isEmpty())) {
            throw Validate.error("Đánh giá từ 3 sao trở xuống cần vài dòng nhận xét. "
                    + "Không có lời giải thích thì điều phối viên không biết phải "
                    + "xử lý điều gì cho bạn.");
        }

        return Tx.write(c -> {
            Shift s = requireViewableCompletedShift(c, shiftId, actor);

            long daysSince = Duration.between(s.startAt, ServerClock.now(c)).toDays();
            if (daysSince > Rules.FEEDBACK_WINDOW_DAYS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca này diễn ra ngày " + Dates.fmtDate(s.startAt.toLocalDate())
                      + ", đã quá " + Rules.FEEDBACK_WINDOW_DAYS
                      + " ngày nên không đánh giá được nữa. "
                      + "Nếu có vấn đề, hãy liên hệ điều phối viên.");
            }

            if (dao.forShiftAndUser(c, shiftId, actor) != null) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Bạn đã đánh giá ca này rồi. Có thể sửa lại trong vòng "
                      + Rules.FEEDBACK_EDIT_HOURS + " giờ nếu điều phối viên chưa tiếp nhận.");
            }

            long id = dao.insert(c, shiftId, actor, rating, cleanComment);

            if (rating <= 2) {
                notifDao.pushToCoordinators(c,
                        "Đánh giá thấp cần xem",
                        s.patientName + " — ca ngày "
                            + Dates.fmtDate(s.startAt.toLocalDate()) + " được chấm "
                            + rating + " sao. " + cleanComment,
                        NotificationDao.T_FEEDBACK, "SHIFT", shiftId);
            }

            auditDao.log(c, actor, AuditDao.CREATE, "FEEDBACK", id,
                    "Người nhà đánh giá ca ngày "
                  + Dates.fmtDate(s.startAt.toLocalDate()) + ": " + rating + " sao");
            return id;
        });
    }

    public void update(long feedbackId, int rating, String comment) {
        Session.requireFamily();
        long actor = Session.userId();

        if (rating < 1 || rating > 5) {
            throw Validate.error("Điểm đánh giá phải từ 1 đến 5 sao.");
        }
        String cleanComment = Validate.maxLength(Validate.clean(comment), 1000, "nhận xét");
        if (rating <= 3 && (cleanComment == null || cleanComment.trim().isEmpty())) {
            throw Validate.error("Đánh giá từ 3 sao trở xuống cần vài dòng nhận xét.");
        }

        Tx.writeVoid(c -> {
            ShiftFeedback f = dao.byId(c, feedbackId);
            if (f == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Đánh giá không tồn tại.");
            }
            if (f.ratedBy != actor) {
                throw new AppException(ErrorCode.PERMISSION,
                        "Bạn chỉ sửa được đánh giá của chính mình.");
            }
            if (f.status != FeedbackStatus.NEW) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Điều phối viên đã tiếp nhận đánh giá này nên không sửa được nữa.");
            }
            long hours = Duration.between(f.createdAt, ServerClock.now(c)).toHours();
            if (hours > Rules.FEEDBACK_EDIT_HOURS) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Đã quá " + Rules.FEEDBACK_EDIT_HOURS
                      + " giờ kể từ lúc gửi nên không sửa được nữa.");
            }
            if (dao.update(c, feedbackId, rating, cleanComment) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đánh giá vừa được tiếp nhận ở nơi khác. Hãy mở lại.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "FEEDBACK", feedbackId,
                    "Sửa đánh giá thành " + rating + " sao");
        });
    }

    public ShiftFeedback myFeedbackFor(long shiftId) {
        Session.requireFamily();
        long actor = Session.userId();
        return Tx.read(c -> {
            ShiftFeedback f = dao.forShiftAndUser(c, shiftId, actor);
            if (f == null) {
                return null;
            }
            if (f.status != FeedbackStatus.NEW) {
                f.editable = false;
                f.notEditableReason = "Điều phối viên đã tiếp nhận đánh giá này "
                        + "nên không sửa được nữa.";
                return f;
            }
            long gio = Duration.between(f.createdAt, ServerClock.now(c)).toHours();
            if (gio > Rules.FEEDBACK_EDIT_HOURS) {
                f.editable = false;
                f.notEditableReason = "Đã quá " + Rules.FEEDBACK_EDIT_HOURS
                        + " giờ kể từ lúc gửi nên không sửa được nữa.";
                return f;
            }
            f.editable = true;
            return f;
        });
    }

    public List<ShiftFeedback> needingAttention(int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.needingAttention(c, limit));
    }

    public List<ShiftFeedback> list(FeedbackStatus status, int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.byStatus(c, status, limit));
    }

    public void handle(long feedbackId, FeedbackStatus to, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();

        if (to == null || to == FeedbackStatus.NEW) {
            throw Validate.error("Chỉ chuyển sang đã tiếp nhận hoặc đã xử lý.");
        }
        String cleanNote = Validate.maxLength(Validate.clean(note), 1000, "ghi chú xử lý");
        if (to == FeedbackStatus.RESOLVED
                && (cleanNote == null || cleanNote.length() < Rules.MIN_REASON_LENGTH)) {
            throw Validate.error("Đánh dấu đã xử lý thì phải ghi rõ đã làm gì, "
                    + "ít nhất " + Rules.MIN_REASON_LENGTH + " ký tự.");
        }

        Tx.writeVoid(c -> {
            ShiftFeedback f = dao.byId(c, feedbackId);
            if (f == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Đánh giá không tồn tại.");
            }
            if (f.status == null || !f.status.canMoveTo(to)) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đánh giá đang ở trạng thái “"
                      + (f.status == null ? "không rõ" : f.status.label())
                      + "” nên không chuyển sang “" + to.label() + "” được.");
            }
            if (dao.handle(c, feedbackId, to, actor, cleanNote) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đánh giá vừa được người khác xử lý. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "FEEDBACK", feedbackId,
                    "Chuyển đánh giá sang “" + to.label() + "”");
        });
    }

    public CaregiverRating ratingOf(long caregiverId) {
        requireSelfOrCoordinator(caregiverId);
        return Tx.read(c -> dao.ratingOf(c, caregiverId));
    }

    public List<ShiftFeedback> feedbackFor(long caregiverId, int limit) {
        requireSelfOrCoordinator(caregiverId);
        return Tx.read(c -> dao.forCaregiver(c, caregiverId, limit));
    }

    private Shift requireViewableCompletedShift(java.sql.Connection c, long shiftId,
                                                long userId) throws java.sql.SQLException {
        Shift s = shiftDao.byId(c, shiftId);
        if (s == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
        }
        if (s.status != ShiftStatus.COMPLETED) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Chỉ đánh giá được ca đã hoàn thành. Ca này đang ở trạng thái “"
                  + s.status.label() + "”.");
        }
        boolean linked = Sql.exists(c,
                "SELECT 1 FROM patient_contacts WHERE patient_id = ? AND user_id = ? "
              + "AND can_view_care = 1", s.patientId, userId);
        if (!linked) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Bạn chỉ đánh giá được ca của người thân đã liên kết.");
        }
        return s;
    }

    private static void requireSelfOrCoordinator(long caregiverId) {
        com.example.appchamsocbenhnhan.data.model.SessionUser u = Session.user();
        if (u.hasRole(RoleCode.ADMIN) || u.hasRole(RoleCode.COORDINATOR)) {
            return;
        }
        Session.requireCaregiver();
        if (Session.caregiverId() != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Bạn chỉ xem được đánh giá về chính mình.");
        }
    }
}
