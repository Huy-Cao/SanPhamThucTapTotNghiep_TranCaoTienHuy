package com.example.appchamsocbenhnhan.ui.admin;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class CaregiverListActivity extends BaseActivity {

    private final CaregiverService service = new CaregiverService();

    private SimpleAdapter<Caregiver> adapter;
    private TextView tvEmpty;
    private CaregiverStatus filter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_caregiver_list);

        BottomNav.attach(this, R.id.nav_caregivers);

        tvEmpty = findViewById(R.id.tv_caregiver_empty);
        adapter = new SimpleAdapter<>(R.layout.item_caregiver, this::bind,
                g -> open(CaregiverFormActivity.class,
                        CaregiverFormActivity.EXTRA_CAREGIVER_ID, g.caregiverId));
        Views.vertical(findViewById(R.id.list_caregivers), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_cg_filter);
        if (chips != null) {
            chips.setOnCheckedStateChangeListener((g, ids) -> {
                if (ids.isEmpty()) {
                    return;
                }
                int id = ids.get(0);
                filter = id == R.id.chip_cg_available ? CaregiverStatus.AVAILABLE
                        : id == R.id.chip_cg_busy ? CaregiverStatus.BUSY
                        : id == R.id.chip_cg_leave ? CaregiverStatus.ON_LEAVE : null;
                load();
            });
        }

        ExtendedFloatingActionButton fab = findViewById(R.id.fab_add_caregiver);
        fab.setOnClickListener(v -> open(CaregiverFormActivity.class));
    }

    private void bind(View row, Caregiver g, int position) {
        Views.text(row, R.id.tv_cg_name, g.fullName);

        Views.text(row, R.id.tv_cg_meta, getString(R.string.cg_meta_fmt,
                g.yearsOfExp, g.skillCount));

        TextView status = row.findViewById(R.id.tv_cg_status);
        status.setText(g.status == null ? "" : g.status.label());
        boolean ready = g.status == CaregiverStatus.AVAILABLE;
        status.setTextColor(getColor(ready ? R.color.status_completed : R.color.status_cancelled));
        status.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getColor(ready ? R.color.status_completed_bg : R.color.status_cancelled_bg)));

        View warn = row.findViewById(R.id.row_cg_warning);
        boolean expired = g.hasExpiredCertificate();
        boolean expiring = g.hasExpiringCertificate();
        warn.setVisibility(expired || expiring ? View.VISIBLE : View.GONE);
        if (expired || expiring) {

            TextView tv = warn.findViewById(R.id.tv_cg_warning);
            tv.setText(expired
                    ? getString(R.string.cg_cert_expired,
                            Dates.fmtDate(g.nearestCertExpiry))
                    : getString(R.string.cg_cert_expiring,
                            Dates.fmtDate(g.nearestCertExpiry)));
            tv.setTextColor(getColor(expired
                    ? R.color.severity_critical : R.color.severity_medium));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.search(null, filter), (List<Caregiver> items) -> {
            adapter.submit(items);
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
