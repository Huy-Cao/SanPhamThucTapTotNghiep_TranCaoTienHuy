package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.PlanTask;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.ArrayList;
import java.util.List;

public class CarePlanFormActivity extends FormActivity {

    public static final String EXTRA_REQUEST_ID = "request_id";

    private final RequestService service = new RequestService();

    private long requestId;
    private ServiceRequest request;
    private final List<PlanTask> tasks = new ArrayList<>();
    private SimpleAdapter<PlanTask> adapter;
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_care_plan_form);
        requestId = getIntent().getLongExtra(EXTRA_REQUEST_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new SimpleAdapter<>(R.layout.item_plan_task, this::bindTask, null);
        Views.vertical(findViewById(R.id.list_plan_tasks), adapter);

        findViewById(R.id.btn_add_task).setOnClickListener(v -> addTaskDialog());
        btnSave = findViewById(R.id.btn_save_plan);
        btnSave.setOnClickListener(v -> save());

        suggestDefaults();

        callService(() -> service.byId(requestId), r -> {
            request = r;

            bindDatePicker(R.id.act_plan_from, r.startDate, r.endDate);
            bindDatePicker(R.id.act_plan_to, r.startDate, r.endDate);
            presetDate(R.id.act_plan_from, r.startDate);
            presetDate(R.id.act_plan_to, r.endDate);
        });
    }

    private void suggestDefaults() {
        addTask("Hỗ trợ ăn uống", true);
        addTask("Hỗ trợ vệ sinh cá nhân", true);
        addTask("Đo huyết áp", true);
        addTask("Bài tập vận động nhẹ", false);
        adapter.submit(tasks);
    }

    private void addTask(String name, boolean mandatory) {
        PlanTask t = new PlanTask();
        t.taskName = name;
        t.mandatory = mandatory;
        tasks.add(t);
    }

    private void bindTask(View row, PlanTask t, int position) {
        Views.text(row, R.id.tv_plan_task_name, t.taskName);
        Views.show(row, R.id.tv_plan_task_mandatory, t.mandatory);
        row.findViewById(R.id.btn_plan_task_delete).setOnClickListener(v -> {
            tasks.remove(t);
            adapter.submit(tasks);
        });
    }

    private void addTaskDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_add_task, null);
        TextInputEditText et = content.findViewById(R.id.et_task_name);
        MaterialCheckBox cb = content.findViewById(R.id.cb_task_mandatory);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.plan_task_add)
                .setView(content)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.common_add, (d, w) -> {
                    String name = et.getText() == null ? "" : et.getText().toString().trim();
                    if (name.isEmpty()) {
                        snack(getString(R.string.plan_err_task_name));
                        return;
                    }
                    addTask(name, cb.isChecked());
                    adapter.submit(tasks);
                })
                .show();
    }

    private void save() {
        hideKeyboard();
        if (tasks.isEmpty()) {
            snack(getString(R.string.plan_err_no_task));
            return;
        }
        java.time.LocalDate from = dateOf(R.id.act_plan_from);
        java.time.LocalDate to = dateOf(R.id.act_plan_to);
        if (from == null || to == null) {
            snack(getString(R.string.err_required_period));
            return;
        }
        String goal = textOf(R.id.et_plan_goal);

        setBusy(btnSave, true);
        callService(() -> service.createCarePlan(requestId, from, to, goal, tasks),
                planId -> {
                    toast(getString(R.string.plan_created));

                    open(ShiftFormActivity.class, ShiftFormActivity.EXTRA_PLAN_ID, planId);
                    finish();
                },
                () -> setBusy(btnSave, false));
    }
}
