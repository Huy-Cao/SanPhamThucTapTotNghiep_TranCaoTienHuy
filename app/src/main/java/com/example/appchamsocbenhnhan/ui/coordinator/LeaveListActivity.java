package com.example.appchamsocbenhnhan.ui.coordinator;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.LeaveRequest;
import com.example.appchamsocbenhnhan.domain.model.LeaveStatus;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.service.LeaveService;
import com.example.appchamsocbenhnhan.ui.caregiver.LeaveFormActivity;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class LeaveListActivity extends BaseActivity {

    private final LeaveService service = new LeaveService();

    private SimpleAdapter<LeaveRequest> adapter;
    private TextView tvEmpty;
    private boolean isCoordinator;
    private LeaveStatus filter = LeaveStatus.PENDING;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leave_list);

        tvEmpty = findViewById(R.id.tv_leave_empty);

        isCoordinator = Session.user().hasRole(RoleCode.COORDINATOR)
                || Session.user().hasRole(RoleCode.ADMIN);

        View btnNew = findViewById(R.id.btn_leave_new);
        btnNew.setVisibility(isCoordinator ? View.GONE : View.VISIBLE);
        btnNew.setOnClickListener(v ->
                startActivity(new Intent(this, LeaveFormActivity.class)));

        adapter = new SimpleAdapter<>(R.layout.item_leave, this::bind, this::onItem);
        Views.vertical(findViewById(R.id.list_leaves), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_leave_filter);
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            if (id == R.id.chip_leave_approved) {
                filter = LeaveStatus.APPROVED;
            } else if (id == R.id.chip_leave_all) {
                filter = null;
            } else {
                filter = LeaveStatus.PENDING;
            }
            load();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void bind(View row, LeaveRequest l, int position) {
        Views.text(row, R.id.tv_leave_range, getString(R.string.assign_shift_line,
                Dates.fmtDate(l.fromDate), Dates.fmtDate(l.toDate),
                l.type == null ? "" : l.type.label()));
        Views.text(row, R.id.tv_leave_who, getString(R.string.leave_who_fmt,
                l.caregiverName, l.type == null ? "" : l.type.label(), l.totalDays()));
        Views.text(row, R.id.tv_leave_reason, l.reason);

        TextView pill = row.findViewById(R.id.tv_leave_status);
        pill.setText(l.status == null ? "" : l.status.label());

        boolean hasDecision = l.decidedByName != null;
        Views.show(row, R.id.tv_leave_decision, hasDecision);
        if (hasDecision) {
            Views.text(row, R.id.tv_leave_decision, getString(R.string.leave_decided_fmt,
                    l.status.label(), l.decidedByName));
        }
    }

    private void onItem(LeaveRequest l) {
        if (l.status != LeaveStatus.PENDING) {
            return;
        }
        if (isCoordinator) {
            showDecideDialog(l);
        } else {
            showCancelDialog(l);
        }
    }

    private void showDecideDialog(LeaveRequest l) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.leave_decide_title)
                .setMessage(getString(R.string.leave_decide_msg, l.caregiverName,
                        Dates.fmtDate(l.fromDate) + " - " + Dates.fmtDate(l.toDate),
                        l.reason))
                .setNeutralButton(R.string.action_cancel, null)
                .setNegativeButton(R.string.leave_reject_action, (d, w) -> askReject(l))
                .setPositiveButton(R.string.leave_approve_action, (d, w) -> callService(
                        () -> {
                            service.decide(l.leaveId, LeaveStatus.APPROVED, null);
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.leave_approved_toast));
                            load();
                        }))
                .show();
    }

    private void askReject(LeaveRequest l) {
        EditText input = new EditText(this);
        input.setHint(R.string.leave_reject_hint);
        input.setMinLines(2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.leave_reject_action)
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.decide(l.leaveId, LeaveStatus.REJECTED,
                                    input.getText().toString());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.leave_rejected_toast));
                            load();
                        }))
                .show();
    }

    private void showCancelDialog(LeaveRequest l) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.leave_cancel_action)
                .setMessage(R.string.leave_cancel_confirm)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.cancel(l.leaveId, null);
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.leave_cancelled_toast));
                            load();
                        }))
                .show();
    }

    private void load() {
        callService(() -> isCoordinator
                        ? service.list(filter, 100)
                        : service.myRequests(100),
                list -> {
                    List<LeaveRequest> shown = list;
                    adapter.submit(shown);
                    tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }
}
