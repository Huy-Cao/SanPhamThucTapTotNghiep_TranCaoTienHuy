package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.CaregiverDao;
import com.example.appchamsocbenhnhan.data.dao.TimesheetDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Timesheet;
import com.example.appchamsocbenhnhan.data.model.TimesheetLine;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.model.TimesheetStatus;
import com.example.appchamsocbenhnhan.domain.model.VarianceFlag;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TimesheetService {

    private final TimesheetDao dao = new TimesheetDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();
    private final AuditDao auditDao = new AuditDao();

    private static final int MAX_WEEKS = 4;

    public Timesheet byId(long timesheetId) {
        return Tx.read(c -> {
            Timesheet t = dao.byId(c, timesheetId);
            if (t == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Bảng công không tồn tại.");
            }
            requireCanView(t.caregiverId);
            return t;
        });
    }

    public List<Timesheet> myTimesheets(int limit) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> dao.forCaregiver(c, cg, limit));
    }

    public List<Timesheet> forCaregiver(long caregiverId, int limit) {
        requireCanView(caregiverId);
        return Tx.read(c -> dao.forCaregiver(c, caregiverId, limit));
    }

    public List<Timesheet> byPeriod(LocalDate periodStart) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.byPeriod(c, periodStart));
    }

    public long generate(long caregiverId, LocalDate periodStart, int weeks) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Validate.notNull(periodStart, "ngày bắt đầu kỳ công");
        if (weeks < 1 || weeks > MAX_WEEKS) {
            throw Validate.error("Kỳ công dài từ 1 đến " + MAX_WEEKS + " tuần.");
        }
        if (periodStart.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw Validate.business("Kỳ công phải bắt đầu vào thứ Hai. "
                    + "Giờ vượt được tính theo tuần, nên một tuần không được cắt đôi "
                    + "giữa hai kỳ công.");
        }
        LocalDate periodEnd = periodStart.plusDays(7L * weeks - 1);
        if (!periodEnd.isBefore(ServerClock.today())) {
            throw Validate.business("Kỳ công phải đã kết thúc mới tổng hợp được. "
                    + "Kỳ này còn tới ngày " + Dates.fmtDate(periodEnd) + ".");
        }

        return Tx.write(c -> {
            Caregiver g = caregiverDao.byId(c, caregiverId);
            if (g == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hồ sơ người chăm sóc không tồn tại.");
            }

            Timesheet existing = dao.find(c, caregiverId, periodStart);
            long tsId;
            if (existing != null) {
                if (existing.status == TimesheetStatus.LOCKED) {
                    throw new AppException(ErrorCode.CONFLICT,
                            "Bảng công kỳ này đã chốt ngày "
                          + Dates.fmtDateTime(existing.lockedAt)
                          + " nên không sinh lại được. Sai sót phải xử lý bằng dòng "
                          + "điều chỉnh ở kỳ công sau.");
                }
                dao.deactivateLines(c, existing.timesheetId);
                tsId = existing.timesheetId;
            } else {
                tsId = dao.insert(c, caregiverId, periodStart, periodEnd, actor);
            }

            List<Object[]> shifts = dao.payableShifts(c, caregiverId, periodStart, periodEnd);
            Totals totals = buildLines(c, tsId, shifts);
            dao.setTotals(c, tsId, totals.regular, totals.overtime, totals.amount);

            auditDao.log(c, actor, AuditDao.CREATE, "TIMESHEET", tsId,
                    "Tổng hợp bảng công " + Dates.fmtDate(periodStart) + " đến "
                  + Dates.fmtDate(periodEnd) + " cho " + g.fullName
                  + ": " + shifts.size() + " ca");
            return tsId;
        });
    }

    private static class Totals {
        BigDecimal regular = BigDecimal.ZERO;
        BigDecimal overtime = BigDecimal.ZERO;
        BigDecimal amount = BigDecimal.ZERO;
    }

    private Totals buildLines(Connection c, long timesheetId, List<Object[]> shifts)
            throws SQLException {
        Totals t = new Totals();

        Map<String, List<Object[]>> byWeek = new LinkedHashMap<>();
        WeekFields wf = WeekFields.ISO;
        for (Object[] row : shifts) {
            LocalDateTime start = (LocalDateTime) row[2];
            LocalDate d = start.toLocalDate();
            String key = d.get(wf.weekBasedYear()) + "-" + d.get(wf.weekOfWeekBasedYear());
            List<Object[]> list = byWeek.get(key);
            if (list == null) {
                list = new ArrayList<>();
                byWeek.put(key, list);
            }
            list.add(row);
        }

        BigDecimal threshold = BigDecimal.valueOf(Rules.OVERTIME_WEEKLY_THRESHOLD_HOURS);
        BigDecimal otRate = BigDecimal.valueOf(Rules.OVERTIME_MULTIPLIER);

        for (List<Object[]> week : byWeek.values()) {
            BigDecimal soFar = BigDecimal.ZERO;

            for (Object[] row : week) {
                long shiftId = (Long) row[0];
                BigDecimal rate = (BigDecimal) row[1];
                LocalDateTime start = (LocalDateTime) row[2];
                LocalDateTime end = (LocalDateTime) row[3];
                LocalDateTime in = (LocalDateTime) row[4];
                LocalDateTime out = (LocalDateTime) row[5];

                BigDecimal scheduled = hours(start, end);
                BigDecimal actual = out == null ? BigDecimal.ZERO : hours(in, out);

                VarianceFlag flag = null;
                BigDecimal payable;
                if (out == null) {

                    flag = VarianceFlag.NO_CHECKOUT;
                    payable = scheduled;
                } else {
                    payable = actual;
                    BigDecimal tol = BigDecimal.valueOf(Rules.TIMESHEET_VARIANCE_MINUTES)
                            .divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP);
                    if (actual.subtract(scheduled).compareTo(tol) > 0) {
                        flag = VarianceFlag.OVER_SCHEDULE;
                    } else if (scheduled.subtract(actual).compareTo(tol) > 0) {
                        flag = VarianceFlag.UNDER_SCHEDULE;
                    }
                }

                BigDecimal before = soFar;
                soFar = soFar.add(payable);
                BigDecimal regularPart = payable;
                BigDecimal otPart = BigDecimal.ZERO;
                if (soFar.compareTo(threshold) > 0) {
                    BigDecimal overAfter = soFar.subtract(threshold);
                    BigDecimal overBefore = before.compareTo(threshold) > 0
                            ? before.subtract(threshold) : BigDecimal.ZERO;
                    otPart = overAfter.subtract(overBefore);
                    if (otPart.compareTo(payable) > 0) {
                        otPart = payable;
                    }
                    regularPart = payable.subtract(otPart);
                }

                BigDecimal amount = regularPart.multiply(rate)
                        .add(otPart.multiply(rate).multiply(otRate))
                        .setScale(2, RoundingMode.HALF_UP);

                dao.insertLine(c, timesheetId, shiftId, start.toLocalDate(),
                        scheduled, actual, payable, rate, amount, flag);

                t.regular = t.regular.add(regularPart);
                t.overtime = t.overtime.add(otPart);
                t.amount = t.amount.add(amount);
            }
        }

        t.regular = t.regular.setScale(2, RoundingMode.HALF_UP);
        t.overtime = t.overtime.setScale(2, RoundingMode.HALF_UP);
        t.amount = t.amount.setScale(2, RoundingMode.HALF_UP);
        return t;
    }

    private static BigDecimal hours(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return BigDecimal.ZERO;
        }
        long minutes = java.time.Duration.between(from, to).toMinutes();
        if (minutes < 0) {
            minutes = 0;
        }
        return BigDecimal.valueOf(minutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    public void reviewLine(long timesheetId, long lineId, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();
        String clean = Validate.requiredMax(Validate.clean(note), 500, "ghi chú đối chiếu");

        Tx.writeVoid(c -> {
            Timesheet t = dao.byId(c, timesheetId);
            if (t == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Bảng công không tồn tại.");
            }
            if (t.isLocked()) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Bảng công đã chốt nên không sửa được nữa.");
            }
            if (dao.setReviewNote(c, lineId, clean) == 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Dòng bảng công không tồn tại hoặc đã hết hiệu lực.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "TIMESHEET", timesheetId,
                    "Ghi chú đối chiếu cho một dòng bảng công");
        });
    }

    public void lock(long timesheetId) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            Timesheet t = dao.byId(c, timesheetId);
            if (t == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Bảng công không tồn tại.");
            }
            if (t.isLocked()) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Bảng công này đã chốt rồi.");
            }

            Long myCg = Session.user().caregiverId;
            if (myCg != null && myCg == t.caregiverId) {
                throw new AppException(ErrorCode.PERMISSION,
                        "Không tự chốt bảng công của chính mình. "
                      + "Hãy nhờ một người khác kiểm tra và chốt.");
            }

            int pending = t.unreviewedCount();
            if (pending > 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Còn " + pending + " dòng có dấu hiệu bất thường chưa được ghi chú. "
                      + "Giờ lệch nhiều so với lịch có thể là làm thêm thật, có thể là "
                      + "quên bấm kết thúc, cũng có thể là khai khống — phải xem rồi "
                      + "ghi chú trước khi chốt.");
            }

            if (dao.lock(c, timesheetId, actor) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Bảng công vừa được người khác chốt. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.APPROVE, "TIMESHEET", timesheetId,
                    "Chốt bảng công của " + t.caregiverName + ": "
                  + t.totalHours() + " giờ, " + t.totalAmount + " đồng");
        });
    }

    private static void requireCanView(long caregiverId) {
        com.example.appchamsocbenhnhan.data.model.SessionUser u = Session.user();
        if (u.hasRole(RoleCode.ADMIN) || u.hasRole(RoleCode.COORDINATOR)) {
            return;
        }
        Session.requireCaregiver();
        if (Session.caregiverId() != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Bạn chỉ xem được bảng công của chính mình.");
        }
    }
}
