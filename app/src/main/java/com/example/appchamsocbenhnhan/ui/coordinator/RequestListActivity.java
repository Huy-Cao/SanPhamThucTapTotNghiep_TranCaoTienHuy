package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class RequestListActivity extends BaseActivity {

    private static final NumberFormat TIEN = NumberFormat.getInstance(new Locale("vi", "VN"));

    private final RequestService service = new RequestService();
    private SimpleAdapter<ServiceRequest> adapter;
    private TextView tvEmpty;
    private RequestStatus filter = RequestStatus.PENDING;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_request_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvEmpty = findViewById(R.id.tv_req_empty);
        adapter = new SimpleAdapter<>(R.layout.item_request, this::bind,
                r -> open(RequestDetailActivity.class,
                        RequestDetailActivity.EXTRA_REQUEST_ID, r.requestId));
        Views.vertical(findViewById(R.id.list_requests), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_req_filter);
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            filter = id == R.id.chip_req_pending ? RequestStatus.PENDING
                    : id == R.id.chip_req_approved ? RequestStatus.APPROVED
                    : id == R.id.chip_req_rejected ? RequestStatus.REJECTED : null;
            load();
        });

        ExtendedFloatingActionButton fab = findViewById(R.id.fab_new_request);
        fab.setOnClickListener(v -> open(RequestFormActivity.class));
    }

    @Override
    protected void onResume() {
        super.onResume();

        load();
    }

    private void load() {
        callService(() -> service.list(filter, 200), (List<ServiceRequest> list) -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void bind(View row, ServiceRequest r, int position) {
        Views.text(row, R.id.tv_req_patient, r.patientName);
        Views.text(row, R.id.tv_req_service, r.serviceName);
        Views.text(row, R.id.tv_req_period,
                Dates.fmtDate(r.startDate) + " – " + Dates.fmtDate(r.endDate));

        Views.text(row, R.id.tv_req_amount,
                r.agreedHourlyRate == null || r.hoursPerDay == null
                        ? getString(R.string.common_dash)
                        : TIEN.format(r.estimatedCost()) + " ₫");

        TextView status = row.findViewById(R.id.tv_req_status);
        status.setText(r.status == null ? "" : r.status.label());
    }
}
