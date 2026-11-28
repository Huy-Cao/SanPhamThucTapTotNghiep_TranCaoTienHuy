package com.example.appchamsocbenhnhan.data.model;

import com.example.appchamsocbenhnhan.domain.model.RoleCode;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public class SessionUser {

    public long userId;
    public String username;
    public String email;
    public String fullName;
    public String phone;
    public String avatarUrl;

    public Long caregiverId;

    private final Set<RoleCode> roles = EnumSet.noneOf(RoleCode.class);

    public void addRolesFromCsv(String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            return;
        }
        for (String part : csv.split(",")) {
            RoleCode r = RoleCode.from(part);
            if (r != null) {
                roles.add(r);
            }
        }
    }

    public Set<RoleCode> roles() {
        return Collections.unmodifiableSet(roles);
    }

    public boolean hasRole(RoleCode r) {
        return roles.contains(r);
    }

    public boolean isAdmin() {
        return hasRole(RoleCode.ADMIN);
    }

    public boolean isCoordinator() {
        return hasRole(RoleCode.COORDINATOR);
    }

    public boolean isCaregiver() {
        return hasRole(RoleCode.CAREGIVER);
    }

    public boolean isFamily() {
        return hasRole(RoleCode.FAMILY);
    }

    public RoleCode primaryRole() {
        if (isAdmin()) {
            return RoleCode.ADMIN;
        }
        if (isCoordinator()) {
            return RoleCode.COORDINATOR;
        }
        if (isCaregiver()) {
            return RoleCode.CAREGIVER;
        }
        return RoleCode.FAMILY;
    }

    public String displayName() {
        return fullName == null || fullName.trim().isEmpty() ? username : fullName;
    }
}
