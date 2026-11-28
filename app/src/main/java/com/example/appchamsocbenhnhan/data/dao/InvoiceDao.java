package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Invoice;
import com.example.appchamsocbenhnhan.data.model.InvoiceLine;
import com.example.appchamsocbenhnhan.data.model.Payment;
import com.example.appchamsocbenhnhan.domain.model.InvoiceStatus;
import com.example.appchamsocbenhnhan.domain.model.PaymentMethod;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class InvoiceDao {

    private static final String COLS =
            "i.invoice_id, i.invoice_code, i.patient_id, p.full_name AS patient_name, "
          + "i.period_start, i.period_end, i.status, i.total_amount, i.note, "
          + "cu.full_name AS created_name, i.created_at, iu.full_name AS issued_name, "
          + "i.issued_at, xu.full_name AS cancelled_name, i.cancelled_at, i.cancel_reason, "
          + "ISNULL((SELECT SUM(y.amount) FROM invoice_payments y "
          + "         WHERE y.invoice_id = i.invoice_id), 0) AS paid_amount";

    private static final String FROM =
            " FROM invoices i "
          + "JOIN patients p ON p.patient_id = i.patient_id "
          + "JOIN users cu ON cu.user_id = i.created_by "
          + "LEFT JOIN users iu ON iu.user_id = i.issued_by "
          + "LEFT JOIN users xu ON xu.user_id = i.cancelled_by ";

    private static Invoice map(ResultSet rs) throws SQLException {
        Invoice v = new Invoice();
        v.invoiceId = rs.getLong("invoice_id");
        v.invoiceCode = rs.getString("invoice_code");
        v.patientId = rs.getLong("patient_id");
        v.patientName = rs.getString("patient_name");
        v.periodStart = Dates.toDate(rs.getDate("period_start"));
        v.periodEnd = Dates.toDate(rs.getDate("period_end"));
        v.status = InvoiceStatus.from(rs.getString("status"));
        v.totalAmount = rs.getBigDecimal("total_amount");
        v.note = rs.getString("note");
        v.createdByName = rs.getString("created_name");
        v.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        v.issuedByName = rs.getString("issued_name");
        v.issuedAt = Dates.toDateTime(rs.getTimestamp("issued_at"));
        v.cancelledByName = rs.getString("cancelled_name");
        v.cancelledAt = Dates.toDateTime(rs.getTimestamp("cancelled_at"));
        v.cancelReason = rs.getString("cancel_reason");
        v.paidAmount = rs.getBigDecimal("paid_amount");
        return v;
    }

    private static InvoiceLine mapLine(ResultSet rs) throws SQLException {
        InvoiceLine l = new InvoiceLine();
        l.lineId = rs.getLong("line_id");
        l.invoiceId = rs.getLong("invoice_id");
        long sid = rs.getLong("shift_id");
        l.shiftId = rs.wasNull() ? null : sid;
        l.description = rs.getString("description");
        l.hours = rs.getBigDecimal("hours");
        l.unitPrice = rs.getBigDecimal("unit_price");
        l.amount = rs.getBigDecimal("amount");
        l.active = rs.getInt("is_active") == 1;
        return l;
    }

    public Invoice byId(Connection c, long id) throws SQLException {
        Invoice v = Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE i.invoice_id = ?",
                InvoiceDao::map, id);
        if (v != null) {
            v.lines = linesOf(c, id);
        }
        return v;
    }

    public List<Invoice> forPatient(Connection c, long patientId, int limit)
            throws SQLException {
        return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE i.patient_id = ? ORDER BY i.period_start DESC",
                InvoiceDao::map, patientId);
    }

    public List<Invoice> byStatus(Connection c, InvoiceStatus status, int limit)
            throws SQLException {
        if (status == null) {
            return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
                  + "ORDER BY i.created_at DESC", InvoiceDao::map);
        }
        return Sql.query(c, "SELECT TOP (" + limit + ") " + COLS + FROM
              + "WHERE i.status = ? ORDER BY i.period_start DESC",
                InvoiceDao::map, status.name());
    }

    public List<InvoiceLine> linesOf(Connection c, long invoiceId) throws SQLException {
        return Sql.query(c,
                "SELECT line_id, invoice_id, shift_id, description, hours, unit_price, "
              + "amount, is_active FROM invoice_lines "
              + "WHERE invoice_id = ? AND is_active = 1 ORDER BY line_id",
                InvoiceDao::mapLine, invoiceId);
    }

    public long insert(Connection c, String code, long patientId, LocalDate from,
                       LocalDate to, String note, long createdBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO invoices (invoice_code, patient_id, period_start, period_end, "
              + "note, created_by) VALUES (?, ?, ?, ?, ?, ?)",
                code, patientId, Dates.toSql(from), Dates.toSql(to), note, createdBy);
    }

    public int deactivateLines(Connection c, long invoiceId) throws SQLException {
        return Sql.update(c,
                "UPDATE invoice_lines SET is_active = 0 "
              + "WHERE invoice_id = ? AND is_active = 1", invoiceId);
    }

    public long insertLine(Connection c, long invoiceId, Long shiftId, String description,
                           BigDecimal hours, BigDecimal price, BigDecimal amount)
            throws SQLException {
        return Sql.insert(c,
                "INSERT INTO invoice_lines (invoice_id, shift_id, description, hours, "
              + "unit_price, amount) VALUES (?, ?, ?, ?, ?, ?)",
                invoiceId, shiftId, description, hours, price, amount);
    }

    public int setTotal(Connection c, long invoiceId, BigDecimal total) throws SQLException {
        return Sql.update(c,
                "UPDATE invoices SET total_amount = ? WHERE invoice_id = ? AND status = 'DRAFT'",
                total, invoiceId);
    }

    public int issue(Connection c, long invoiceId, long issuedBy) throws SQLException {
        return Sql.update(c,
                "UPDATE invoices SET status = 'ISSUED', issued_by = ?, "
              + "issued_at = SYSDATETIME() WHERE invoice_id = ? AND status = 'DRAFT'",
                issuedBy, invoiceId);
    }

    public int markPaid(Connection c, long invoiceId) throws SQLException {
        return Sql.update(c,
                "UPDATE invoices SET status = 'PAID' WHERE invoice_id = ? AND status = 'ISSUED'",
                invoiceId);
    }

    public int cancel(Connection c, long invoiceId, long by, String reason) throws SQLException {
        return Sql.update(c,
                "UPDATE invoices SET status = 'CANCELLED', cancelled_by = ?, "
              + "cancelled_at = SYSDATETIME(), cancel_reason = ? "
              + "WHERE invoice_id = ? AND status IN ('DRAFT','ISSUED')",
                by, reason, invoiceId);
    }

    public List<Payment> paymentsOf(Connection c, long invoiceId) throws SQLException {
        return Sql.query(c,
                "SELECT y.payment_id, y.invoice_id, y.amount, y.paid_at, y.method, y.note, "
              + "u.full_name AS by_name, y.recorded_at FROM invoice_payments y "
              + "JOIN users u ON u.user_id = y.recorded_by "
              + "WHERE y.invoice_id = ? ORDER BY y.paid_at",
                rs -> {
                    Payment p = new Payment();
                    p.paymentId = rs.getLong("payment_id");
                    p.invoiceId = rs.getLong("invoice_id");
                    p.amount = rs.getBigDecimal("amount");
                    p.paidAt = Dates.toDateTime(rs.getTimestamp("paid_at"));
                    p.method = PaymentMethod.from(rs.getString("method"));
                    p.note = rs.getString("note");
                    p.recordedByName = rs.getString("by_name");
                    p.recordedAt = Dates.toDateTime(rs.getTimestamp("recorded_at"));
                    return p;
                }, invoiceId);
    }

    public long insertPayment(Connection c, long invoiceId, BigDecimal amount,
                              LocalDateTime paidAt, PaymentMethod method, String note,
                              long recordedBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO invoice_payments (invoice_id, amount, paid_at, method, note, "
              + "recorded_by) VALUES (?, ?, ?, ?, ?, ?)",
                invoiceId, amount, Dates.toSql(paidAt), method.name(), note, recordedBy);
    }

    public BigDecimal paidTotal(Connection c, long invoiceId) throws SQLException {
        BigDecimal v = Sql.queryOne(c,
                "SELECT ISNULL(SUM(amount), 0) FROM invoice_payments WHERE invoice_id = ?",
                rs -> rs.getBigDecimal(1), invoiceId);
        return v == null ? BigDecimal.ZERO : v;
    }

    public List<Object[]> billableShifts(Connection c, long patientId, LocalDate from,
                                         LocalDate to) throws SQLException {
        return Sql.query(c,
                "SELECT shift_id, service_name, agreed_hourly_rate, start_datetime, "
              + "end_datetime, check_in_at, check_out_at "
              + "FROM v_billable_shifts WHERE patient_id = ? "
              + "AND CAST(start_datetime AS DATE) BETWEEN ? AND ? ORDER BY start_datetime",
                rs -> new Object[] {
                        rs.getLong(1), rs.getString(2), rs.getBigDecimal(3),
                        Dates.toDateTime(rs.getTimestamp(4)),
                        Dates.toDateTime(rs.getTimestamp(5)),
                        Dates.toDateTime(rs.getTimestamp(6)),
                        Dates.toDateTime(rs.getTimestamp(7))
                },
                patientId, Dates.toSql(from), Dates.toSql(to));
    }
}
