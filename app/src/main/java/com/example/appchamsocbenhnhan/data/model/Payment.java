package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Payment {

    public long paymentId;
    public long invoiceId;
    public BigDecimal amount;
    public LocalDateTime paidAt;
    public PaymentMethod method;
    public String note;
    public String recordedByName;
    public LocalDateTime recordedAt;
}
