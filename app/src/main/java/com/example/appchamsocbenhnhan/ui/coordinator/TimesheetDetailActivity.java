package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Money;
import com.example.appchamsocbenhnhan.data.model.Timesheet;
import com.example.appchamsocbenhnhan.data.model.TimesheetLine;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.service.TimesheetService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class TimesheetDetailActivity extends BaseActivity {

    public static final String EXTRA_TIMESHEET_ID = "timesheet_id";

    private final TimesheetService service = new TimesheetService();

    private SimpleAdapter<TimesheetLine> adapter;
    private TextView tvEmpty;
    private long timesheetId;
    private boolean isCoordinator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_timesheet_detail);

        timesheetId = getIntent().getLongExtra(EXTRA_TIMESHEET_ID, 0);
        tvEmpty = findViewById(R.id.tv_ts_lines_empty);

        isCoordinator = Session.user().hasRole(RoleCode.COORDINATOR)
                || Session.user().hasRole(RoleCode.ADMIN);

        adapter = new SimpleAdapter<>(R.layout.item_timesheet_line, this::bind, this::onLine);
        Views.vertical(findViewById(R.id.list_ts_lines), adapter);

        findViewById(R.id.btn_ts_lock).setOnClickListener(v -> confirmLock());
        load();
    }

    private void bind(View row, TimesheetLine l, int position) {
        Views.text(row, R.id.tv_tsl_date, getString(R.string.timesheet_line_date_fmt,
                Dates.friendlyDay(l.workDate), l.patientName));
        Views.text(row, R.id.tv_tsl_hours, getString(R.string.timesheet_line_hours_fmt,
                Money.hours(l.scheduledHours), Money.hours(l.actualHours),
                Money.hours(l.payableHours)));
        Views.text(row, R.id.tv_tsl_amount, getString(R.string.timesheet_amount_fmt,
                Money.money(l.amount)));

        boolean flagged = l.flag != null;
        row.findViewById(R.id.bar_ts_flag)
                .setVisibility(flagged ? View.VISIBLE : View.INVISIBLE);
        Views.show(row, R.id.tv_tsl_flag, flagged && l.needsReview());
        if (flagged && l.needsReview()) {
            Views.text(row, R.id.tv_tsl_flag,
                    getString(R.string.timesheet_flag_pending_fmt, l.flag.label()));
        }
        boolean hasNote = l.reviewNote != null && !l.reviewNote.trim().isEmpty();
        Views.show(row, R.id.tv_tsl_note, hasNote);
        if (hasNote) {
            Views.text(row, R.id.tv_tsl_note, l.reviewNote);
        }
    }

    private void onLine(TimesheetLine l) {
        if (!isCoordinator || l.flag == null) {
            return;
        }
        EditText input = new EditText(this);
        input.setHint(R.string.timesheet_review_hint);
        input.setMinLines(2);
        if (l.reviewNote != null) {
            input.setText(l.reviewNote);
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.timesheet_review_title)
                .setMessage(l.flag.label())
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> callService(
                        () -> {
                            service.reviewLine(timesheetId, l.lineId,
                                    input.getText().toString());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.timesheet_reviewed));
                            load();
                        }))
                .show();
    }

    private void confirmLock() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.timesheet_lock_action)
                .setMessage(R.string.timesheet_lock_confirm)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.lock(timesheetId);
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.timesheet_locked_toast));
                            load();
                        }))
                .show();
    }

    private void load() {
        callService(() -> service.byId(timesheetId), this::show);
    }

    private void show(Timesheet t) {

        ((TextView) findViewById(R.id.tv_tsd_who)).setText(t.caregiverName);
        ((TextView) findViewById(R.id.tv_tsd_period)).setText(
                getString(R.string.timesheet_period_fmt,
                        Dates.fmtDate(t.periodStart), Dates.fmtDate(t.periodEnd)));
        ((TextView) findViewById(R.id.tv_tsd_hours)).setText(
                getString(R.string.timesheet_hours_fmt,
                        Money.hours(t.regularHours), Money.hours(t.overtimeHours)));
        ((TextView) findViewById(R.id.tv_tsd_amount)).setText(
                getString(R.string.timesheet_amount_fmt, Money.money(t.totalAmount)));

        View root = findViewById(android.R.id.content);
        Views.show(root, R.id.tv_tsd_locked, t.isLocked());
        if (t.isLocked()) {
            Views.text(root, R.id.tv_tsd_locked, getString(R.string.timesheet_locked_fmt,
                    t.lockedByName, Dates.fmtDateTime(t.lockedAt)));
        }
        Views.show(root, R.id.btn_ts_lock, isCoordinator && !t.isLocked());

        adapter.submit(t.lines);
        tvEmpty.setVisibility(t.lines == null || t.lines.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
