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
import com.example.appchamsocbenhnhan.data.model.Medication;
import com.example.appchamsocbenhnhan.domain.model.MedicationRoute;
import com.example.appchamsocbenhnhan.domain.service.MedicationService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MedicationListActivity extends BaseActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private final MedicationService service = new MedicationService();

    private SimpleAdapter<Medication> adapter;
    private TextView tvEmpty;
    private long patientId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medication_list);

        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);
        tvEmpty = findViewById(R.id.tv_medication_empty);

        adapter = new SimpleAdapter<>(R.layout.item_medication, this::bind, null);
        Views.vertical(findViewById(R.id.list_medications), adapter);

        findViewById(R.id.btn_med_add).setOnClickListener(v -> askAdd());
        load();
    }

    private void bind(View row, Medication m, int position) {
        Views.text(row, R.id.tv_med_name, m.display());
        Views.text(row, R.id.tv_med_freq, getString(R.string.medication_freq_fmt,
                m.frequency, m.instruction == null ? "" : m.instruction));
        Views.text(row, R.id.tv_med_meta, getString(R.string.medication_meta_fmt,
                Dates.fmtDate(m.startDate),
                m.prescribedBy == null ? m.createdByName : m.prescribedBy));

        row.findViewById(R.id.btn_med_stop).setOnClickListener(v -> askStop(m));
    }

    private void askAdd() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_l);
        box.setPadding(pad, pad, pad, 0);

        EditText name = new EditText(this);
        name.setHint(R.string.medication_name_hint);
        EditText dose = new EditText(this);
        dose.setHint(R.string.medication_dose_hint);
        EditText freq = new EditText(this);
        freq.setHint(R.string.medication_freq_hint);

        List<String> routes = new ArrayList<>();
        for (MedicationRoute r : MedicationRoute.values()) {
            routes.add(r.label());
        }
        Spinner spRoute = new Spinner(this);
        spRoute.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, routes));

        box.addView(name);
        box.addView(dose);
        box.addView(spRoute);
        box.addView(freq);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.medication_add_action)
                .setView(box)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    Medication m = new Medication();
                    m.patientId = patientId;
                    m.drugName = name.getText().toString();
                    m.dose = dose.getText().toString();
                    m.frequency = freq.getText().toString();
                    m.route = MedicationRoute.values()[spRoute.getSelectedItemPosition()];
                    m.startDate = LocalDate.now();

                    callService(() -> service.create(m), id -> {
                        toast(getString(R.string.medication_saved));
                        load();
                    });
                })
                .show();
    }

    private void askStop(Medication m) {
        EditText input = new EditText(this);
        input.setHint(R.string.medication_stop_hint);
        input.setMinLines(2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.medication_stop_action)
                .setMessage(m.display())
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.stop(m.medicationId, input.getText().toString());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.medication_stopped));
                            load();
                        }))
                .show();
    }

    private void load() {
        callService(() -> service.activeFor(patientId), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
