package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.InvoiceDao;
import com.example.appchamsocbenhnhan.data.dao.LookupDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.model.Invoice;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.Payment;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.InvoiceStatus;
import com.example.appchamsocbenhnhan.domain.model.PaymentMethod;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class InvoiceService {

    private final InvoiceDao dao = new InvoiceDao();
    private final PatientDao patientDao = new PatientDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();

    public Invoice byId(long invoiceId) {
        return Tx.read(c -> {
            Invoice v = dao.byId(c, invoiceId);
            if (v == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hoá đơn không tồn tại.");
            }
            requireCanView(c, v.patientId);
            return v;
        });
    }

    public List<Invoice> forPatient(long patientId, int limit) {
        return Tx.read(c -> {
            requireCanView(c, patientId);
            return dao.forPatient(c, patientId, limit);
        });
    }

    public List<Invoice> list(InvoiceStatus status, int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.byStatus(c, status, limit));
    }

    public List<Payment> payments(long invoiceId) {
        return Tx.read(c -> {
            Invoice v = dao.byId(c, invoiceId);
            if (v == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hoá đơn không tồn tại.");
            }
            requireCanView(c, v.patientId);
            return dao.paymentsOf(c, invoiceId);
        });
    }

    public long create(long patientId, LocalDate from, LocalDate to, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.dateRange(from, to);
        String cleanNote = Validate.maxLength(Validate.clean(note), 500, "ghi chú");

        if (!to.isBefore(ServerClock.today().plusDays(1))) {
            throw Validate.business("Khoảng ngày của hoá đơn phải đã qua. "
                    + "Lập hoá đơn cho ngày chưa tới nghĩa là thu tiền cho việc chưa làm.");
        }

        return Tx.write(c -> {
            Patient p = patientDao.byId(c, patientId);
            if (p == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ người bệnh không tồn tại.");
            }

            String code = LookupDao.nextCode(c, "invoices", "invoice_code", "HD", 6);
            long id = dao.insert(c, code, patientId, from, to, cleanNote, actor);

            BigDecimal total = fillLines(c, id, patientId, from, to);
            dao.setTotal(c, id, total);

            auditDao.log(c, actor, AuditDao.CREATE, "INVOICE", id,
                    "Lập hoá đơn " + code + " cho " + p.fullName + ": " + total + " đồng");
            return id;
        });
    }

    public void regenerate(long invoiceId) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            Invoice v = loadEditable(c, invoiceId);
            dao.deactivateLines(c, invoiceId);
            BigDecimal total = fillLines(c, invoiceId, v.patientId, v.periodStart, v.periodEnd);
            dao.setTotal(c, invoiceId, total);
            auditDao.log(c, actor, AuditDao.UPDATE, "INVOICE", invoiceId,
                    "Lập lại nội dung hoá đơn: " + total + " đồng");
        });
    }

    private BigDecimal fillLines(Connection c, long invoiceId, long patientId,
                                 LocalDate from, LocalDate to) throws SQLException {
        List<Object[]> rows = dao.billableShifts(c, patientId, from, to);
        BigDecimal total = BigDecimal.ZERO;

        for (Object[] r : rows) {
            long shiftId = (Long) r[0];
            String serviceName = (String) r[1];
            BigDecimal price = (BigDecimal) r[2];
            LocalDateTime start = (LocalDateTime) r[3];
            LocalDateTime end = (LocalDateTime) r[4];
            LocalDateTime in = (LocalDateTime) r[5];
            LocalDateTime out = (LocalDateTime) r[6];

            BigDecimal scheduled = hours(start, end);
            BigDecimal actual = out == null ? scheduled : hours(in, out);

            BigDecimal billable = actual.compareTo(scheduled) < 0 ? actual : scheduled;

            BigDecimal amount = billable.multiply(price).setScale(2, RoundingMode.HALF_UP);
            String desc = serviceName + " · " + Dates.fmtDate(start.toLocalDate())
                    + " · " + Dates.fmtRange(start, end);

            dao.insertLine(c, invoiceId, shiftId, desc, billable, price, amount);
            total = total.add(amount);
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public long addManualLine(long invoiceId, String description, BigDecimal hours,
                              BigDecimal unitPrice) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String desc = Validate.requiredMax(Validate.clean(description), 255, "diễn giải");
        Validate.notNull(hours, "số lượng");
        Validate.notNull(unitPrice, "đơn giá");
        if (hours.compareTo(BigDecimal.ZERO) < 0 || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw Validate.error("Số lượng và đơn giá không được âm.");
        }

        return Tx.write(c -> {
            Invoice v = loadEditable(c, invoiceId);
            BigDecimal amount = hours.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            long lineId = dao.insertLine(c, invoiceId, null, desc, hours, unitPrice, amount);

            BigDecimal total = v.totalAmount == null ? BigDecimal.ZERO : v.totalAmount;
            dao.setTotal(c, invoiceId, total.add(amount));

            auditDao.log(c, actor, AuditDao.UPDATE, "INVOICE", invoiceId,
                    "Thêm dòng nhập tay: " + desc + " = " + amount + " đồng");
            return lineId;
        });
    }

    public void issue(long invoiceId) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            Invoice v = loadEditable(c, invoiceId);
            if (v.lines == null || v.lines.isEmpty()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hoá đơn chưa có dòng nào. Có thể khoảng ngày chọn sai, "
                      + "hoặc các ca trong khoảng đó đã nằm trên hoá đơn khác.");
            }
            if (v.totalAmount == null || v.totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hoá đơn 0 đồng thì không phát hành. Hãy kiểm tra lại khoảng ngày.");
            }
            if (dao.issue(c, invoiceId, actor) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Hoá đơn vừa đổi trạng thái ở nơi khác. Hãy mở lại.");
            }

            notifDao.pushToFamily(c, v.patientId,
                    "Có hoá đơn mới",
                    "Hoá đơn " + v.invoiceCode + " kỳ " + Dates.fmtDate(v.periodStart)
                        + " đến " + Dates.fmtDate(v.periodEnd) + ", số tiền "
                        + v.totalAmount + " đồng.",
                    NotificationDao.T_INVOICE_ISSUED, "INVOICE", invoiceId);

            auditDao.log(c, actor, AuditDao.APPROVE, "INVOICE", invoiceId,
                    "Phát hành hoá đơn " + v.invoiceCode + ": " + v.totalAmount + " đồng");
        });
    }

    public void cancel(long invoiceId, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do huỷ");
        if (why.length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do huỷ phải rõ ràng, ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự. Đây là chứng từ tài chính.");
        }

        Tx.writeVoid(c -> {
            Invoice v = dao.byId(c, invoiceId);
            if (v == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hoá đơn không tồn tại.");
            }
            if (v.status == null || !v.status.canMoveTo(InvoiceStatus.CANCELLED)) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Hoá đơn đang ở trạng thái “"
                      + (v.status == null ? "không rõ" : v.status.label())
                      + "” nên không huỷ được.");
            }
            BigDecimal paid = dao.paidTotal(c, invoiceId);
            if (paid.compareTo(BigDecimal.ZERO) > 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hoá đơn đã ghi nhận " + paid + " đồng tiền vào nên không huỷ được. "
                      + "Hãy hoàn trả và ghi nhận khoản hoàn trả trước.");
            }
            if (dao.cancel(c, invoiceId, actor, why) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Hoá đơn vừa đổi trạng thái ở nơi khác. Hãy mở lại.");
            }
            auditDao.log(c, actor, AuditDao.CANCEL, "INVOICE", invoiceId,
                    "Huỷ hoá đơn " + v.invoiceCode + ": " + why);
        });
    }

    public long recordPayment(long invoiceId, BigDecimal amount, LocalDateTime paidAt,
                              PaymentMethod method, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Validate.notNull(method, "hình thức thanh toán");
        Validate.notNull(paidAt, "thời điểm thanh toán");
        Validate.positive(amount, "số tiền");
        String cleanNote = Validate.maxLength(Validate.clean(note), 255, "ghi chú");

        if (paidAt.isAfter(ServerClock.now().plusSeconds(Rules.CLOCK_TOLERANCE_SECONDS))) {
            throw Validate.business("Thời điểm thanh toán không được ở tương lai.");
        }

        return Tx.write(c -> {
            Invoice v = dao.byId(c, invoiceId);
            if (v == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hoá đơn không tồn tại.");
            }
            if (v.status == null || !v.status.acceptsPayment()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Chỉ ghi nhận thanh toán cho hoá đơn đã phát hành. "
                      + "Hoá đơn này đang ở trạng thái “"
                      + (v.status == null ? "không rõ" : v.status.label()) + "”.");
            }

            BigDecimal paid = dao.paidTotal(c, invoiceId);
            BigDecimal after = paid.add(amount);
            if (after.compareTo(v.totalAmount) > 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Số tiền vượt quá hoá đơn. Hoá đơn " + v.totalAmount
                      + " đồng, đã nhận " + paid + " đồng, còn lại "
                      + v.totalAmount.subtract(paid) + " đồng.");
            }

            long id = dao.insertPayment(c, invoiceId, amount, paidAt, method, cleanNote, actor);

            if (after.compareTo(v.totalAmount) == 0) {
                dao.markPaid(c, invoiceId);
            }

            auditDao.log(c, actor, AuditDao.UPDATE, "INVOICE", invoiceId,
                    "Ghi nhận thanh toán " + amount + " đồng cho hoá đơn " + v.invoiceCode);
            return id;
        });
    }

    private Invoice loadEditable(Connection c, long invoiceId) throws SQLException {
        Invoice v = dao.byId(c, invoiceId);
        if (v == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Hoá đơn không tồn tại.");
        }
        if (v.status == null || !v.status.isEditable()) {
            throw new AppException(ErrorCode.CONFLICT,
                    "Hoá đơn đã ở trạng thái “"
                  + (v.status == null ? "không rõ" : v.status.label())
                  + "” nên không sửa nội dung được nữa.");
        }
        return v;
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

    private void requireCanView(Connection c, long patientId) throws SQLException {
        com.example.appchamsocbenhnhan.data.model.SessionUser u = Session.user();
        if (u.hasRole(RoleCode.ADMIN) || u.hasRole(RoleCode.COORDINATOR)) {
            return;
        }
        Session.requireFamily();
        boolean linked = com.example.appchamsocbenhnhan.core.db.Sql.exists(c,
                "SELECT 1 FROM patient_contacts WHERE patient_id = ? AND user_id = ? "
              + "AND can_view_care = 1", patientId, Session.userId());
        if (!linked) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Bạn chỉ xem được hoá đơn của người thân đã liên kết.");
        }
    }
}
