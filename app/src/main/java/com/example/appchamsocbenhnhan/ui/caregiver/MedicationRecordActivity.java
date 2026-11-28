package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.Medication;
import com.example.appchamsocbenhnhan.data.model.MedicationAdministration;
import com.example.appchamsocbenhnhan.domain.model.AdministrationStatus;
import com.example.appchamsocbenhnhan.domain.service.MedicationService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MedicationRecordActivity extends BaseActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";

    private final MedicationService service = new MedicationService();

    private SimpleAdapter<Medication> adapter;
    private TextView tvEmpty;
    private TextView tvProgress;
    private long shiftId;

    private final Map<Long, MedicationAdministration> recorded = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medication_record);

        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);
        tvEmpty = findViewById(R.id.tv_med_record_empty);
        tvProgress = findViewById(R.id.tv_med_progress);

        adapter = new SimpleAdapter<>(R.layout.item_medication_record, this::bind, null);
        Views.vertical(findViewById(R.id.list_med_record), adapter);
        load();
    }

    private void bind(View row, Medication m, int position) {
        Views.text(row, R.id.tv_mr_name, m.display());
        Views.text(row, R.id.tv_mr_instruction,
                m.instruction == null ? m.frequency : m.instruction);

        MedicationAdministration done = recorded.get(m.medicationId);
        TextView pill = row.findViewById(R.id.tv_mr_status);
        pill.setVisibility(done == null ? View.GONE : View.VISIBLE);
        if (done != null) {
            pill.setText(done.status == null ? "" : done.status.label());
        }

        boolean hasReason = done != null && done.reason != null && !done.reason.isEmpty();
        Views.show(row, R.id.tv_mr_reason, hasReason);
        if (hasReason) {
            Views.text(row, R.id.tv_mr_reason, done.reason);
        }

        row.findViewById(R.id.btn_mr_record).setOnClickListener(v -> askRecord(m));
    }

    private void askRecord(Medication m) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_l);
        box.setPadding(pad, pad, pad, 0);

        List<String> labels = new ArrayList<>();
        for (AdministrationStatus s : AdministrationStatus.values()) {
            labels.add(s.label());
        }
        Spinner spStatus = new Spinner(this);
        spStatus.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, labels));

        EditText reason = new EditText(this);
        reason.setHint(R.string.medication_reason_hint);
        EditText words = new EditText(this);
        words.setHint(R.string.medication_words_hint);

        box.addView(spStatus);
        box.addView(reason);
        box.addView(words);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.medication_pick_status)
                .setMessage(m.display())
                .setView(box)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    AdministrationStatus st = AdministrationStatus.values()[
                            spStatus.getSelectedItemPosition()];
                    callService(() -> service.record(shiftId, m.medicationId, st,
                                    LocalDateTime.now(), reason.getText().toString(),
                                    words.getText().toString()),
                            id -> {
                                toast(getString(R.string.medication_recorded));
                                load();
                            });
                })
                .show();
    }

    private void load() {
        callService(() -> service.forMyShift(shiftId), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
            loadRecords(list.size());
        });
    }

    private void loadRecords(int total) {
        callService(() -> service.recordsOfShift(shiftId), list -> {
            recorded.clear();
            for (MedicationAdministration a : list) {
                recorded.put(a.medicationId, a);
            }
            tvProgress.setText(getString(R.string.medication_progress_fmt,
                    recorded.size(), total));
            adapter.notifyDataSetChanged();
        });
    }
}
