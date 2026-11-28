package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.OpenShift;
import com.example.appchamsocbenhnhan.domain.service.ShiftMarketService;
import com.google.android.material.chip.ChipGroup;
import com.example.appchamsocbenhnhan.domain.model.ClaimStatus;
import com.example.appchamsocbenhnhan.data.model.ShiftClaim;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class OpenShiftsActivity extends BaseActivity {

    private final ShiftMarketService service = new ShiftMarketService();

    private SimpleAdapter<OpenShift> adapter;
    private SimpleAdapter<ShiftClaim> adapterDon;
    private androidx.recyclerview.widget.RecyclerView list;
    private boolean xemDonCuaToi;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_open_shifts);

        BottomNav.attach(this, 0);

        tvEmpty = findViewById(R.id.tv_open_shifts_empty);

        adapter = new SimpleAdapter<>(R.layout.item_open_shift, this::bind, null);
        adapterDon = new SimpleAdapter<>(R.layout.item_my_claim, this::bindDon, null);
        list = findViewById(R.id.list_open_shifts);
        Views.vertical(list, adapter);

        ChipGroup che = findViewById(R.id.chip_group_open_mode);
        che.setOnCheckedStateChangeListener((g, ids) -> {
            xemDonCuaToi = !ids.isEmpty() && ids.get(0) == R.id.chip_open_mine;
            list.setAdapter(xemDonCuaToi ? adapterDon : adapter);

            Views.text(findViewById(android.R.id.content), R.id.tv_open_hint,
                    xemDonCuaToi ? R.string.claim_mine_hint : R.string.open_shifts_hint);
            load();
        });
        load();
    }

    private void bindDon(View row, ShiftClaim k, int position) {
        Views.text(row, R.id.tv_myclaim_shift, k.patientName);
        Views.text(row, R.id.tv_myclaim_when,
                k.shiftStart == null ? "" : Dates.friendlyDay(k.shiftStart.toLocalDate())
                        + " · " + Dates.fmtRange(k.shiftStart, k.shiftEnd));
        Views.text(row, R.id.tv_myclaim_meta, getString(R.string.claim_sent_fmt,
                k.serviceName == null ? "" : k.serviceName,
                k.claimedAt == null ? "" : Dates.fmtDateTime(k.claimedAt)));

        Views.text(row, R.id.tv_myclaim_status, k.status == null ? "" : k.status.label());

        View nut = row.findViewById(R.id.btn_myclaim_withdraw);
        boolean rutDuoc = k.status == ClaimStatus.PENDING;
        nut.setVisibility(rutDuoc ? View.VISIBLE : View.GONE);
        nut.setOnClickListener(v -> confirm(getString(R.string.claim_withdraw),
                getString(R.string.claim_withdraw_confirm),
                getString(R.string.action_confirm),
                () -> callService(() -> {
                    service.withdraw(k.claimId);
                    return true;
                }, ok -> {
                    toast(getString(R.string.claim_withdrawn));
                    load();
                })));
    }

    private void bind(View row, OpenShift o, int position) {
        Views.text(row, R.id.tv_open_when, Dates.friendlyDay(o.startAt.toLocalDate())
                + " · " + Dates.fmtRange(o.startAt, o.endAt));
        Views.text(row, R.id.tv_open_patient, getString(R.string.open_shift_patient_fmt,
                o.patientName, o.serviceName));
        Views.text(row, R.id.tv_open_meta, getString(R.string.open_shift_meta_fmt,
                o.areaHint, o.hours(), o.pendingClaims));

        Views.show(row, R.id.tv_open_familiar, o.isFamiliarPatient());

        MaterialButton btn = row.findViewById(R.id.btn_open_claim);
        btn.setEnabled(!o.alreadyClaimed);
        btn.setText(o.alreadyClaimed
                ? R.string.open_shift_claimed_action
                : R.string.open_shift_claim_action);
        btn.setOnClickListener(v -> confirmClaim(o));
    }

    private void confirmClaim(OpenShift o) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.open_shift_confirm_title)
                .setMessage(R.string.open_shift_confirm_msg)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> service.claim(o.shiftId, null),
                        id -> {
                            toast(getString(R.string.open_shift_claimed_toast));
                            load();
                        }))
                .show();
    }

    private void load() {
        if (xemDonCuaToi) {
            callService(() -> service.myClaims(50), ds -> {
                adapterDon.submit(ds);
                tvEmpty.setText(R.string.claim_none);
                tvEmpty.setVisibility(ds.isEmpty() ? View.VISIBLE : View.GONE);
            });
            return;
        }
        callService(() -> service.openShiftsForMe(100), ds -> {
            adapter.submit(ds);
            tvEmpty.setText(R.string.open_shifts_empty);
            tvEmpty.setVisibility(ds.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
