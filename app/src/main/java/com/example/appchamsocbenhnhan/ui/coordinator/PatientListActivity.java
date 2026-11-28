package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class PatientListActivity extends BaseActivity {

    private final PatientService service = new PatientService();

    private SimpleAdapter<Patient> adapter;
    private TextView tvEmpty;
    private String keyword;
    private EntityStatus filter = EntityStatus.ACTIVE;

    private final android.os.Handler debounce = new android.os.Handler();
    private Runnable pending;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_list);

        tvEmpty = findViewById(R.id.tv_patient_empty);
        RecyclerView list = findViewById(R.id.list_patients);
        adapter = new SimpleAdapter<>(R.layout.item_patient, this::bindRow,
                p -> open(PatientDetailActivity.class,
                        PatientDetailActivity.EXTRA_PATIENT_ID, p.patientId));
        Views.vertical(list, adapter);

        TextInputEditText search = findViewById(R.id.et_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                keyword = e.toString().trim();
                if (pending != null) {
                    debounce.removeCallbacks(pending);
                }
                pending = PatientListActivity.this::load;
                debounce.postDelayed(pending, 350);
            }
        });

        ChipGroup chips = findViewById(R.id.chip_group_patient_filter);
        chips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            filter = id == R.id.chip_patient_active ? EntityStatus.ACTIVE
                    : id == R.id.chip_patient_inactive ? EntityStatus.INACTIVE : null;
            load();
        });
        chips.check(R.id.chip_patient_active);

        ExtendedFloatingActionButton fab = findViewById(R.id.fab_add_patient);
        fab.setOnClickListener(v -> open(PatientFormActivity.class));

        BottomNav.attach(this, R.id.nav_patients);
    }

    private void bindRow(View row, Patient p, int position) {
        Views.text(row, R.id.tv_patient_name, p.fullName);
        Views.text(row, R.id.tv_patient_meta, meta(p));
        Views.show(row, R.id.tv_patient_next, false);

        TextView status = row.findViewById(R.id.tv_patient_status);
        boolean active = p.isActive();
        status.setText(active ? R.string.patient_status_active : R.string.patient_status_inactive);
        status.setTextColor(getColor(active ? R.color.status_completed : R.color.status_cancelled));
        status.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getColor(active ? R.color.status_completed_bg : R.color.status_cancelled_bg)));
    }

    private String meta(Patient p) {
        StringBuilder sb = new StringBuilder();
        if (p.gender != null) {
            sb.append(p.gender.label());
        }
        if (p.age() >= 0) {
            noi(sb).append(getString(R.string.patient_age_fmt, p.age()));
        }
        if (p.districtName != null) {
            noi(sb).append(p.districtName);
        }
        return sb.toString();
    }

    private static StringBuilder noi(StringBuilder sb) {
        if (sb.length() > 0) {
            sb.append(" · ");
        }
        return sb;
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.search(keyword, filter), (List<Patient> items) -> {
            adapter.submit(items);
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
