package com.example.appchamsocbenhnhan.ui.caregiver;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.domain.model.IncidentType;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;

import java.time.LocalDateTime;

public class IncidentReportActivity extends BaseActivity {

    private static final String EXTRA_PATIENT_ID = "patient_id";
    private static final String EXTRA_SHIFT_ID = "shift_id";

    private final IncidentService service = new IncidentService();

    private long patientId;
    private long shiftId;
    private Severity severity = Severity.MEDIUM;
    private LocalDateTime occurredAt = LocalDateTime.now();

    private ChipGroup typeGroup;
    private TextInputEditText etTime;
    private TextInputEditText etDesc;
    private MaterialButton btnSubmit;

    public static void start(Context ctx, long patientId, long shiftId) {
        Intent i = new Intent(ctx, IncidentReportActivity.class);
        i.putExtra(EXTRA_PATIENT_ID, patientId);
        i.putExtra(EXTRA_SHIFT_ID, shiftId);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incident_report);

        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);
        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        typeGroup = findViewById(R.id.chip_group_type);
        etTime = findViewById(R.id.et_incident_time);
        etDesc = findViewById(R.id.et_incident_desc);
        btnSubmit = findViewById(R.id.btn_submit_incident);

        etTime.setText(Dates.fmtDateTime(occurredAt));

        bindSeverity(R.id.tv_severity_low, Severity.LOW);
        bindSeverity(R.id.tv_severity_medium, Severity.MEDIUM);
        bindSeverity(R.id.tv_severity_high, Severity.HIGH);
        bindSeverity(R.id.tv_severity_critical, Severity.CRITICAL);
        highlightSeverity();

        btnSubmit.setOnClickListener(v -> submit());
    }

    private void bindSeverity(int viewId, Severity s) {
        View v = findViewById(viewId);
        v.setOnClickListener(x -> {
            severity = s;
            highlightSeverity();
        });
    }

    private void highlightSeverity() {
        int[] ids = {R.id.tv_severity_low, R.id.tv_severity_medium,
                R.id.tv_severity_high, R.id.tv_severity_critical};
        Severity[] all = {Severity.LOW, Severity.MEDIUM, Severity.HIGH, Severity.CRITICAL};
        for (int i = 0; i < ids.length; i++) {
            View v = findViewById(ids[i]);
            v.setAlpha(all[i] == severity ? 1f : 0.45f);
            v.setScaleX(all[i] == severity ? 1f : 0.96f);
            v.setScaleY(all[i] == severity ? 1f : 0.96f);
        }
    }

    private void submit() {
        hideKeyboard();
        IncidentType type = selectedType();
        if (type == null) {
            snack(getString(R.string.incident_err_type));
            return;
        }
        String desc = etDesc.getText() == null ? "" : etDesc.getText().toString();

        setBusy(btnSubmit, true);
        callService(() -> service.report(patientId, shiftId > 0 ? shiftId : null,
                        type, severity, occurredAt, desc),
                id -> {
                    toast(getString(severity.isUrgent()
                            ? R.string.incident_sent_urgent : R.string.incident_sent));
                    finish();
                },
                () -> setBusy(btnSubmit, false));
    }

    private IncidentType selectedType() {
        int id = typeGroup.getCheckedChipId();
        if (id == View.NO_ID) {
            return null;
        }
        if (id == R.id.chip_type_fall) {
            return IncidentType.FALL;
        }
        if (id == R.id.chip_type_fever) {
            return IncidentType.FEVER;
        }
        if (id == R.id.chip_type_dizziness) {
            return IncidentType.DIZZINESS;
        }
        if (id == R.id.chip_type_medication) {
            return IncidentType.MISSED_MEDICATION;
        }
        return IncidentType.OTHER;
    }
}
