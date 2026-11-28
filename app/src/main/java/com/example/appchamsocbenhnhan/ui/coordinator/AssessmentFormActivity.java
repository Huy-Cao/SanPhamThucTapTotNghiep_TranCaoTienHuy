package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.Assessment;
import com.example.appchamsocbenhnhan.domain.model.AdlLevel;
import com.example.appchamsocbenhnhan.domain.service.AssessmentService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class AssessmentFormActivity extends FormActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private final AssessmentService service = new AssessmentService();

    private long patientId;
    private SimpleAdapter<AdlDomain> adapter;
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assessment_form);
        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new SimpleAdapter<>(R.layout.item_adl_domain, this::bindDomain, null);
        Views.vertical(findViewById(R.id.list_domains), adapter);

        btnSave = findViewById(R.id.btn_save_assessment);
        btnSave.setOnClickListener(v -> save());

        load();
    }

    private void load() {

        callService(() -> service.current(patientId), current -> {
            if (current != null && current.items != null && !current.items.isEmpty()) {
                adapter.submit(current.items);
                bindHeader(current);
            } else {
                callService(service::blankSheet, sheet -> {
                    adapter.submit(sheet);
                    bindHeader(null);
                });
            }
        });
    }

    private void bindHeader(Assessment current) {
        View callout = findViewById(R.id.callout_version);
        TextView title = callout.findViewById(R.id.callout_title);
        TextView msg = callout.findViewById(R.id.callout_message);

        if (current == null) {
            title.setText(R.string.assess_first_title);
            msg.setText(R.string.assess_first_msg);
        } else {
            title.setText(getString(R.string.assess_next_version, current.versionNo + 1));
            msg.setText(R.string.assess_new_version_hint);
            setText(R.id.et_assess_summary, current.summary);
        }
    }

    private void bindDomain(View row, AdlDomain d, int position) {
        Views.text(row, R.id.tv_domain_name, d.domainName);

        ChipGroup group = row.findViewById(R.id.chip_group_level);
        group.setOnCheckedStateChangeListener(null);

        int checkId = View.NO_ID;
        if (d.level == AdlLevel.INDEPENDENT) {
            checkId = R.id.chip_level_independent;
        } else if (d.level == AdlLevel.NEEDS_SUPERVISION) {
            checkId = R.id.chip_level_supervision;
        } else if (d.level == AdlLevel.NEEDS_ASSISTANCE) {
            checkId = R.id.chip_level_assistance;
        } else if (d.level == AdlLevel.DEPENDENT) {
            checkId = R.id.chip_level_dependent;
        }
        if (checkId == View.NO_ID) {
            group.clearCheck();
        } else {
            group.check(checkId);
        }

        group.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) {
                d.level = null;
                return;
            }
            int id = ids.get(0);
            d.level = id == R.id.chip_level_independent ? AdlLevel.INDEPENDENT
                    : id == R.id.chip_level_supervision ? AdlLevel.NEEDS_SUPERVISION
                    : id == R.id.chip_level_assistance ? AdlLevel.NEEDS_ASSISTANCE
                    : AdlLevel.DEPENDENT;
        });
    }

    private void save() {
        hideKeyboard();
        List<AdlDomain> items = adapter.items();

        StringBuilder missing = new StringBuilder();
        for (AdlDomain d : items) {
            if (d.level == null) {
                if (missing.length() > 0) {
                    missing.append(", ");
                }
                missing.append(d.domainName);
            }
        }
        if (missing.length() > 0) {
            snack(getString(R.string.assess_err_level, missing.toString()));
            return;
        }

        String summary = textOf(R.id.et_assess_summary);
        setBusy(btnSave, true);
        callService(() -> service.save(patientId, items, summary), id -> {
            toast(getString(R.string.assess_saved));
            finish();
        }, () -> setBusy(btnSave, false));
    }
}
