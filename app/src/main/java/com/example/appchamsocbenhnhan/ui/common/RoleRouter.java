package com.example.appchamsocbenhnhan.ui.common;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.ui.admin.UserListActivity;
import com.example.appchamsocbenhnhan.ui.caregiver.CaregiverHomeActivity;
import com.example.appchamsocbenhnhan.ui.coordinator.CoordinatorDashboardActivity;
import com.example.appchamsocbenhnhan.ui.family.FamilyHomeActivity;

public final class RoleRouter {

    private RoleRouter() {
    }

    public static Class<? extends Activity> homeFor(RoleCode role) {
        if (role == null) {
            return CaregiverHomeActivity.class;
        }
        switch (role) {
            case ADMIN:
                return UserListActivity.class;
            case COORDINATOR:
                return CoordinatorDashboardActivity.class;
            case FAMILY:
                return FamilyHomeActivity.class;
            default:
                return CaregiverHomeActivity.class;
        }
    }

    public static void goHome(Context ctx) {
        Intent i = new Intent(ctx, homeFor(Session.user().primaryRole()));
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        ctx.startActivity(i);
    }
}
