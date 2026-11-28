package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class AuditLog {

    public long auditId;

    public Long userId;

    public String userName;

    public String action;

    public String entityType;

    public Long entityId;

    public String detail;

    public LocalDateTime createdAt;
}
