package com.example.appchamsocbenhnhan.ui.admin;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.Proficiency;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class CaregiverSkillsActivity extends BaseActivity {

    public static final String EXTRA_CAREGIVER_ID = "caregiver_id";

    private final CaregiverService service = new CaregiverService();

    private long caregiverId;
    private SimpleAdapter<Skill> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_caregiver_skills);
        caregiverId = getIntent().getLongExtra(EXTRA_CAREGIVER_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        View callout = findViewById(R.id.callout_skills);
        ((TextView) callout.findViewById(R.id.callout_title))
                .setText(R.string.cg_skills_title);
        ((TextView) callout.findViewById(R.id.callout_message))
                .setText(R.string.cg_skills_effect);

        adapter = new SimpleAdapter<>(R.layout.item_skill_toggle, this::bind, null);
        Views.vertical(findViewById(R.id.list_skills), adapter);

        findViewById(R.id.btn_save_skills).setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.skillMatrix(caregiverId), items -> adapter.submit(items));
    }

    private void bind(View row, Skill s, int position) {
        MaterialSwitch sw = row.findViewById(R.id.sw_skill);
        ChipGroup group = row.findViewById(R.id.chip_group_proficiency);

        sw.setOnCheckedChangeListener(null);
        sw.setText(s.skillName);
        sw.setChecked(s.owned);
        group.setVisibility(s.owned ? View.VISIBLE : View.GONE);

        group.setOnCheckedStateChangeListener(null);
        int checkId = s.proficiency == Proficiency.ADVANCED ? R.id.chip_prof_adv
                : s.proficiency == Proficiency.BASIC ? R.id.chip_prof_basic
                : R.id.chip_prof_inter;
        group.check(checkId);

        sw.setOnCheckedChangeListener((b, checked) -> {
            b.setEnabled(false);
            callService(() -> {
                service.setSkill(caregiverId, s.skillId, checked, s.proficiency);
                return true;
            }, ok -> {
                s.owned = checked;
                group.setVisibility(checked ? View.VISIBLE : View.GONE);
            }, () -> {
                b.setEnabled(true);

                onResume();
            });
        });

        group.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty() || !s.owned) {
                return;
            }
            int id = ids.get(0);
            Proficiency p = id == R.id.chip_prof_adv ? Proficiency.ADVANCED
                    : id == R.id.chip_prof_basic ? Proficiency.BASIC
                    : Proficiency.INTERMEDIATE;
            callService(() -> {
                service.setSkill(caregiverId, s.skillId, true, p);
                return true;
            }, ok -> s.proficiency = p);
        });
    }
}
