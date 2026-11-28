package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ShiftChecklistActivity extends BaseActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";

    private final ShiftExecutionService service = new ShiftExecutionService();

    private long shiftId;
    private TaskAdapter adapter;
    private LinearProgressIndicator progress;
    private TextView tvProgress;
    private TextView tvPercent;
    private TextView tvElapsed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shift_checklist);
        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        progress = findViewById(R.id.progress_tasks);
        tvProgress = findViewById(R.id.tv_progress_label);
        tvPercent = findViewById(R.id.tv_progress_percent);
        tvElapsed = findViewById(R.id.tv_elapsed);

        RecyclerView list = findViewById(R.id.list_tasks);
        adapter = new TaskAdapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        list.setNestedScrollingEnabled(false);

        findViewById(R.id.btn_record_medication).setOnClickListener(v ->
                open(MedicationRecordActivity.class,
                        MedicationRecordActivity.EXTRA_SHIFT_ID, shiftId));

        findViewById(R.id.btn_report_incident).setOnClickListener(v ->
                callService(() -> service.myShiftDetail(shiftId),
                        s -> IncidentReportActivity.start(this, s.patientId, shiftId)));

        findViewById(R.id.btn_finish_shift).setOnClickListener(v ->
                open(CareRecordActivity.class, CareRecordActivity.EXTRA_SHIFT_ID, shiftId));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.myShiftDetail(shiftId), this::bindHeader);
        callService(() -> service.tasksOf(shiftId), tasks -> {
            adapter.submit(tasks);
            updateProgress(tasks);
        });
    }

    private void bindHeader(Shift s) {
        TextView tvMoc = findViewById(R.id.tv_check_in_at);
        if (s.checkInAt != null) {
            LocalDateTime bayGio = LocalDateTime.now();
            long minutes = Duration.between(s.checkInAt, bayGio).toMinutes();
            tvElapsed.setText(getString(R.string.checklist_elapsed_fmt,
                    Dates.humanDuration(minutes)));

            boolean quaGio = s.endAt != null && bayGio.isAfter(s.endAt);
            if (quaGio) {
                long treMinutes = Duration.between(s.endAt, bayGio).toMinutes();
                tvMoc.setText(getString(R.string.checklist_overtime_fmt,
                        Dates.humanDuration(treMinutes)));
            } else {
                tvMoc.setText(getString(R.string.checklist_window_fmt,
                        Dates.fmtTime(s.checkInAt), Dates.fmtTime(s.endAt)));
            }
            int mau = getColor(quaGio
                    ? R.color.severity_medium : R.color.status_in_progress);
            tvElapsed.setTextColor(mau);
            tvMoc.setTextColor(mau);
        } else {
            tvElapsed.setText(R.string.checklist_not_checked_in);
            tvMoc.setText(getString(R.string.checklist_planned_fmt,
                    Dates.fmtRange(s.startAt, s.endAt)));
        }
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setSubtitle(s.patientName);
    }

    private void updateProgress(List<TaskRecord> tasks) {
        int done = 0;
        for (TaskRecord t : tasks) {
            if (t.done) {
                done++;
            }
        }
        int total = tasks.size();
        int percent = total == 0 ? 0 : done * 100 / total;
        progress.setProgress(percent);
        tvPercent.setText(getString(R.string.percent_fmt, percent));
        tvProgress.setText(getString(R.string.checklist_progress_fmt, done, total));
    }

    private class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.VH> {

        private final List<TaskRecord> items = new ArrayList<>();

        private final java.util.Set<Long> dangMoGhiChu = new java.util.HashSet<>();

        void submit(List<TaskRecord> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_care_task, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            TaskRecord t = items.get(position);

            h.check.setOnCheckedChangeListener(null);
            h.check.setChecked(t.done);
            h.name.setText(t.taskName);
            h.mandatory.setVisibility(t.mandatory ? View.VISIBLE : View.GONE);

            if (t.done && t.doneAt != null) {
                h.doneAt.setVisibility(View.VISIBLE);
                h.doneAt.setText(getString(R.string.checklist_done_at,
                        Dates.fmtTime(t.doneAt)));
            } else {
                h.doneAt.setVisibility(View.GONE);
            }

            hienGhiChu(h, t);

            h.check.setOnCheckedChangeListener((btn, checked) -> {
                btn.setEnabled(false);
                callService(() -> {
                    service.setTaskDone(shiftId, t.taskRecordId, checked, t.note);
                    return true;
                }, ok -> {
                    t.done = checked;
                    t.doneAt = checked ? LocalDateTime.now() : null;
                    notifyItemChanged(position);
                    updateProgress(items);
                }, () -> btn.setEnabled(true));
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        private void hienGhiChu(VH h, TaskRecord t) {
            boolean mo = dangMoGhiChu.contains(t.taskRecordId);

            h.note.setOnFocusChangeListener(null);
            h.note.setText(t.note == null ? "" : t.note);
            h.noteBox.setVisibility(mo ? View.VISIBLE : View.GONE);

            h.note.setOnFocusChangeListener((v, coTieuDiem) -> {
                if (coTieuDiem) {
                    return;
                }
                String moiNhap = h.note.getText() == null
                        ? "" : h.note.getText().toString().trim();
                String cu = t.note == null ? "" : t.note;
                if (moiNhap.equals(cu)) {
                    return;
                }
                callService(() -> {
                    service.setTaskDone(shiftId, t.taskRecordId, t.done,
                            moiNhap.isEmpty() ? null : moiNhap);
                    return true;
                }, ok -> {
                    t.note = moiNhap.isEmpty() ? null : moiNhap;
                    snack(getString(R.string.checklist_note_saved));
                });
            });

            h.itemView.setOnClickListener(v -> {
                if (dangMoGhiChu.contains(t.taskRecordId)) {
                    dangMoGhiChu.remove(t.taskRecordId);
                    h.note.clearFocus();
                } else {
                    dangMoGhiChu.add(t.taskRecordId);
                }
                notifyItemChanged(h.getBindingAdapterPosition());
            });
        }

        class VH extends RecyclerView.ViewHolder {
            final MaterialCheckBox check;
            final TextView name;
            final TextView doneAt;
            final TextView mandatory;
            final View noteBox;
            final com.google.android.material.textfield.TextInputEditText note;

            VH(@NonNull View v) {
                super(v);
                check = v.findViewById(R.id.cb_task_done);
                name = v.findViewById(R.id.tv_task_name);
                doneAt = v.findViewById(R.id.tv_task_done_at);
                mandatory = v.findViewById(R.id.tv_task_mandatory);
                noteBox = v.findViewById(R.id.til_task_note);
                note = v.findViewById(R.id.et_task_note);
            }
        }
    }
}
