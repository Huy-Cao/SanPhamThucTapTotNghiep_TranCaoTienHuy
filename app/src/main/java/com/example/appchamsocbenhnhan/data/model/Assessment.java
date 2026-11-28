package com.example.appchamsocbenhnhan.data.model;

import java.time.LocalDateTime;

public class Assessment {

    public long assessmentId;

    public long patientId;

    public int versionNo;

    public long assessedBy;

    public String assessorName;

    public LocalDateTime assessedAt;

    public String summary;

    public boolean current;

    public java.util.List<AdlDomain> items;
}
