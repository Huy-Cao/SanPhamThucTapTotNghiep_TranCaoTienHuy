package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.tabs.TabLayout;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.CarePlan;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class ShiftFormActivity extends FormActivity {

    public static final String EXTRA_PLAN_ID = "plan_id";

    private final SchedulingService scheduling = new SchedulingService();
    private final RequestService requests = new RequestService();

    private long presetPlanId;
    private CarePlan plan;
    private boolean repeatMode;
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shift_form);
        presetPlanId = getIntent().getLongExtra(EXTRA_PLAN_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        bindDatePicker(R.id.act_shift_date, LocalDate.now().minusDays(1), null);
        bindDatePicker(R.id.act_shift_until, LocalDate.now(), null);
        bindTimePicker(R.id.act_shift_start);
        bindTimePicker(R.id.act_shift_end);
        presetTime(R.id.act_shift_start, LocalTime.of(8, 0));
        presetTime(R.id.act_shift_end, LocalTime.of(12, 0));

        TabLayout tabs = findViewById(R.id.tabs_shift_mode);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                repeatMode = tab.getPosition() == 1;
                applyMode();
                updatePreview();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        applyMode();

        ChipGroup weekdays = findViewById(R.id.chip_group_weekdays);
        for (int i = 0; i < weekdays.getChildCount(); i++) {
            ((Chip) weekdays.getChildAt(i)).setOnCheckedChangeListener(
                    (b, checked) -> updatePreview());
        }

        btnSave = findViewById(R.id.btn_save_shift);
        btnSave.setOnClickListener(v -> save());

        loadPlans();
    }

    private void applyMode() {
        int vis = repeatMode ? View.VISIBLE : View.GONE;
        findViewById(R.id.chip_group_weekdays).setVisibility(vis);
        findViewById(R.id.til_shift_until).setVisibility(vis);
        findViewById(R.id.callout_shift_preview).setVisibility(vis);
        View label = findViewById(R.id.tv_weekday_label);
        if (label != null) {
            label.setVisibility(vis);
        }
    }

    private void loadPlans() {
        callService(requests::activePlans, (List<CarePlan> plans) -> {
            List<Option> opts = new ArrayList<>();
            for (CarePlan p : plans) {
                opts.add(new Option(p.carePlanId,
                        p.patientName + " · " + p.serviceName));
            }
            bindDropdown(R.id.act_shift_plan, opts);

            com.google.android.material.textfield.MaterialAutoCompleteTextView view =
                    findViewById(R.id.act_shift_plan);
            view.setOnItemClickListener((parent, v, position, id) -> {
                plan = plans.get(position);
                presetChoice(R.id.act_shift_plan, plan.carePlanId);
                updatePreview();
            });

            if (presetPlanId > 0) {
                for (CarePlan p : plans) {
                    if (p.carePlanId == presetPlanId) {
                        plan = p;
                        presetChoice(R.id.act_shift_plan, p.carePlanId);
                        presetDate(R.id.act_shift_date, p.effectiveFrom);
                        presetDate(R.id.act_shift_until, p.effectiveTo);
                        updatePreview();
                        break;
                    }
                }
            }
        });
    }

    private void updatePreview() {
        if (!repeatMode) {
            return;
        }
        View callout = findViewById(R.id.callout_shift_preview);
        TextView title = callout.findViewById(R.id.callout_title);
        TextView msg = callout.findViewById(R.id.callout_message);

        LocalDate from = dateOf(R.id.act_shift_date);
        LocalDate to = dateOf(R.id.act_shift_until);
        Set<DayOfWeek> days = selectedWeekdays();

        if (from == null || to == null || days.isEmpty() || to.isBefore(from)) {
            title.setText(R.string.shift_preview_incomplete);
            msg.setText(R.string.shift_preview_incomplete_msg);
            return;
        }
        int count = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (days.contains(d.getDayOfWeek())) {
                count++;
            }
        }
        if (count > Rules.MAX_BULK_SHIFTS) {
            title.setText(R.string.shift_preview_too_many);
            msg.setText(getString(R.string.shift_preview_too_many_msg,
                    count, Rules.MAX_BULK_SHIFTS));
        } else {
            title.setText(getString(R.string.shift_preview_count_fmt, count));
            msg.setText(getString(R.string.shift_preview_range,
                    Dates.fmtDate(from), Dates.fmtDate(to)));
        }
    }

    private Set<DayOfWeek> selectedWeekdays() {
        Set<DayOfWeek> set = EnumSet.noneOf(DayOfWeek.class);
        addIf(set, R.id.chip_mon, DayOfWeek.MONDAY);
        addIf(set, R.id.chip_tue, DayOfWeek.TUESDAY);
        addIf(set, R.id.chip_wed, DayOfWeek.WEDNESDAY);
        addIf(set, R.id.chip_thu, DayOfWeek.THURSDAY);
        addIf(set, R.id.chip_fri, DayOfWeek.FRIDAY);
        addIf(set, R.id.chip_sat, DayOfWeek.SATURDAY);
        addIf(set, R.id.chip_sun, DayOfWeek.SUNDAY);
        return set;
    }

    private void addIf(Set<DayOfWeek> set, int chipId, DayOfWeek day) {
        Chip c = findViewById(chipId);
        if (c != null && c.isChecked()) {
            set.add(day);
        }
    }

    private void save() {
        hideKeyboard();
        Long planId = chosenOf(R.id.act_shift_plan);
        if (planId == null) {
            setError(R.id.til_shift_plan, getString(R.string.err_required_plan));
            return;
        }
        LocalTime start = timeOf(R.id.act_shift_start);
        LocalTime end = timeOf(R.id.act_shift_end);
        LocalDate date = dateOf(R.id.act_shift_date);
        if (start == null || end == null || date == null) {
            snack(getString(R.string.err_required_time));
            return;
        }
        String note = textOf(R.id.et_shift_note);

        setBusy(btnSave, true);
        if (!repeatMode) {
            callService(() -> scheduling.createSingleShift(planId,
                            date.atTime(start), date.atTime(end), note),
                    id -> {
                        toast(getString(R.string.shift_created_one));
                        finish();
                    },
                    () -> setBusy(btnSave, false));
            return;
        }

        LocalDate until = dateOf(R.id.act_shift_until);
        Set<DayOfWeek> days = selectedWeekdays();
        callService(() -> scheduling.generateShifts(planId, date, until, days, start, end, note),
                result -> {
                    if (result.hasSkipped()) {

                        StringBuilder sb = new StringBuilder();
                        for (String s : result.skipped) {
                            sb.append("• ").append(s).append("\n");
                        }
                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                                .setTitle(getString(R.string.shift_created_many, result.created))
                                .setMessage(getString(R.string.shift_skipped_msg,
                                        result.skipped.size(), sb.toString().trim()))
                                .setPositiveButton(R.string.action_close, (d, w) -> finish())
                                .show();
                    } else {
                        toast(getString(R.string.shift_created_many, result.created));
                        finish();
                    }
                },
                () -> setBusy(btnSave, false));
    }
}
