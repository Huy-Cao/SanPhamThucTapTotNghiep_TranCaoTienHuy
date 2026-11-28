package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.dao.LookupDao;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.Gender;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PatientFormActivity extends FormActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private final PatientService service = new PatientService();
    private final LookupDao lookup = new LookupDao();

    private long patientId;
    private Patient editing;
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_form);
        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(patientId > 0 ? R.string.patient_edit : R.string.patient_new_title);

        bindDatePicker(R.id.act_patient_dob, LocalDate.now().minusYears(120), LocalDate.now());

        List<Option> genders = new ArrayList<>();
        for (Gender g : Gender.values()) {
            genders.add(new Option(g.ordinal(), g.label()));
        }
        bindDropdown(R.id.act_patient_gender, genders);

        loadProvinces();

        btnSave = findViewById(R.id.btn_save_patient);
        btnSave.setOnClickListener(v -> save());

        if (patientId > 0) {
            callService(() -> service.detail(patientId), this::fill);
        }
    }

    private void loadProvinces() {
        callService(lookup::provinces, provinces -> {
            List<Option> opts = new ArrayList<>();
            for (LookupDao.Item i : provinces) {
                opts.add(new Option(i.id, i.name));
            }
            bindDropdown(R.id.act_patient_province, opts);
            findViewById(R.id.act_patient_province).setOnClickListener(v -> {
            });

            com.google.android.material.textfield.MaterialAutoCompleteTextView prov =
                    findViewById(R.id.act_patient_province);
            prov.setOnItemClickListener((parent, view, position, id) -> {
                long provinceId = opts.get(position).id;
                presetChoice(R.id.act_patient_province, provinceId);
                loadDistricts((int) provinceId);
            });
        });
    }

    private void loadDistricts(int provinceId) {
        callService(() -> lookup.districts(provinceId), districts -> {
            List<Option> opts = new ArrayList<>();
            for (LookupDao.Item i : districts) {
                opts.add(new Option(i.id, i.name));
            }
            bindDropdown(R.id.act_patient_district, opts);
            setText(R.id.act_patient_district, null);
        });
    }

    private void fill(Patient p) {
        editing = p;
        setText(R.id.et_patient_name, p.fullName);
        setText(R.id.et_patient_phone, p.phone);
        setText(R.id.et_patient_address, p.addressLine);
        setText(R.id.et_patient_note, p.note);
        presetDate(R.id.act_patient_dob, p.dateOfBirth);
        if (p.gender != null) {
            presetChoice(R.id.act_patient_gender, p.gender.ordinal());
        }
    }

    private void save() {
        hideKeyboard();
        Patient p = collect();
        if (p == null) {
            return;
        }
        if (patientId > 0) {
            doSave(p);
            return;
        }

        callService(() -> service.checkDuplicates(p), dups -> {
            if (dups.isEmpty()) {
                doSave(p);
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (Patient d : dups) {
                sb.append("• ").append(d.fullName).append(" (").append(d.patientCode).append(")");
                if (d.phone != null) {
                    sb.append(" · ").append(d.phone);
                }
                sb.append("\n");
            }
            confirm(getString(R.string.patient_dup_title),
                    getString(R.string.patient_dup_msg, sb.toString().trim()),
                    getString(R.string.patient_dup_continue),
                    () -> doSave(p));
        });
    }

    private void doSave(Patient p) {
        setBusy(btnSave, true);
        callService(() -> {
            if (patientId > 0) {
                p.patientId = patientId;
                service.update(p);
                return patientId;
            }
            return service.create(p);
        }, id -> {
            toast(getString(R.string.patient_saved));
            finish();
        }, () -> setBusy(btnSave, false));
    }

    private Patient collect() {
        setError(R.id.til_patient_name, null);
        setError(R.id.til_patient_gender, null);

        Patient p = new Patient();
        p.fullName = textOf(R.id.et_patient_name);
        if (isBlank(p.fullName)) {
            setError(R.id.til_patient_name, getString(R.string.err_required_name));
            return null;
        }

        p.dateOfBirth = dateOf(R.id.act_patient_dob);

        Long g = chosenOf(R.id.act_patient_gender);
        if (g == null && editing == null) {
            setError(R.id.til_patient_gender, getString(R.string.err_required_gender));
            return null;
        }
        p.gender = g != null ? Gender.values()[g.intValue()]
                : editing != null ? editing.gender : null;

        p.phone = textOf(R.id.et_patient_phone);
        p.addressLine = textOf(R.id.et_patient_address);
        p.note = textOf(R.id.et_patient_note);

        Long d = chosenOf(R.id.act_patient_district);
        p.districtId = d != null ? d.intValue()
                : editing != null ? editing.districtId : null;
        p.status = EntityStatus.ACTIVE;
        return p;
    }
}
