package com.example.appchamsocbenhnhan.data.model;

import java.math.BigDecimal;

public class ServiceType {

    public int serviceTypeId;

    public String serviceCode;

    public String serviceName;

    public String description;

    public BigDecimal defaultHourlyRate;

    public boolean active;

    public java.util.List<Skill> requiredSkills;
}
