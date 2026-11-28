package com.example.appchamsocbenhnhan.data.model;

import java.math.BigDecimal;

public class InvoiceLine {

    public long lineId;
    public long invoiceId;

    public Long shiftId;

    public String description;
    public BigDecimal hours;
    public BigDecimal unitPrice;
    public BigDecimal amount;
    public boolean active;

    public boolean isManual() {
        return shiftId == null;
    }
}
