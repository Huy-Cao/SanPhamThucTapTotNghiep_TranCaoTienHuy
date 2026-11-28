package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class HandoverActivity extends FormActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";

    private final ShiftExecutionService service = new ShiftExecutionService();

    private long shiftId;
    private MaterialButton btnSubmit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_handover);
        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        btnSubmit = findViewById(R.id.btn_submit_handover);
        btnSubmit.setOnClickListener(v -> submit());
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.myShiftDetail(shiftId), s ->
                ((TextView) findViewById(R.id.tv_handover_shift)).setText(getString(
                        R.string.shift_line_three,
                        s.patientName,
                        Dates.friendlyDay(s.startAt.toLocalDate()),
                        Dates.fmtRange(s.startAt, s.endAt))));

        callService(() -> service.tasksOf(shiftId), this::bindTasks);
    }

    private void bindTasks(List<TaskRecord> tasks) {
        LinearLayout done = findViewById(R.id.container_completed);
        LinearLayout pending = findViewById(R.id.container_pending);
        done.removeAllViews();
        pending.removeAllViews();

        int nDone = 0;
        int nPending = 0;
        for (TaskRecord t : tasks) {
            View row = getLayoutInflater().inflate(R.layout.part_handover_row,
                    t.done ? done : pending, false);
            Views.text(row, R.id.tv_handover_task, t.taskName);
            Views.text(row, R.id.tv_handover_time,
                    t.done ? Dates.fmtTime(t.doneAt) : getString(R.string.handover_not_done));

            android.widget.ImageView icon = row.findViewById(R.id.iv_handover_icon);
            icon.setImageResource(t.done ? R.drawable.ic_check_circle : R.drawable.ic_clock);
            icon.setImageTintList(android.content.res.ColorStateList.valueOf(
                    getColor(t.done ? R.color.status_completed : R.color.severity_medium)));

            if (t.done) {
                done.addView(row);
                nDone++;
            } else {
                pending.addView(row);
                nPending++;
            }
        }

        if (nDone == 0) {
            done.addView(emptyRow(getString(R.string.handover_none_done)));
        }
        if (nPending == 0) {
            pending.addView(emptyRow(getString(R.string.handover_none_pending)));
        }
    }

    private View emptyRow(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextAppearance(R.style.Text_Caption);
        return tv;
    }

    private void submit() {
        hideKeyboard();
        String note = textOf(R.id.et_handover_note);
        if (isBlank(note)) {
            setError(R.id.til_handover_note, getString(R.string.handover_err_note));
            return;
        }
        setBusy(btnSubmit, true);
        callService(() -> {
            service.createHandover(shiftId, note);
            return true;
        }, ok -> {
            toast(getString(R.string.handover_sent));
            finish();
        }, () -> setBusy(btnSubmit, false));
    }
}
