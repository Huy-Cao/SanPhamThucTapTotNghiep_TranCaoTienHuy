package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Incident;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class IncidentListActivity extends BaseActivity {

    private final IncidentService service = new IncidentService();

    private SimpleAdapter<Incident> adapter;
    private TextView tvEmpty;
    private IncidentStatus status;
    private Severity severity;
    private boolean chiDangMo = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incident_list);

        BottomNav.attach(this, R.id.nav_incidents);

        tvEmpty = findViewById(R.id.tv_incident_empty);
        adapter = new SimpleAdapter<>(R.layout.item_incident, this::bind,
                i -> open(IncidentDetailActivity.class,
                        IncidentDetailActivity.EXTRA_INCIDENT_ID, i.incidentId));
        Views.vertical(findViewById(R.id.list_incidents), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_incident_filter);
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            if (id == R.id.chip_inc_critical) {
                status = null;
                severity = Severity.CRITICAL;
                chiDangMo = true;
            } else if (id == R.id.chip_inc_all) {
                status = null;
                severity = null;

                chiDangMo = false;
            } else {
                status = null;
                severity = null;
                chiDangMo = true;
            }
            load();
        });
    }

    private void bind(View row, Incident i, int position) {
        Views.text(row, R.id.tv_inc_type, i.type == null ? "" : i.type.label());
        Views.text(row, R.id.tv_inc_patient,
                getString(R.string.incident_reported_by, i.patientName, i.reporterName));
        Views.text(row, R.id.tv_inc_desc, i.description);
        Views.text(row, R.id.tv_inc_time, Dates.timeAgo(i.occurredAt));

        StatusPill.apply(row.findViewById(R.id.tv_inc_severity), i.severity);
        StatusPill.apply(row.findViewById(R.id.tv_inc_status), i.status);

        View bar = row.findViewById(R.id.bar_severity);
        int color = i.severity == Severity.CRITICAL ? R.color.severity_critical
                : i.severity == Severity.HIGH ? R.color.severity_high
                : i.severity == Severity.MEDIUM ? R.color.severity_medium
                : R.color.severity_low;
        bar.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(getColor(color)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.list(status, severity, 100, chiDangMo), (List<Incident> items) -> {
            adapter.submit(items);
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
