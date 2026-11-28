package com.example.appchamsocbenhnhan.ui.family;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class FamilyReportActivity extends BaseActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";

    private final FamilyService service = new FamilyService();
    private SimpleAdapter<TaskRecord> taskAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_family_report);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        taskAdapter = new SimpleAdapter<>(R.layout.part_handover_row, this::bindTask, null);
        Views.vertical(findViewById(R.id.list_rep_tasks), taskAdapter);

        findViewById(R.id.btn_rate_shift).setOnClickListener(v -> {
            android.content.Intent i = new android.content.Intent(this,
                    FeedbackFormActivity.class);
            i.putExtra(FeedbackFormActivity.EXTRA_SHIFT_ID,
                    getIntent().getLongExtra(EXTRA_SHIFT_ID, 0));
            i.putExtra(FeedbackFormActivity.EXTRA_SHIFT_LABEL, shiftLabel);
            startActivity(i);
        });
    }

    private String shiftLabel;

    @Override
    protected void onResume() {
        super.onResume();
        long shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);
        callService(() -> service.shiftReport(shiftId), this::bind);
    }

    private void bind(FamilyService.ShiftReport r) {
        if (r == null || r.shift == null) {
            return;
        }
        shiftLabel = getString(R.string.two_parts,
                Dates.friendlyDay(r.shift.startAt.toLocalDate()),
                Dates.fmtRange(r.shift.startAt, r.shift.endAt));
        ((TextView) findViewById(R.id.tv_rep_date)).setText(shiftLabel);
        ((TextView) findViewById(R.id.tv_rep_caregiver)).setText(
                getString(R.string.family_report_by,
                        r.shift.caregiverName == null ? "" : r.shift.caregiverName));

        TextView condition = findViewById(R.id.tv_rep_condition);
        TextView note = findViewById(R.id.tv_rep_note);

        if (r.record == null) {

            condition.setVisibility(View.GONE);
            note.setText(R.string.family_no_report);
            taskAdapter.submit(r.tasks);
            return;
        }

        StatusPill.apply(condition, r.record.condition);
        note.setText(r.record.note == null
                ? getString(R.string.family_no_note) : r.record.note);
        taskAdapter.submit(r.tasks);
    }

    private void bindTask(View row, TaskRecord t, int position) {
        Views.text(row, R.id.tv_handover_task, t.taskName);
        Views.text(row, R.id.tv_handover_time,
                t.done ? Dates.fmtTime(t.doneAt) : getString(R.string.handover_not_done));

        android.widget.ImageView icon = row.findViewById(R.id.iv_handover_icon);
        icon.setImageResource(t.done ? R.drawable.ic_check_circle : R.drawable.ic_clock);
        icon.setImageTintList(android.content.res.ColorStateList.valueOf(
                getColor(t.done ? R.color.status_completed : R.color.severity_medium)));
    }
}
