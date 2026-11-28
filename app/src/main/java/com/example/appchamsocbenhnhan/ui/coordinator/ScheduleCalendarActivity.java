package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.Views;

import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.List;

public class ScheduleCalendarActivity extends BaseActivity {

    private final SchedulingService service = new SchedulingService();

    private SimpleAdapter<Shift> adapter;
    private LocalDate day = LocalDate.now();
    private boolean onlyUnassigned;
    private boolean onlyInProgress;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule_calendar);

        tvEmpty = findViewById(R.id.tv_schedule_empty);
        adapter = new SimpleAdapter<>(R.layout.part_schedule_row, this::bindRow, null);
        Views.vertical(findViewById(R.id.list_schedule), adapter);

        buildDayStrip();

        ChipGroup chips = findViewById(R.id.chip_group_schedule_filter);
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            int id = ids.isEmpty() ? 0 : ids.get(0);
            onlyUnassigned = id == R.id.chip_sched_unassigned;
            onlyInProgress = id == R.id.chip_sched_inprogress;
            load();
        });

        ExtendedFloatingActionButton fab = findViewById(R.id.fab_new_shift);
        fab.setOnClickListener(v -> open(ShiftFormActivity.class));

        BottomNav.attach(this, R.id.nav_schedule);
    }

    private void buildDayStrip() {
        LinearLayout container = findViewById(R.id.container_days);
        container.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();

        for (int offset = -1; offset <= 5; offset++) {
            LocalDate d = LocalDate.now().plusDays(offset);
            View cell = inflater.inflate(R.layout.part_day_cell, container, false);

            ((TextView) cell.findViewById(R.id.tv_day_name)).setText(shortWeekday(d));
            TextView num = cell.findViewById(R.id.tv_day_number);
            num.setText(String.valueOf(d.getDayOfMonth()));

            boolean selected = d.equals(day);
            num.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    getColor(selected ? R.color.brand_primary : android.R.color.transparent)));
            num.setTextColor(getColor(selected
                    ? R.color.brand_on_primary : R.color.on_surface));
            cell.findViewById(R.id.dot_day_warning).setVisibility(View.INVISIBLE);

            cell.setOnClickListener(v -> {
                day = d;
                buildDayStrip();
                load();
            });
            container.addView(cell);
        }
    }

    private String shortWeekday(LocalDate d) {
        switch (d.getDayOfWeek()) {
            case MONDAY:    return "T2";
            case TUESDAY:   return "T3";
            case WEDNESDAY: return "T4";
            case THURSDAY:  return "T5";
            case FRIDAY:    return "T6";
            case SATURDAY:  return "T7";
            default:        return "CN";
        }
    }

    private void bindRow(View row, Shift s, int position) {
        Views.text(row, R.id.tv_row_start, Dates.fmtTime(s.startAt));
        Views.text(row, R.id.tv_row_end, Dates.fmtTime(s.endAt));
        Views.text(row, R.id.tv_row_patient, s.patientName);
        Views.text(row, R.id.tv_row_service,
                s.serviceName + (s.patientAddress == null ? "" : " · " + s.patientAddress));
        StatusPill.apply(row.findViewById(R.id.tv_row_status), s.status);

        boolean unassigned = s.caregiverId == null;
        Views.text(row, R.id.tv_row_caregiver, unassigned
                ? getString(R.string.schedule_unassigned_slot) : s.caregiverName);

        View assign = row.findViewById(R.id.btn_row_assign);
        assign.setVisibility(unassigned ? View.VISIBLE : View.GONE);
        assign.setOnClickListener(v -> AssignCaregiverActivity.start(this, s.shiftId));

        row.setOnClickListener(v -> AssignCaregiverActivity.start(this, s.shiftId));

        row.findViewById(R.id.btn_row_actions).setOnClickListener(v -> thaoTac(s));
    }

    private void thaoTac(Shift s) {

        boolean goDuoc = s.caregiverId != null
                && s.status != ShiftStatus.IN_PROGRESS && !s.status.isFinal();
        java.util.List<String> muc = new java.util.ArrayList<>();
        if (s.status.canReschedule()) {
            muc.add(getString(R.string.shift_action_reschedule));
        }
        if (goDuoc) {
            muc.add(getString(R.string.shift_action_unassign));
        }
        if (s.status.canCancel()) {
            muc.add(getString(R.string.shift_action_cancel));
        }
        if (muc.isEmpty()) {
            snack(getString(R.string.shift_no_action));
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(s.patientName + " · " + Dates.fmtRange(s.startAt, s.endAt))
                .setItems(muc.toArray(new String[0]), (d, i) -> {
                    String chon = muc.get(i);
                    if (chon.equals(getString(R.string.shift_action_reschedule))) {
                        doiLich(s);
                    } else if (chon.equals(getString(R.string.shift_action_unassign))) {
                        hoiLyDo(R.string.shift_unassign_title, why -> callService(() -> {
                            service.unassign(s.shiftId, why);
                            return true;
                        }, ok -> {
                            toast(getString(R.string.shift_unassigned_done));
                            load();
                        }));
                    } else {
                        hoiLyDo(R.string.shift_cancel_title, why -> callService(() -> {
                            service.cancelShift(s.shiftId, why);
                            return true;
                        }, ok -> {
                            toast(getString(R.string.shift_cancelled_done));
                            load();
                        }));
                    }
                })
                .show();
    }

    private void hoiLyDo(int tieuDeRes, java.util.function.Consumer<String> khiXong) {
        View v = getLayoutInflater().inflate(R.layout.dialog_ly_do, null);
        androidx.appcompat.app.AlertDialog hop = new MaterialAlertDialogBuilder(this)
                .setTitle(tieuDeRes)
                .setView(v)
                .setPositiveButton(R.string.action_confirm, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        TextInputEditText o = v.findViewById(R.id.et_ly_do);
        o.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence c, int a, int b, int d) {

                ((TextInputLayout) v.findViewById(R.id.til_ly_do)).setError(null);
            }

            @Override
            public void afterTextChanged(android.text.Editable e) {
            }
        });
        hop.show();

        hop.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(x -> {
                    TextInputEditText et = v.findViewById(R.id.et_ly_do);

                    String why = et.getText() == null ? "" : et.getText().toString().trim();
                    if (why.isEmpty()) {
                        ((TextInputLayout) v.findViewById(R.id.til_ly_do))
                                .setError(getString(R.string.shift_reason_required));
                        return;
                    }
                    hop.dismiss();
                    khiXong.accept(why);
                });
    }

    private void doiLich(Shift s) {
        LocalDate ngayCu = s.startAt.toLocalDate();
        new android.app.DatePickerDialog(this, (dp, nam, thang, ngay) -> {
            LocalDate ngayMoi = LocalDate.of(nam, thang + 1, ngay);
            chonGio(R.string.shift_pick_start, s.startAt.toLocalTime(), batDau ->
                    chonGio(R.string.shift_pick_end, s.endAt.toLocalTime(), ketThuc ->
                            callService(() -> {
                                service.reschedule(s.shiftId,
                                        LocalDateTime.of(ngayMoi, batDau),
                                        LocalDateTime.of(ngayMoi, ketThuc));
                                return true;
                            }, ok -> {
                                toast(getString(R.string.shift_rescheduled_done));
                                load();
                            })));
        }, ngayCu.getYear(), ngayCu.getMonthValue() - 1, ngayCu.getDayOfMonth()).show();
    }

    private void chonGio(int tieuDeRes, LocalTime macDinh,
                         java.util.function.Consumer<LocalTime> khiXong) {
        android.app.TimePickerDialog t = new android.app.TimePickerDialog(this,
                (tp, gio, phut) -> khiXong.accept(LocalTime.of(gio, phut)),
                macDinh.getHour(), macDinh.getMinute(), true);
        t.setTitle(getString(tieuDeRes));
        t.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.scheduleForDay(day, onlyUnassigned, onlyInProgress), (List<Shift> items) -> {
            adapter.submit(items);
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
