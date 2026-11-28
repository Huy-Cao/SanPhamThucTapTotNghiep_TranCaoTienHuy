package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Availability;
import com.example.appchamsocbenhnhan.domain.service.AvailabilityService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public class AvailabilityActivity extends FormActivity {

    private final AvailabilityService service = new AvailabilityService();

    private SimpleAdapter<Availability> adapter;
    private TextView tvEmpty;
    private ChipGroup chipDays;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_availability);

        tvEmpty = findViewById(R.id.tv_availability_empty);
        chipDays = findViewById(R.id.chip_group_weekday);

        bindTimePicker(R.id.et_avail_from);
        bindTimePicker(R.id.et_avail_to);

        bindDatePicker(R.id.et_avail_effective, LocalDate.now().plusDays(1), null);
        presetDate(R.id.et_avail_effective, LocalDate.now().plusDays(1));

        adapter = new SimpleAdapter<>(R.layout.item_availability, this::bind, null);
        Views.vertical(findViewById(R.id.list_availability), adapter);

        findViewById(R.id.btn_avail_add).setOnClickListener(v -> submit());
        load();
    }

    private void bind(View row, Availability a, int position) {
        Views.text(row, R.id.tv_avail_day, labelOfDay(a.dayOfWeek));
        Views.text(row, R.id.tv_avail_range, getString(R.string.availability_range_fmt,
                Dates.fmtTimeOfDay(a.startTime), Dates.fmtTimeOfDay(a.endTime)));
        Views.text(row, R.id.tv_avail_effective, getString(
                R.string.availability_effective_fmt, Dates.fmtDate(a.effectiveFrom)));

        row.findViewById(R.id.btn_avail_close).setOnClickListener(v -> confirmClose(a));
    }

    private void confirmClose(Availability a) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.availability_close_action)
                .setMessage(R.string.availability_close_confirm)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {

                            LocalDate today = LocalDate.now();
                            LocalDate from = a.effectiveFrom != null
                                    && a.effectiveFrom.isAfter(today) ? a.effectiveFrom : today;
                            service.closeWindow(a.availabilityId, from);
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.availability_closed));
                            load();
                        }))
                .show();
    }

    private void submit() {
        LocalTime from = timeOf(R.id.et_avail_from);
        LocalTime to = timeOf(R.id.et_avail_to);
        LocalDate effective = dateOf(R.id.et_avail_effective);

        setError(R.id.til_avail_from, null);
        setError(R.id.til_avail_effective, null);

        if (from == null || to == null) {
            setError(R.id.til_avail_from, getString(R.string.availability_err_time));
            return;
        }
        if (effective == null) {
            setError(R.id.til_avail_effective, getString(R.string.availability_err_date));
            return;
        }

        DayOfWeek day = chosenDay();
        callService(() -> {
            service.addWindow(myCaregiverId(), day, from, to, effective, null);
            return true;
        }, ok -> {
            toast(getString(R.string.availability_added));
            setText(R.id.et_avail_from, "");
            setText(R.id.et_avail_to, "");
            load();
        });
    }

    private void load() {
        callService(service::myWindows, list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private long myCaregiverId() {
        return com.example.appchamsocbenhnhan.core.session.Session.caregiverId();
    }

    private DayOfWeek chosenDay() {
        int id = chipDays.getCheckedChipId();
        if (id == R.id.chip_tue) {
            return DayOfWeek.TUESDAY;
        }
        if (id == R.id.chip_wed) {
            return DayOfWeek.WEDNESDAY;
        }
        if (id == R.id.chip_thu) {
            return DayOfWeek.THURSDAY;
        }
        if (id == R.id.chip_fri) {
            return DayOfWeek.FRIDAY;
        }
        if (id == R.id.chip_sat) {
            return DayOfWeek.SATURDAY;
        }
        if (id == R.id.chip_sun) {
            return DayOfWeek.SUNDAY;
        }
        return DayOfWeek.MONDAY;
    }

    private String labelOfDay(int dayOfWeek) {
        switch (dayOfWeek) {
            case 2: return getString(R.string.weekday_tue);
            case 3: return getString(R.string.weekday_wed);
            case 4: return getString(R.string.weekday_thu);
            case 5: return getString(R.string.weekday_fri);
            case 6: return getString(R.string.weekday_sat);
            case 7: return getString(R.string.weekday_sun);
            default: return getString(R.string.weekday_mon);
        }
    }
}
