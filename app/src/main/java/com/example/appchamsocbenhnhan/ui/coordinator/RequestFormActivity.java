package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.ServiceTypeService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RequestFormActivity extends FormActivity {

    private final RequestService service = new RequestService();
    private final PatientService patients = new PatientService();
    private final ServiceTypeService serviceTypes = new ServiceTypeService();

    private List<ServiceType> types = new ArrayList<>();
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_request_form);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        bindDatePicker(R.id.act_req_start, LocalDate.now().minusDays(7), null);
        bindDatePicker(R.id.act_req_end, LocalDate.now(), null);

        findViewById(R.id.callout_required_skills).setVisibility(View.GONE);

        TextWatcher recalc = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                updateEstimate();
            }
        };
        ((TextInputEditText) findViewById(R.id.et_req_hours)).addTextChangedListener(recalc);
        ((TextInputEditText) findViewById(R.id.et_req_rate)).addTextChangedListener(recalc);

        btnSave = findViewById(R.id.btn_save_request);
        btnSave.setOnClickListener(v -> save());

        loadLists();
    }

    private void loadLists() {
        callService(() -> patients.search(null, EntityStatus.ACTIVE), (List<Patient> list) -> {
            List<Option> opts = new ArrayList<>();
            for (Patient p : list) {
                opts.add(new Option(p.patientId, p.fullName + " · " + p.patientCode));
            }
            bindDropdown(R.id.act_req_patient, opts);
        });

        callService(() -> serviceTypes.list(true), (List<ServiceType> list) -> {
            types = list;
            List<Option> opts = new ArrayList<>();
            for (ServiceType t : list) {
                opts.add(new Option(t.serviceTypeId, t.serviceName));
            }
            bindDropdown(R.id.act_req_service, opts);

            com.google.android.material.textfield.MaterialAutoCompleteTextView view =
                    findViewById(R.id.act_req_service);
            view.setOnItemClickListener((parent, v, position, id) -> {
                ServiceType t = list.get(position);
                presetChoice(R.id.act_req_service, t.serviceTypeId);

                setText(R.id.et_req_rate, t.defaultHourlyRate.toPlainString());
                showRequiredSkills(t);
                updateEstimate();
            });
        });
    }

    private void showRequiredSkills(ServiceType t) {
        View callout = findViewById(R.id.callout_required_skills);
        if (t.requiredSkills == null || t.requiredSkills.isEmpty()) {
            callout.setVisibility(View.GONE);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Skill s : t.requiredSkills) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(s.skillName);
        }
        callout.setVisibility(View.VISIBLE);
        ((TextView) callout.findViewById(R.id.callout_title))
                .setText(R.string.request_required_skills);
        ((TextView) callout.findViewById(R.id.callout_message)).setText(sb.toString());
    }

    private void updateEstimate() {
        BigDecimal hours = decimalOf(R.id.et_req_hours);
        BigDecimal rate = moneyOf(R.id.et_req_rate);
        LocalDate from = dateOf(R.id.act_req_start);
        LocalDate to = dateOf(R.id.act_req_end);

        TextView tv = findViewById(R.id.tv_estimate);
        if (hours == null || rate == null || from == null || to == null || to.isBefore(from)) {
            tv.setText(R.string.request_estimate_pending);
            return;
        }
        long days = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;
        BigDecimal total = rate.multiply(hours).multiply(BigDecimal.valueOf(days));
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        tv.setText(getString(R.string.request_estimate_fmt, nf.format(total), days));
    }

    private void save() {
        hideKeyboard();
        setError(R.id.til_req_patient, null);
        setError(R.id.til_req_service, null);

        Long patientId = chosenOf(R.id.act_req_patient);
        if (patientId == null) {
            setError(R.id.til_req_patient, getString(R.string.err_required_patient));
            return;
        }
        Long serviceId = chosenOf(R.id.act_req_service);
        if (serviceId == null) {
            setError(R.id.til_req_service, getString(R.string.err_required_service));
            return;
        }
        LocalDate from = dateOf(R.id.act_req_start);
        LocalDate to = dateOf(R.id.act_req_end);
        if (from == null || to == null) {
            snack(getString(R.string.err_required_period));
            return;
        }

        BigDecimal hours = decimalOf(R.id.et_req_hours);
        BigDecimal rate = moneyOf(R.id.et_req_rate);
        String note = textOf(R.id.et_req_note);

        setBusy(btnSave, true);
        callService(() -> service.create(patientId, serviceId.intValue(), from, to,
                        hours, rate, note),
                id -> {
                    toast(getString(R.string.request_created));
                    finish();
                },
                () -> setBusy(btnSave, false));
    }
}
