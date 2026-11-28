package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.ShiftAdapter;

import java.time.LocalDate;
import java.util.List;

public class CaregiverHomeActivity extends BaseActivity {

    private final ShiftExecutionService service = new ShiftExecutionService();

    private SwipeRefreshLayout refresh;
    private RecyclerView listToday;
    private ShiftAdapter adapter;
    private TextView tvName;
    private TextView tvDate;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_caregiver_home);

        tvName = findViewById(R.id.tv_caregiver_name);
        tvDate = findViewById(R.id.tv_home_date);
        tvEmpty = findViewById(R.id.tv_home_empty);
        refresh = findViewById(R.id.refresh_home);
        listToday = findViewById(R.id.list_today);

        adapter = new ShiftAdapter(shift ->
                open(ShiftDetailActivity.class, ShiftDetailActivity.EXTRA_SHIFT_ID, shift.shiftId));
        listToday.setLayoutManager(new LinearLayoutManager(this));
        listToday.setAdapter(adapter);
        listToday.setNestedScrollingEnabled(false);

        if (refresh != null) {
            refresh.setOnRefreshListener(this::load);
        }

        findViewById(R.id.btn_notifications).setOnClickListener(v ->
                open(com.example.appchamsocbenhnhan.ui.common.NotificationsActivity.class));

        BottomNav.attach(this, R.id.nav_schedule);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Session.isLoggedIn()) {
            tvName.setText(Session.user().displayName());
            tvDate.setText(Dates.friendlyDay(LocalDate.now()));
            load();
        }
    }

    private void loadPending() {
        View card = findViewById(R.id.card_pending_shift);
        View title = findViewById(R.id.tv_pending_title);
        if (card == null || title == null) {
            return;
        }
        callService(() -> service.myShiftsByStatus(
                java.util.Collections.singletonList(ShiftStatus.ASSIGNED), 1),
                (List<Shift> cho) -> {
                    boolean co = !cho.isEmpty();
                    card.setVisibility(co ? View.VISIBLE : View.GONE);
                    title.setVisibility(co ? View.VISIBLE : View.GONE);
                    if (!co) {
                        return;
                    }
                    Shift s = cho.get(0);
                    ((TextView) findViewById(R.id.tv_pending_main)).setText(
                            s.patientName + " · " + Dates.fmtDate(s.startAt.toLocalDate())
                          + ", " + Dates.fmtTime(s.startAt) + "–" + Dates.fmtTime(s.endAt));
                    ((TextView) findViewById(R.id.tv_pending_meta)).setText(
                            (s.serviceName == null ? "" : s.serviceName + " · ")
                          + (s.patientAddress == null ? "" : s.patientAddress));

                    View nutNhan = findViewById(R.id.btn_quick_accept);
                    nutNhan.setOnClickListener(v -> {

                        setBusy(nutNhan, true);
                        callService(() -> {
                            service.acceptShift(s.shiftId);
                            return true;
                        }, ok -> {
                            toast(getString(R.string.shift_accepted_toast));
                            load();
                        }, () -> setBusy(nutNhan, false));
                    });

                    findViewById(R.id.btn_quick_reject).setOnClickListener(v ->
                            open(ShiftDetailActivity.class,
                                    ShiftDetailActivity.EXTRA_SHIFT_ID, s.shiftId));
                });
    }

    private void load() {
        loadPending();
        napBaOThongKe();
        callService(
                service::myShiftsToday,
                (List<Shift> shifts) -> {
                    adapter.submit(shifts);
                    tvEmpty.setVisibility(shifts.isEmpty() ? View.VISIBLE : View.GONE);
                    listToday.setVisibility(shifts.isEmpty() ? View.GONE : View.VISIBLE);
                },
                () -> {
                    if (refresh != null) {
                        refresh.setRefreshing(false);
                    }
                });
    }

    private void napBaOThongKe() {
        View week = findViewById(R.id.tile_week);
        View hours = findViewById(R.id.tile_hours);
        View done = findViewById(R.id.tile_done);
        if (week == null || hours == null || done == null) {
            return;
        }
        callService(service::myStats, (ShiftExecutionService.MyStats t) -> {
            oThongKe(week, String.valueOf(t.shiftsThisWeek),
                    getString(R.string.home_stat_this_week));
            oThongKe(hours, String.format(java.util.Locale.US, "%.1f", t.hoursThisMonth),
                    getString(R.string.home_stat_hours));
            oThongKe(done, String.valueOf(t.completedThisMonth),
                    getString(R.string.home_stat_completed));
        });
    }

    private void oThongKe(View tile, String soLieu, String nhan) {
        ((TextView) tile.findViewById(R.id.tv_stat_value)).setText(soLieu);
        ((TextView) tile.findViewById(R.id.tv_stat_label)).setText(nhan);
    }
}
