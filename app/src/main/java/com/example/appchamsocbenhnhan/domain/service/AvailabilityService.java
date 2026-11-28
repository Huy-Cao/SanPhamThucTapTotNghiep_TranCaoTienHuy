package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.AvailabilityDao;
import com.example.appchamsocbenhnhan.data.dao.CaregiverDao;
import com.example.appchamsocbenhnhan.data.model.Availability;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public class AvailabilityService {

    private final AvailabilityDao dao = new AvailabilityDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();
    private final AuditDao auditDao = new AuditDao();

    public List<Availability> windowsOf(long caregiverId) {
        requireSelfOrCoordinator(caregiverId);
        return Tx.read(c -> dao.openWindows(c, caregiverId));
    }

    public List<Availability> myWindows() {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> dao.openWindows(c, cg));
    }

    public List<Availability> historyOf(long caregiverId) {
        requireSelfOrCoordinator(caregiverId);
        return Tx.read(c -> dao.history(c, caregiverId));
    }

    public long addWindow(long caregiverId, DayOfWeek day, LocalTime start, LocalTime end,
                          LocalDate effectiveFrom, String note) {
        requireSelfOrAdmin(caregiverId);
        long actor = Session.userId();

        Validate.notNull(day, "thứ trong tuần");
        Validate.notNull(start, "giờ bắt đầu");
        Validate.notNull(end, "giờ kết thúc");
        Validate.notNull(effectiveFrom, "ngày bắt đầu áp dụng");
        String cleanNote = Validate.maxLength(Validate.clean(note), 255, "ghi chú");

        if (!end.isAfter(start)) {
            throw Validate.error("Giờ kết thúc phải sau giờ bắt đầu. "
                    + "Khung giờ qua đêm chưa hỗ trợ, hãy tách thành hai khung.");
        }
        if (effectiveFrom.isBefore(LocalDate.now())) {
            throw Validate.business("Ngày bắt đầu áp dụng không được nằm trong quá khứ. "
                    + "Lịch rảnh chỉ có ý nghĩa cho những ngày sắp tới.");
        }

        return Tx.write(c -> {
            Caregiver g = caregiverDao.byId(c, caregiverId);
            if (g == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ người chăm sóc không tồn tại.");
            }
            if (g.status == CaregiverStatus.INACTIVE) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hồ sơ này đã ngừng làm việc nên không khai lịch rảnh được.");
            }

            List<Availability> same = dao.openOnWeekday(c, caregiverId, day.getValue(), 0L);
            for (Availability a : same) {
                if (overlaps(start, end, a.startTime, a.endTime)) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            "Khung giờ này chồng lên khung đã khai "
                          + Dates.weekdayVi(nextDateOf(day)) + " "
                          + a.startTime + " đến " + a.endTime
                          + ". Hãy đóng khung cũ trước, hoặc chọn giờ khác.");
                }
            }

            long id = dao.insert(c, caregiverId, day.getValue(), start, end,
                    effectiveFrom, cleanNote, actor);
            auditDao.log(c, actor, AuditDao.CREATE, "AVAILABILITY", id,
                    "Khai lịch rảnh " + Dates.weekdayVi(nextDateOf(day))
                  + " " + start + " đến " + end);
            return id;
        });
    }

    public void closeWindow(long availabilityId, LocalDate effectiveTo) {
        long actor = Session.userId();
        Validate.notNull(effectiveTo, "ngày kết thúc áp dụng");

        if (effectiveTo.isBefore(LocalDate.now())) {
            throw Validate.business("Ngày kết thúc không được nằm trong quá khứ. "
                    + "Đóng lùi về trước sẽ xoá dấu vết của khai báo đã từng có hiệu lực.");
        }

        Tx.writeVoid(c -> {
            Availability a = dao.byId(c, availabilityId);
            if (a == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Khung giờ không tồn tại.");
            }
            if (!a.isOpen()) {
                throw new AppException(ErrorCode.CONFLICT, "Khung giờ này đã đóng rồi.");
            }
            requireSelfOrAdmin(a.caregiverId);
            if (effectiveTo.isBefore(a.effectiveFrom)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ngày kết thúc phải từ ngày bắt đầu áp dụng trở đi.");
            }

            if (dao.close(c, availabilityId, effectiveTo, actor) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Khung giờ vừa được người khác đóng. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "AVAILABILITY", availabilityId,
                    "Đóng lịch rảnh từ ngày " + Dates.fmtDate(effectiveTo));
        });
    }

    public boolean isWithinDeclaredHours(java.sql.Connection c, long caregiverId,
                                         java.time.LocalDateTime start,
                                         java.time.LocalDateTime end)
            throws java.sql.SQLException {
        if (!dao.hasAnyWindow(c, caregiverId)) {
            return true;
        }

        if (!start.toLocalDate().equals(end.toLocalDate())) {
            return false;
        }
        return dao.covers(c, caregiverId, start.toLocalDate(),
                start.toLocalTime(), end.toLocalTime());
    }

    private static boolean overlaps(LocalTime aFrom, LocalTime aTo,
                                    LocalTime bFrom, LocalTime bTo) {

        return aFrom.isBefore(bTo) && bFrom.isBefore(aTo);
    }

    private static LocalDate nextDateOf(DayOfWeek day) {
        LocalDate d = LocalDate.now();
        while (d.getDayOfWeek() != day) {
            d = d.plusDays(1);
        }
        return d;
    }

    private static void requireSelfOrAdmin(long caregiverId) {
        if (Session.user().hasRole(RoleCode.ADMIN)) {
            return;
        }
        Session.requireCaregiver();
        if (Session.caregiverId() != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Bạn chỉ khai được lịch rảnh của chính mình.");
        }
    }

    private static void requireSelfOrCoordinator(long caregiverId) {
        com.example.appchamsocbenhnhan.data.model.SessionUser u = Session.user();
        if (u.hasRole(RoleCode.ADMIN) || u.hasRole(RoleCode.COORDINATOR)) {
            return;
        }
        Session.requireCaregiver();
        if (Session.caregiverId() != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Bạn chỉ xem được lịch rảnh của chính mình.");
        }
    }
}
