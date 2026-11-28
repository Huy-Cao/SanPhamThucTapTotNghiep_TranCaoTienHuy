package com.example.appchamsocbenhnhan.ui.family;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class FamilyCaregiverActivity extends BaseActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private final FamilyService service = new FamilyService();
    private final CaregiverService caregivers = new CaregiverService();

    private long patientId;
    private SimpleAdapter<Shift> shiftAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_family_caregiver);
        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        shiftAdapter = new SimpleAdapter<>(R.layout.part_schedule_row, this::bindShift, null);
        Views.vertical(findViewById(R.id.list_fam_cg_shifts), shiftAdapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.currentCaregiver(patientId), this::bind);
        callService(() -> service.upcomingShifts(patientId, 10),
                items -> {
                    shiftAdapter.submit(items);
                    Views.show(findViewById(android.R.id.content),
                            R.id.tv_fam_cg_empty, items.isEmpty());
                });
    }

    private void bind(Caregiver g) {
        if (g == null) {
            ((TextView) findViewById(R.id.tv_fam_cg_name))
                    .setText(R.string.family_cg_none);
            return;
        }
        ((TextView) findViewById(R.id.tv_fam_cg_name)).setText(g.fullName);
        ((TextView) findViewById(R.id.tv_fam_cg_exp))
                .setText(getString(R.string.family_cg_exp, g.yearsOfExp));

        callService(() -> caregivers.skillsOf(g.caregiverId), this::bindSkills);
    }

    private void bindSkills(List<Skill> skills) {
        ChipGroup group = findViewById(R.id.chip_group_fam_skills);
        group.removeAllViews();
        for (Skill s : skills) {
            Chip chip = new Chip(this);
            chip.setText(s.skillName);
            chip.setCheckable(false);
            chip.setClickable(false);
            group.addView(chip);
        }
    }

    private void bindShift(View row, Shift s, int position) {
        Views.text(row, R.id.tv_row_start, Dates.fmtTime(s.startAt));
        Views.text(row, R.id.tv_row_end, Dates.fmtTime(s.endAt));
        Views.text(row, R.id.tv_row_patient, Dates.friendlyDay(s.startAt.toLocalDate()));
        Views.text(row, R.id.tv_row_service, s.serviceName);
        Views.show(row, R.id.btn_row_assign, false);
        StatusPill.apply(row.findViewById(R.id.tv_row_status), s.status);
    }
}
