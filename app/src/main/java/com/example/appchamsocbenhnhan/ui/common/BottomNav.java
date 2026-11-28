package com.example.appchamsocbenhnhan.ui.common;

import android.app.Activity;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import com.example.appchamsocbenhnhan.R;

public final class BottomNav {

    private BottomNav() {
    }

    public static void attach(BaseActivity activity, int dangChon) {
        BottomNavigationView nav = activity.findViewById(R.id.bottom_nav);
        if (nav == null) {
            return;
        }
        if (dangChon != 0 && nav.getMenu().findItem(dangChon) != null) {
            nav.setSelectedItemId(dangChon);
        }
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == dangChon) {
                return true;
            }
            Class<? extends Activity> dich = dichCua(nav, id);
            if (dich == null) {
                return false;
            }
            activity.openTab(dich);
            return true;
        });
    }

    private static Class<? extends Activity> dichCua(BottomNavigationView nav, int id) {
        if (nav.getMenu().findItem(R.id.nav_users) != null) {
            return choQuanTri(id);
        }
        if (nav.getMenu().findItem(R.id.nav_dashboard) != null) {
            return choDieuPhoi(id);
        }
        if (nav.getMenu().findItem(R.id.nav_family_home) != null) {
            return choNguoiNha(id);
        }
        return choDieuDuong(id);
    }

    private static Class<? extends Activity> choQuanTri(int id) {
        if (id == R.id.nav_users) {
            return com.example.appchamsocbenhnhan.ui.admin.UserListActivity.class;
        }
        if (id == R.id.nav_caregivers) {
            return com.example.appchamsocbenhnhan.ui.admin.CaregiverListActivity.class;
        }
        if (id == R.id.nav_services) {
            return com.example.appchamsocbenhnhan.ui.admin.ServiceTypeListActivity.class;
        }
        if (id == R.id.nav_audit) {
            return com.example.appchamsocbenhnhan.ui.admin.AuditLogActivity.class;
        }
        if (id == R.id.nav_profile) {
            return ProfileActivity.class;
        }
        return null;
    }

    private static Class<? extends Activity> choDieuPhoi(int id) {
        if (id == R.id.nav_dashboard) {
            return com.example.appchamsocbenhnhan.ui.coordinator
                    .CoordinatorDashboardActivity.class;
        }
        if (id == R.id.nav_schedule) {
            return com.example.appchamsocbenhnhan.ui.coordinator
                    .ScheduleCalendarActivity.class;
        }
        if (id == R.id.nav_patients) {
            return com.example.appchamsocbenhnhan.ui.coordinator.PatientListActivity.class;
        }
        if (id == R.id.nav_incidents) {
            return com.example.appchamsocbenhnhan.ui.coordinator.IncidentListActivity.class;
        }
        if (id == R.id.nav_profile) {
            return ProfileActivity.class;
        }
        return null;
    }

    private static Class<? extends Activity> choDieuDuong(int id) {
        if (id == R.id.nav_schedule) {
            return com.example.appchamsocbenhnhan.ui.caregiver.CaregiverHomeActivity.class;
        }
        if (id == R.id.nav_shifts) {
            return com.example.appchamsocbenhnhan.ui.caregiver.ShiftListActivity.class;
        }
        if (id == R.id.nav_notifications) {
            return NotificationsActivity.class;
        }
        if (id == R.id.nav_profile) {

            return com.example.appchamsocbenhnhan.ui.caregiver.CaregiverProfileActivity.class;
        }
        return null;
    }

    private static Class<? extends Activity> choNguoiNha(int id) {
        if (id == R.id.nav_family_home) {
            return com.example.appchamsocbenhnhan.ui.family.FamilyHomeActivity.class;
        }
        if (id == R.id.nav_family_incidents) {
            return com.example.appchamsocbenhnhan.ui.family.FamilyIncidentsActivity.class;
        }
        if (id == R.id.nav_family_reports) {
            return com.example.appchamsocbenhnhan.ui.family.FamilyScheduleActivity.class;
        }
        if (id == R.id.nav_notifications) {
            return NotificationsActivity.class;
        }
        if (id == R.id.nav_profile) {
            return ProfileActivity.class;
        }
        return null;
    }
}
