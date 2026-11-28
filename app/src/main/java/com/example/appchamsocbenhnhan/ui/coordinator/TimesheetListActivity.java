package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Money;
import com.example.appchamsocbenhnhan.data.model.Timesheet;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.TimesheetService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.time.DayOfWeek;
import java.time.LocalDate;

public class TimesheetListActivity extends FormActivity {

    private final TimesheetService service = new TimesheetService();
    private final CaregiverService caregiverService = new CaregiverService();

    private SimpleAdapter<Timesheet> adapter;
    private TextView tvEmpty;
    private boolean isCoordinator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_timesheet_list);

        tvEmpty = findViewById(R.id.tv_timesheet_empty);

        isCoordinator = Session.user().hasRole(RoleCode.COORDINATOR)
                || Session.user().hasRole(RoleCode.ADMIN);

        Views.show(findViewById(android.R.id.content), R.id.til_ts_period, isCoordinator);
        Views.show(findViewById(android.R.id.content), R.id.btn_ts_generate, isCoordinator);

        if (isCoordinator) {
            bindDatePicker(R.id.et_ts_period, null, LocalDate.now().minusDays(1));
            presetDate(R.id.et_ts_period, lastCompletedMonday());
            findViewById(R.id.btn_ts_generate).setOnClickListener(v -> generate());
        }

        adapter = new SimpleAdapter<>(R.layout.item_timesheet, this::bind,
                t -> open(TimesheetDetailActivity.class,
                        TimesheetDetailActivity.EXTRA_TIMESHEET_ID, t.timesheetId));
        Views.vertical(findViewById(R.id.list_timesheets), adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private static LocalDate lastCompletedMonday() {
        LocalDate today = LocalDate.now();
        return today.minusDays(today.getDayOfWeek().getValue() - 1L).minusWeeks(1);
    }

    private void bind(View row, Timesheet t, int position) {
        Views.text(row, R.id.tv_ts_period, getString(R.string.timesheet_period_fmt,
                Dates.fmtDate(t.periodStart), Dates.fmtDate(t.periodEnd)));
        Views.text(row, R.id.tv_ts_who, t.caregiverName);
        Views.text(row, R.id.tv_ts_hours, getString(R.string.timesheet_hours_fmt,
                Money.hours(t.regularHours), Money.hours(t.overtimeHours)));
        Views.text(row, R.id.tv_ts_amount, getString(R.string.timesheet_amount_fmt,
                Money.money(t.totalAmount)));

        ((TextView) row.findViewById(R.id.tv_ts_status))
                .setText(t.status == null ? "" : t.status.label());

        Views.show(row, R.id.tv_ts_warning, false);
    }

    private void generate() {
        LocalDate start = dateOf(R.id.et_ts_period);
        setError(R.id.til_ts_period, null);
        if (start == null) {
            setError(R.id.til_ts_period, getString(R.string.timesheet_err_period));
            return;
        }
        if (start.getDayOfWeek() != DayOfWeek.MONDAY) {
            setError(R.id.til_ts_period, getString(R.string.timesheet_period_label));
            snack(getString(R.string.timesheet_period_label));
            return;
        }

        callService(() -> {

            int n = 0;
            for (com.example.appchamsocbenhnhan.data.model.Caregiver g
                    : caregiverService.search(null, null)) {
                service.generate(g.caregiverId, start, 1);
                n++;
            }
            return n;
        }, n -> {
            toast(getString(R.string.timesheet_generated));
            load();
        });
    }

    private void load() {
        LocalDate start = isCoordinator ? dateOf(R.id.et_ts_period) : null;
        callService(() -> isCoordinator && start != null
                        ? service.byPeriod(start)
                        : service.myTimesheets(50),
                list -> {
                    adapter.submit(list);
                    tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }
}
