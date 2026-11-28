package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.ShiftClaim;
import com.example.appchamsocbenhnhan.domain.service.ShiftMarketService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class ClaimListActivity extends BaseActivity {

    private final ShiftMarketService service = new ShiftMarketService();

    private SimpleAdapter<ShiftClaim> adapter;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_claim_list);

        tvEmpty = findViewById(R.id.tv_claim_empty);

        adapter = new SimpleAdapter<>(R.layout.item_claim, this::bind, null);
        Views.vertical(findViewById(R.id.list_claims), adapter);
        load();
    }

    private void bind(View row, ShiftClaim k, int position) {
        Views.text(row, R.id.tv_claim_shift,
                Dates.friendlyDay(k.shiftStart.toLocalDate())
                        + " · " + Dates.fmtRange(k.shiftStart, k.shiftEnd));
        Views.text(row, R.id.tv_claim_who, getString(R.string.claim_who_fmt,
                k.caregiverName, k.caregiverYearsOfExp));
        Views.text(row, R.id.tv_claim_meta, getString(R.string.claim_meta_fmt,
                k.patientName, Dates.timeAgo(k.claimedAt)));

        boolean hasNote = k.note != null && !k.note.trim().isEmpty();
        Views.show(row, R.id.tv_claim_note, hasNote);
        if (hasNote) {
            Views.text(row, R.id.tv_claim_note, k.note);
        }

        row.findViewById(R.id.btn_claim_approve).setOnClickListener(v -> confirmApprove(k));
        row.findViewById(R.id.btn_claim_reject).setOnClickListener(v -> askReject(k));
    }

    private void confirmApprove(ShiftClaim k) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.claim_approve_action)
                .setMessage(getString(R.string.claim_approve_confirm, k.caregiverName))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.approve(k.claimId, null);
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.claim_approved_toast, k.caregiverName));
                            load();
                        }))
                .show();
    }

    private void askReject(ShiftClaim k) {
        EditText input = new EditText(this);
        input.setHint(R.string.claim_reject_hint);
        input.setMinLines(2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.claim_reject_action)
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.reject(k.claimId, input.getText().toString());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.claim_rejected_toast));
                            load();
                        }))
                .show();
    }

    private void load() {
        callService(() -> service.pendingClaims(100), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
