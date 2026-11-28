package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Incident;
import com.example.appchamsocbenhnhan.data.model.IncidentUpdate;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class IncidentDetailActivity extends FormActivity {

    public static final String EXTRA_INCIDENT_ID = "incident_id";

    private final IncidentService service = new IncidentService();

    private long incidentId;
    private Incident incident;
    private SimpleAdapter<IncidentUpdate> timeline;
    private MaterialButton btnPrimary;
    private MaterialButton btnSecondary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incident_detail);
        incidentId = getIntent().getLongExtra(EXTRA_INCIDENT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        timeline = new SimpleAdapter<>(R.layout.part_timeline_step, this::bindStep, null);
        Views.vertical(findViewById(R.id.list_inc_timeline), timeline);

        btnPrimary = findViewById(R.id.btn_inc_resolve);
        btnSecondary = findViewById(R.id.btn_inc_take);
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.byId(incidentId), this::bind);
        callService(() -> service.timeline(incidentId), items -> timeline.submit(items));
    }

    private void bind(Incident i) {
        incident = i;
        ((TextView) findViewById(R.id.tv_inc_detail_type))
                .setText(i.type == null ? "" : i.type.label());
        ((TextView) findViewById(R.id.tv_inc_detail_desc)).setText(i.description);
        StatusPill.apply(findViewById(R.id.tv_inc_detail_severity), i.severity);

        View root = getWindow().getDecorView();
        Views.field(root, R.id.field_inc_patient, R.string.incident_patient, i.patientName);
        Views.field(root, R.id.field_inc_reporter, R.string.incident_reporter, i.reporterName);
        Views.field(root, R.id.field_inc_time, R.string.incident_time,
                i.occurredAt == null ? null : Dates.fmtDateTime(i.occurredAt));
        Views.field(root, R.id.field_inc_assignee, R.string.incident_assignee, i.assigneeName);
        Views.donDuongKe(root, R.id.field_inc_patient);

        if (i.resolution != null) {
            setText(R.id.et_inc_resolution, i.resolution);
        }
        bindActions(i);
    }

    private void bindActions(Incident i) {
        btnPrimary.setVisibility(View.VISIBLE);
        btnSecondary.setVisibility(View.GONE);
        View resolutionBox = findViewById(R.id.til_inc_resolution);

        if (i.status == IncidentStatus.OPEN) {
            btnSecondary.setVisibility(View.VISIBLE);
            btnSecondary.setText(R.string.incident_take);
            btnSecondary.setOnClickListener(v -> take());

            btnPrimary.setText(R.string.incident_resolve);
            btnPrimary.setOnClickListener(v -> move(IncidentStatus.RESOLVED));

        } else if (i.status == IncidentStatus.INVESTIGATING) {
            btnPrimary.setText(R.string.incident_resolve);
            btnPrimary.setOnClickListener(v -> move(IncidentStatus.RESOLVED));

        } else if (i.status == IncidentStatus.RESOLVED) {
            btnPrimary.setText(R.string.incident_close);
            btnPrimary.setOnClickListener(v -> move(IncidentStatus.CLOSED));

        } else {

            btnPrimary.setVisibility(View.GONE);
            if (resolutionBox != null) {
                resolutionBox.setEnabled(false);
            }
            findViewById(R.id.et_inc_resolution).setEnabled(false);
        }
    }

    private void take() {
        callService(() -> {
            service.takeOwnership(incidentId);
            return true;
        }, ok -> {
            toast(getString(R.string.incident_taken));
            onResume();
        });
    }

    private void move(IncidentStatus to) {
        hideKeyboard();
        String note = textOf(R.id.et_inc_resolution);
        if (to.requiresResolution() && isBlank(note)) {
            setError(R.id.til_inc_resolution, getString(R.string.incident_err_resolution));
            return;
        }
        setError(R.id.til_inc_resolution, null);

        confirm(getString(R.string.incident_confirm_title, to.label()),
                getString(R.string.incident_confirm_msg),
                getString(R.string.action_confirm),
                () -> callService(() -> {
                    service.changeStatus(incidentId, to, note);
                    return true;
                }, ok -> {
                    toast(getString(R.string.incident_status_changed, to.label()));
                    onResume();
                }));
    }

    private void bindStep(View row, IncidentUpdate u, int position) {
        Views.text(row, R.id.tv_step_title,
                u.toStatus == null ? "" : u.toStatus.label());
        Views.text(row, R.id.tv_step_meta,
                u.updatedByName + " · " + Dates.fmtDateTime(u.updatedAt));
        Views.text(row, R.id.tv_step_note, u.actionNote);
    }
}
