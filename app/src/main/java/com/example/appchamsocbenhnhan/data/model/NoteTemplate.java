package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class NoteTemplate {

    public long templateId;

    public Integer serviceTypeId;
    public String serviceName;

    public String title;
    public String body;
    public boolean active;

    public String createdByName;
    public LocalDateTime createdAt;
    public String retiredByName;
    public LocalDateTime retiredAt;
    public String retireReason;

    public boolean isGeneral() {
        return serviceTypeId == null;
    }
}
