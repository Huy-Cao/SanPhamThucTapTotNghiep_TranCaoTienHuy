package com.example.appchamsocbenhnhan.ui.admin;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.time.LocalDate;

public class CertificateFormActivity extends FormActivity {

    private static final String EXTRA_CAREGIVER_ID = "caregiver_id";

    private final CaregiverService service = new CaregiverService();

    private long caregiverId;
    private MaterialButton btnSave;

    public static void start(Context ctx, long caregiverId) {
        Intent i = new Intent(ctx, CertificateFormActivity.class);
        i.putExtra(EXTRA_CAREGIVER_ID, caregiverId);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_certificate_form);
        caregiverId = getIntent().getLongExtra(EXTRA_CAREGIVER_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        bindDatePicker(R.id.act_cert_issue, LocalDate.now().minusYears(50), LocalDate.now());
        bindDatePicker(R.id.act_cert_expiry, LocalDate.now(), null);

        MaterialSwitch noExpiry = findViewById(R.id.sw_cert_no_expiry);
        View expiryBox = findViewById(R.id.til_cert_expiry);
        noExpiry.setOnCheckedChangeListener((b, checked) -> {
            expiryBox.setVisibility(checked ? View.GONE : View.VISIBLE);
            if (checked) {
                setText(R.id.act_cert_expiry, null);
            }
        });

        findViewById(R.id.btn_cert_file).setOnClickListener(v ->
                snack(getString(R.string.cert_file_todo)));

        btnSave = findViewById(R.id.btn_save_cert);
        btnSave.setOnClickListener(v -> save());
    }

    private void save() {
        hideKeyboard();
        setError(R.id.til_cert_name, null);
        setError(R.id.til_cert_issue, null);

        Certificate t = new Certificate();
        t.caregiverId = caregiverId;
        t.certificateName = textOf(R.id.et_cert_name);
        if (isBlank(t.certificateName)) {
            setError(R.id.til_cert_name, getString(R.string.cert_err_name));
            return;
        }
        t.issuedBy = textOf(R.id.et_cert_issuer);
        t.issueDate = dateOf(R.id.act_cert_issue);
        if (t.issueDate == null) {
            setError(R.id.til_cert_issue, getString(R.string.cert_err_issue_date));
            return;
        }
        boolean noExpiry = ((MaterialSwitch) findViewById(R.id.sw_cert_no_expiry)).isChecked();
        t.expiryDate = noExpiry ? null : dateOf(R.id.act_cert_expiry);

        setBusy(btnSave, true);
        callService(() -> service.addCertificate(t), id -> {
            toast(getString(R.string.cert_saved));
            finish();
        }, () -> setBusy(btnSave, false));
    }
}
