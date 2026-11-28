package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.domain.model.LeaveType;
import com.example.appchamsocbenhnhan.domain.service.LeaveService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class LeaveFormActivity extends FormActivity {

    private final LeaveService service = new LeaveService();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leave_form);

        List<Option> types = new ArrayList<>();
        for (LeaveType t : LeaveType.values()) {
            types.add(new Option(t.ordinal(), t.label()));
        }
        bindDropdown(R.id.dd_leave_type, types);

        bindDatePicker(R.id.et_leave_from, null, null);
        bindDatePicker(R.id.et_leave_to, null, null);

        watchDates(R.id.et_leave_from);
        watchDates(R.id.et_leave_to);

        findViewById(R.id.btn_leave_submit).setOnClickListener(v -> submit());
    }

    private void watchDates(int id) {
        ((EditText) findViewById(id)).addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                showDayCount();
            }
        });
    }

    private void showDayCount() {
        LocalDate from = dateOf(R.id.et_leave_from);
        LocalDate to = dateOf(R.id.et_leave_to);
        if (from == null || to == null || to.isBefore(from)) {
            setText(R.id.tv_leave_days, "");
            return;
        }
        int days = (int) (to.toEpochDay() - from.toEpochDay()) + 1;
        setText(R.id.tv_leave_days, getString(R.string.leave_days_fmt, days));
    }

    private void submit() {
        setError(R.id.til_leave_type, null);
        setError(R.id.til_leave_from, null);
        setError(R.id.til_leave_reason, null);

        Long typeId = chosenOf(R.id.dd_leave_type);
        if (typeId == null) {
            setError(R.id.til_leave_type, getString(R.string.leave_err_type));
            return;
        }
        LeaveType type = LeaveType.values()[typeId.intValue()];

        LocalDate from = dateOf(R.id.et_leave_from);
        LocalDate to = dateOf(R.id.et_leave_to);
        if (from == null || to == null) {
            setError(R.id.til_leave_from, getString(R.string.leave_err_dates));
            return;
        }

        String reason = textOf(R.id.et_leave_reason);
        if (isBlank(reason)) {
            setError(R.id.til_leave_reason, getString(R.string.leave_err_reason));
            return;
        }

        callService(() -> service.request(from, to, type, reason), id -> {
            toast(getString(R.string.leave_submitted));
            setResult(RESULT_OK);
            finish();
        });
    }
}
