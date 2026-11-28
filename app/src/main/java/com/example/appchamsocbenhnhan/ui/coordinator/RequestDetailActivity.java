package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.ui.common.Views;
import com.example.appchamsocbenhnhan.core.util.Money;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.ServiceTypeService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;

import java.text.NumberFormat;
import java.util.Locale;

public class RequestDetailActivity extends BaseActivity {

    public static final String EXTRA_REQUEST_ID = "request_id";

    private final RequestService service = new RequestService();
    private final ServiceTypeService serviceTypes = new ServiceTypeService();

    private long requestId;
    private ServiceRequest request;
    private MaterialButton btnApprove;
    private MaterialButton btnReject;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_request_detail);
        requestId = getIntent().getLongExtra(EXTRA_REQUEST_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        btnApprove = findViewById(R.id.btn_approve_request);
        btnReject = findViewById(R.id.btn_reject_request);
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.byId(requestId), this::bind);
    }

    private void bind(ServiceRequest r) {
        request = r;

        ((TextView) findViewById(R.id.tv_detail_req_patient)).setText(r.patientName);

        TextView status = findViewById(R.id.tv_detail_req_status);
        status.setText(r.status == null ? "" : r.status.label());

        View root = getWindow().getDecorView();
        Views.field(root, R.id.field_req_service, R.string.request_service, r.serviceName);
        Views.field(root, R.id.field_req_period, R.string.request_period, khoangNgay(r));
        Views.field(root, R.id.field_req_hours, R.string.request_hours,
                r.hoursPerDay == null ? null : r.hoursPerDay.toPlainString());
        Views.field(root, R.id.field_req_rate, R.string.request_rate,
                r.agreedHourlyRate == null ? null
                        : getString(R.string.money_per_hour, Money.money(r.agreedHourlyRate)));
        Views.donDuongKe(root, R.id.field_req_service);

        callService(() -> serviceTypes.byId(r.serviceTypeId), this::bindSkills);
        bindActions(r);
    }

    private String khoangNgay(ServiceRequest r) {
        if (r.startDate == null) {
            return null;
        }
        return r.endDate == null
                ? Dates.fmtDate(r.startDate)
                : Dates.fmtDate(r.startDate) + " – " + Dates.fmtDate(r.endDate);
    }

    private void bindSkills(ServiceType t) {
        ChipGroup group = findViewById(R.id.chip_group_req_skills);
        group.removeAllViews();
        if (t == null || t.requiredSkills == null) {
            return;
        }
        for (Skill s : t.requiredSkills) {
            Chip chip = new Chip(this);
            chip.setText(s.skillName);
            chip.setCheckable(false);
            chip.setClickable(false);
            group.addView(chip);
        }
    }

    private void bindActions(ServiceRequest r) {
        btnApprove.setVisibility(View.VISIBLE);
        btnReject.setVisibility(View.VISIBLE);

        if (r.status == RequestStatus.PENDING || r.status == RequestStatus.ASSESSING) {
            btnApprove.setText(R.string.request_approve);
            btnApprove.setOnClickListener(v -> approve());
            btnReject.setText(R.string.request_reject);
            btnReject.setOnClickListener(v -> reject());

        } else if (r.status == RequestStatus.APPROVED) {

            btnApprove.setText(R.string.request_create_plan);
            btnApprove.setOnClickListener(v ->
                    open(CarePlanFormActivity.class,
                            CarePlanFormActivity.EXTRA_REQUEST_ID, requestId));
            btnReject.setVisibility(View.GONE);

        } else {
            btnApprove.setVisibility(View.GONE);
            btnReject.setVisibility(View.GONE);
        }
    }

    private void approve() {
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        String cost = nf.format(request.estimatedCost());
        confirm(getString(R.string.request_approve_title),
                getString(R.string.request_approve_msg, cost),
                getString(R.string.request_approve),
                () -> callService(() -> {
                    service.changeStatus(requestId, RequestStatus.APPROVED, "Duyệt yêu cầu");
                    return true;
                }, ok -> {
                    toast(getString(R.string.request_approved));
                    onResume();
                }));
    }

    private void reject() {
        TextInputLayout til = new TextInputLayout(this);
        TextInputEditText et = new TextInputEditText(this);
        et.setHint(getString(R.string.request_reject_reason));
        et.setMinLines(2);
        til.addView(et);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_l);
        til.setPadding(pad, pad, pad, 0);

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.request_reject)
                .setView(til)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> {
                    String reason = et.getText() == null ? "" : et.getText().toString().trim();
                    if (reason.isEmpty()) {
                        snack(getString(R.string.request_err_reason));
                        return;
                    }
                    callService(() -> {
                        service.changeStatus(requestId, RequestStatus.REJECTED, reason);
                        return true;
                    }, ok -> {
                        toast(getString(R.string.request_rejected));
                        finish();
                    });
                })
                .show();
    }
}
