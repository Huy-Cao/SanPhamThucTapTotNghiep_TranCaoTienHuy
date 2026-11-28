package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.service.AuthService;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.ui.common.Views;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.domain.service.FeedbackService;
import com.example.appchamsocbenhnhan.data.model.ShiftFeedback;
import com.example.appchamsocbenhnhan.data.model.CaregiverRating;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.core.util.Dates;
import android.widget.LinearLayout;
import com.example.appchamsocbenhnhan.ui.auth.LoginActivity;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;

import java.util.List;

public class CaregiverProfileActivity extends BaseActivity {

    private final CaregiverService service = new CaregiverService();
    private final ShiftExecutionService execution = new ShiftExecutionService();
    private final FeedbackService feedback = new FeedbackService();

    private static final int TOI_DA_CHUNG_CHI = 5;
    private final AuthService auth = new AuthService();

    private Caregiver me;
    private ChipGroup statusGroup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_caregiver_profile);

        statusGroup = findViewById(R.id.chip_group_status);
        statusGroup.setOnCheckedStateChangeListener((group, ids) -> onStatusPicked(ids));

        bindMenuRow(R.id.row_menu_history, R.string.profile_history,
                R.drawable.ic_history, v -> open(ShiftListActivity.class));
        bindMenuRow(R.id.row_menu_password, R.string.profile_change_password,
                R.drawable.ic_key,
                v -> open(com.example.appchamsocbenhnhan.ui.common.ChangePasswordActivity.class));
        bindMenuRow(R.id.row_menu_notifications, R.string.nav_notifications,
                R.drawable.ic_notifications,
                v -> open(com.example.appchamsocbenhnhan.ui.common.NotificationsActivity.class));

        bindMenuRow(R.id.row_menu_availability, R.string.availability_title,
                R.drawable.ic_calendar, v -> open(AvailabilityActivity.class));
        bindMenuRow(R.id.row_menu_leave, R.string.leave_list_title,
                R.drawable.ic_calendar,
                v -> open(com.example.appchamsocbenhnhan.ui.coordinator.LeaveListActivity.class));
        bindMenuRow(R.id.row_menu_open_shifts, R.string.open_shifts_title,
                R.drawable.ic_search, v -> open(OpenShiftsActivity.class));

        bindMenuRow(R.id.row_menu_timesheet, R.string.timesheet_list_title,
                R.drawable.ic_clock,
                v -> open(com.example.appchamsocbenhnhan.ui.coordinator.TimesheetListActivity.class));

        BottomNav.attach(this, R.id.nav_profile);

        findViewById(R.id.btn_edit_profile).setOnClickListener(v ->
                open(com.example.appchamsocbenhnhan.ui.common.EditProfileActivity.class));

        findViewById(R.id.btn_logout).setOnClickListener(v ->
                confirm(getString(R.string.profile_logout),
                        getString(R.string.profile_logout_confirm),
                        getString(R.string.profile_logout),
                        () -> {
                            auth.logout();
                            open(LoginActivity.class);
                            finishAffinity();
                        }));
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(service::myProfile, this::bind);
    }

    private void bindMenuRow(int rowId, int labelRes, int iconRes, View.OnClickListener click) {
        View row = findViewById(rowId);
        if (row == null) {
            return;
        }
        ((TextView) row.findViewById(R.id.tv_menu_label)).setText(labelRes);
        ((android.widget.ImageView) row.findViewById(R.id.iv_menu_icon))
                .setImageResource(iconRes);
        row.setOnClickListener(click);
    }

    private void bind(Caregiver g) {
        me = g;
        if (g == null) {
            return;
        }
        ((TextView) findViewById(R.id.tv_profile_name)).setText(Session.user().displayName());

        ((TextView) findViewById(R.id.tv_profile_code)).setText(
                getString(R.string.profile_exp, g.yearsOfExp));

        int checkId = R.id.chip_status_available;
        if (g.status == CaregiverStatus.BUSY) {
            checkId = R.id.chip_status_busy;
        } else if (g.status == CaregiverStatus.ON_LEAVE) {
            checkId = R.id.chip_status_leave;
        }
        statusGroup.check(checkId);

        callService(() -> service.skillsOf(g.caregiverId), this::bindSkills);

        callService(() -> service.certificatesOf(g.caregiverId), this::bindChungChi);
        callService(execution::myStats, this::bindThongKe);
        callService(() -> feedback.ratingOf(g.caregiverId), this::bindDiem);
        callService(() -> feedback.feedbackFor(g.caregiverId, 5), this::bindNhanXet);
    }

    private void bindChungChi(List<Certificate> ds) {
        LinearLayout box = findViewById(R.id.container_certificates);
        box.removeAllViews();
        if (ds.isEmpty()) {
            box.addView(dongTrong(R.string.cert_none));
            return;
        }

        java.util.List<Certificate> sapXep = new java.util.ArrayList<>(ds);
        java.util.Collections.sort(sapXep, (a, b) -> doKhan(b) - doKhan(a));
        int hien = Math.min(sapXep.size(), TOI_DA_CHUNG_CHI);
        for (Certificate c : sapXep.subList(0, hien)) {
            View row = getLayoutInflater().inflate(R.layout.item_certificate, box, false);
            Views.text(row, R.id.tv_cert_name, c.certificateName);
            Views.text(row, R.id.tv_cert_dates, Dates.fmtDate(c.issueDate)
                    + (c.expiryDate == null ? "" : " – " + Dates.fmtDate(c.expiryDate)));

            Views.show(row, R.id.tv_cert_expiring, c.isExpired() || c.isExpiringSoon());
            box.addView(row);
        }
        if (sapXep.size() > hien) {
            TextView them = new TextView(this);
            them.setText(getString(R.string.cert_more_fmt, sapXep.size() - hien));
            them.setAlpha(0.6f);
            box.addView(them);
        }
    }

    private static int doKhan(Certificate c) {
        return c.isExpired() ? 2 : c.isExpiringSoon() ? 1 : 0;
    }

    private void bindThongKe(ShiftExecutionService.MyStats t) {
        View root = getWindow().getDecorView();
        Views.field(root, R.id.field_stat_week, R.string.stat_shifts_week,
                getString(R.string.stat_shift_fmt, t.shiftsThisWeek));
        Views.field(root, R.id.field_stat_hours, R.string.stat_hours_month,
                getString(R.string.stat_hours_fmt, t.hoursThisMonth));
        Views.field(root, R.id.field_stat_done, R.string.stat_done_month,
                getString(R.string.stat_shift_fmt, t.completedThisMonth));
        Views.donDuongKe(root, R.id.field_stat_week);
    }

    private void bindDiem(CaregiverRating r) {
        TextView tv = findViewById(R.id.tv_my_rating);
        if (r == null || r.ratingCount == 0 || r.avgRating == null) {
            tv.setText(R.string.rating_none);
            return;
        }
        tv.setText(getString(R.string.rating_summary_fmt,
                r.avgRating.setScale(1, java.math.RoundingMode.HALF_UP).toPlainString(),
                r.ratingCount));
    }

    private void bindNhanXet(List<ShiftFeedback> ds) {
        LinearLayout box = findViewById(R.id.container_feedback);
        box.removeAllViews();
        for (ShiftFeedback f : ds) {
            View row = getLayoutInflater().inflate(R.layout.item_feedback, box, false);
            Views.text(row, R.id.tv_fb_rating, String.valueOf(f.rating));
            Views.text(row, R.id.tv_fb_comment, f.comment);
            Views.text(row, R.id.tv_fb_meta, f.patientName + " · "
                    + (f.shiftStart == null ? "" : Dates.fmtDate(f.shiftStart.toLocalDate())));

            Views.show(row, R.id.tv_fb_status, false);
            Views.show(row, R.id.tv_fb_handling, false);
            box.addView(row);
        }
    }

    private View dongTrong(int stringRes) {
        TextView tv = new TextView(this);
        tv.setText(stringRes);
        tv.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
        tv.setAlpha(0.6f);
        return tv;
    }

    private void bindSkills(List<Skill> skills) {
        ChipGroup group = findViewById(R.id.chip_group_skills);
        group.removeAllViews();
        for (Skill s : skills) {
            Chip chip = new Chip(this);
            chip.setText(s.skillName);
            chip.setCheckable(false);
            chip.setClickable(false);
            group.addView(chip);
        }
    }

    private void onStatusPicked(List<Integer> ids) {
        if (me == null || ids.isEmpty()) {
            return;
        }
        int id = ids.get(0);
        CaregiverStatus target = id == R.id.chip_status_busy ? CaregiverStatus.BUSY
                : id == R.id.chip_status_leave ? CaregiverStatus.ON_LEAVE
                : CaregiverStatus.AVAILABLE;
        if (target == me.status) {
            return;
        }
        callService(() -> {
            service.changeStatus(me.caregiverId, target, null);
            return true;
        }, ok -> {
            me.status = target;
            snack(getString(R.string.profile_status_changed, target.label()));
        });
    }
}
