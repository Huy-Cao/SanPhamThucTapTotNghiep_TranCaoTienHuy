package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class Invoice {

    public long invoiceId;
    public String invoiceCode;
    public long patientId;
    public String patientName;

    public LocalDate periodStart;
    public LocalDate periodEnd;
    public InvoiceStatus status;
    public BigDecimal totalAmount;
    public String note;

    public String createdByName;
    public LocalDateTime createdAt;
    public String issuedByName;
    public LocalDateTime issuedAt;
    public String cancelledByName;
    public LocalDateTime cancelledAt;
    public String cancelReason;

    public List<InvoiceLine> lines;

    public BigDecimal paidAmount;

    public BigDecimal remaining() {
        BigDecimal total = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        BigDecimal paid = paidAmount == null ? BigDecimal.ZERO : paidAmount;
        return total.subtract(paid);
    }

    public boolean isFullyPaid() {
        return remaining().compareTo(BigDecimal.ZERO) <= 0;
    }
}
