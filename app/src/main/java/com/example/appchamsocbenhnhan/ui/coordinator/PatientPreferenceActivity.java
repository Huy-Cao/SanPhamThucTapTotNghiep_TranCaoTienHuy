package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.PatientPreference;
import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.PreferenceService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.ArrayList;
import java.util.List;

public class PatientPreferenceActivity extends BaseActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private final PreferenceService service = new PreferenceService();
    private final CaregiverService caregiverService = new CaregiverService();

    private SimpleAdapter<PatientPreference> adapter;
    private TextView tvEmpty;
    private long patientId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_preference);

        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);
        tvEmpty = findViewById(R.id.tv_preference_empty);

        adapter = new SimpleAdapter<>(R.layout.item_preference, this::bind, null);
        Views.vertical(findViewById(R.id.list_preferences), adapter);

        findViewById(R.id.btn_pref_add).setOnClickListener(v -> askAdd());
        load();
    }

    private void bind(View row, PatientPreference f, int position) {
        Views.text(row, R.id.tv_pref_name, f.caregiverName);
        Views.text(row, R.id.tv_pref_reason, f.reason);
        Views.text(row, R.id.tv_pref_by, getString(R.string.preference_by_fmt,
                f.createdByName, Dates.fmtDateTime(f.createdAt)));

        TextView pill = row.findViewById(R.id.tv_pref_kind);
        pill.setText(f.kind == null ? "" : f.kind.label());

        row.findViewById(R.id.btn_pref_revoke).setOnClickListener(v -> askRevoke(f));
    }

    private void askAdd() {
        callService(() -> caregiverService.search(null, null), list -> showAddDialog(list));
    }

    private void showAddDialog(List<Caregiver> caregivers) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_l);
        box.setPadding(pad, pad, pad, 0);

        List<String> names = new ArrayList<>();
        for (Caregiver g : caregivers) {
            names.add(g.fullName);
        }
        Spinner spCaregiver = new Spinner(this);
        spCaregiver.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, names));

        List<String> kinds = new ArrayList<>();
        for (PreferenceKind k : PreferenceKind.values()) {
            kinds.add(k.label());
        }
        Spinner spKind = new Spinner(this);
        spKind.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, kinds));

        EditText etReason = new EditText(this);
        etReason.setHint(R.string.preference_reason_hint);
        etReason.setMinLines(2);

        box.addView(spCaregiver);
        box.addView(spKind);
        box.addView(etReason);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.preference_add_action)
                .setView(box)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    int gi = spCaregiver.getSelectedItemPosition();
                    int ki = spKind.getSelectedItemPosition();
                    if (gi < 0 || gi >= caregivers.size()) {
                        snack(getString(R.string.preference_err_caregiver));
                        return;
                    }
                    long cgId = caregivers.get(gi).caregiverId;
                    PreferenceKind kind = PreferenceKind.values()[ki];
                    String reason = etReason.getText().toString();

                    callService(() -> service.set(patientId, cgId, kind, reason), id -> {
                        toast(getString(R.string.preference_saved));
                        load();
                    });
                })
                .show();
    }

    private void askRevoke(PatientPreference f) {
        EditText input = new EditText(this);
        input.setHint(R.string.preference_revoke_hint);
        input.setMinLines(2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.preference_revoke_action)
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.revoke(f.preferenceId, input.getText().toString());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.preference_revoked));
                            load();
                        }))
                .show();
    }

    private void load() {
        callService(() -> service.forPatient(patientId), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
