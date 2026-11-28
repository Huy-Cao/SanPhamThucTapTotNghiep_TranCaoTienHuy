package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.appchamsocbenhnhan.ui.common.Views;
import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.service.DashboardService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.ShiftAdapter;

import java.time.LocalDate;
import java.util.List;

public class CoordinatorDashboardActivity extends BaseActivity {

    private final DashboardService service = new DashboardService();

    private SwipeRefreshLayout refresh;
    private ShiftAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coordinator_dashboard);

        ((TextView) findViewById(R.id.tv_dash_date))
                .setText(Dates.friendlyDay(LocalDate.now()));

        refresh = findViewById(R.id.refresh_dashboard);
        if (refresh != null) {
            refresh.setOnRefreshListener(this::load);
        }

        com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton fab =
                findViewById(R.id.fab_new_shift);
        if (fab != null) {
            fab.setOnClickListener(v -> open(ShiftFormActivity.class));
        }

        View viewAll = findViewById(R.id.btn_view_schedule);
        if (viewAll != null) {
            viewAll.setOnClickListener(v -> open(ScheduleCalendarActivity.class));
        }

        View btnLeaves = findViewById(R.id.btn_dash_leaves);
        if (btnLeaves != null) {
            btnLeaves.setOnClickListener(v -> open(LeaveListActivity.class));
        }
        View btnAlerts = findViewById(R.id.btn_dash_alerts);
        if (btnAlerts != null) {
            btnAlerts.setOnClickListener(v -> open(CareAlertsActivity.class));
        }
        View btnForecast = findViewById(R.id.btn_dash_forecast);
        if (btnForecast != null) {
            btnForecast.setOnClickListener(v -> open(StaffingForecastActivity.class));
        }

        View btnFeedback = findViewById(R.id.btn_dash_feedback);
        if (btnFeedback != null) {
            btnFeedback.setOnClickListener(v -> open(FeedbackListActivity.class));
        }
        View btnTemplates = findViewById(R.id.btn_dash_templates);
        if (btnTemplates != null) {
            btnTemplates.setOnClickListener(v -> open(NoteTemplateListActivity.class));
        }

        View btnReminders = findViewById(R.id.btn_dash_reminders);
        if (btnReminders != null) {
            btnReminders.setOnClickListener(v -> runReminders());
        }

        View btnTimesheets = findViewById(R.id.btn_dash_timesheets);
        if (btnTimesheets != null) {
            btnTimesheets.setOnClickListener(v -> open(TimesheetListActivity.class));
        }
        View btnInvoices = findViewById(R.id.btn_dash_invoices);
        if (btnInvoices != null) {
            btnInvoices.setOnClickListener(v -> open(InvoiceListActivity.class));
        }
        View btnRequests = findViewById(R.id.btn_dash_requests);
        if (btnRequests != null) {
            btnRequests.setOnClickListener(v -> open(RequestListActivity.class));
        }
        View btnClaims = findViewById(R.id.btn_dash_claims);
        if (btnClaims != null) {
            btnClaims.setOnClickListener(v -> open(ClaimListActivity.class));
        }

        RecyclerView list = findViewById(R.id.list_today);
        adapter = new ShiftAdapter(s -> {
            if (s.caregiverId == null) {
                AssignCaregiverActivity.start(this, s.shiftId);
            }
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        list.setNestedScrollingEnabled(false);

        BottomNav.attach(this, R.id.nav_dashboard);

    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(service::summary, this::bindSummary,
                () -> {
                    if (refresh != null) {
                        refresh.setRefreshing(false);
                    }
                });
        callService(service::todaySchedule, (List<Shift> shifts) -> {
            adapter.submit(shifts);
            Views.show(findViewById(android.R.id.content), R.id.tv_today_empty,
                    shifts.isEmpty());
        });
    }

    private void bindSummary(DashboardService.Summary s) {

        setMetric(R.id.metric_unassigned, s.unassignedShifts,
                R.string.dash_unassigned, R.drawable.ic_open_shift);
        setMetric(R.id.metric_requests, s.pendingRequests,
                R.string.dash_pending_request, R.drawable.ic_assignment_ind);
        setMetric(R.id.metric_incidents, s.openIncidents,
                R.string.dash_open_incident, R.drawable.ic_warning);
        setMetric(R.id.metric_certs, s.expiringCertificates,
                R.string.dash_expiring_cert, R.drawable.ic_verified);

        View callout = findViewById(R.id.callout_critical);
        if (callout != null) {
            boolean show = s.criticalIncidents > 0 || s.stuckInProgress > 0;
            callout.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                TextView title = callout.findViewById(R.id.callout_title);
                TextView msg = callout.findViewById(R.id.callout_message);
                if (s.criticalIncidents > 0) {
                    title.setText(R.string.dash_critical_title);
                    msg.setText(getString(R.string.dash_critical_msg, s.criticalIncidents));
                } else {
                    title.setText(R.string.dash_stuck_title);
                    msg.setText(getString(R.string.dash_stuck_msg, s.stuckInProgress));
                }
            }
        }
    }

    private void runReminders() {
        callService(() -> new com.example.appchamsocbenhnhan.domain.service
                        .ReminderService().run(),
                s -> new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.reminder_result_title)
                        .setMessage(getString(R.string.reminder_result_msg, s.sent,
                                s.totalSkipped(), s.skippedDuplicate,
                                s.skippedDailyLimit, s.skippedQuietHours))
                        .setPositiveButton(R.string.action_close, null)
                        .show());
    }

    private void setMetric(int containerId, int value, int labelRes,

                           int iconRes) {
        View v = findViewById(containerId);
        if (v == null) {
            return;
        }
        ((TextView) v.findViewById(R.id.tv_metric_value)).setText(String.valueOf(value));
        ((TextView) v.findViewById(R.id.tv_metric_label)).setText(labelRes);
        ((android.widget.ImageView) v.findViewById(R.id.iv_metric_icon))
                .setImageResource(iconRes);

        v.setOnClickListener(x -> {
            if (containerId == R.id.metric_unassigned) {
                open(ScheduleCalendarActivity.class);
            } else if (containerId == R.id.metric_incidents) {
                open(IncidentListActivity.class);
            } else if (containerId == R.id.metric_certs) {
                open(com.example.appchamsocbenhnhan.ui.admin.CaregiverListActivity.class);
            } else {
                open(PatientListActivity.class);
            }
        });
    }

}
