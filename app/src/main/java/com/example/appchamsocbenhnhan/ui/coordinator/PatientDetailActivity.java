package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.Assessment;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.service.AssessmentService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class PatientDetailActivity extends BaseActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private final PatientService service = new PatientService();
    private final AssessmentService assessments = new AssessmentService();

    private long patientId;
    private Patient patient;
    private SimpleAdapter<PatientContact> contactAdapter;
    private SimpleAdapter<Shift> historyAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_detail);
        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_edit) {
                open(PatientFormActivity.class, PatientFormActivity.EXTRA_PATIENT_ID, patientId);
                return true;
            }
            return false;
        });

        contactAdapter = new SimpleAdapter<>(R.layout.item_contact, this::bindContact, null);
        Views.vertical(findViewById(R.id.list_contacts), contactAdapter);

        historyAdapter = new SimpleAdapter<>(R.layout.part_schedule_row, this::bindShift, null);
        Views.vertical(findViewById(R.id.list_history), historyAdapter);

        findViewById(R.id.card_assessment).setOnClickListener(v ->
                open(AssessmentFormActivity.class,
                        AssessmentFormActivity.EXTRA_PATIENT_ID, patientId));

        findViewById(R.id.btn_insights).setOnClickListener(v ->
                open(PatientInsightsActivity.class,
                        PatientInsightsActivity.EXTRA_PATIENT_ID, patientId));

        findViewById(R.id.btn_medications).setOnClickListener(v ->
                open(MedicationListActivity.class,
                        MedicationListActivity.EXTRA_PATIENT_ID, patientId));
        findViewById(R.id.btn_invoices).setOnClickListener(v ->
                open(InvoiceListActivity.class));

        findViewById(R.id.btn_preferences).setOnClickListener(v ->
                open(PatientPreferenceActivity.class,
                        PatientPreferenceActivity.EXTRA_PATIENT_ID, patientId));

        findViewById(R.id.btn_deactivate).setOnClickListener(v -> deactivate());

        java.util.List<View> headers = new java.util.ArrayList<>();
        findHeaders(findViewById(android.R.id.content), headers);
        if (headers.size() >= 1) {
            bindHeader(headers.get(0), R.string.patient_section_contact,
                    R.string.common_add, v -> ContactFormActivity.start(this, patientId));
        }
        if (headers.size() >= 2) {
            bindHeader(headers.get(1), R.string.patient_section_assessment,
                    R.string.patient_create_assessment,
                    v -> open(AssessmentFormActivity.class,
                            AssessmentFormActivity.EXTRA_PATIENT_ID, patientId));
        }
        if (headers.size() >= 3) {
            bindHeader(headers.get(2), R.string.patient_section_history, 0, null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.detail(patientId), this::bind);
        callService(() -> service.contacts(patientId), items -> contactAdapter.submit(items));
        callService(() -> assessments.current(patientId), this::bindAssessment);
    }

    private void findHeaders(View root, java.util.List<View> out) {
        if (root.findViewById(R.id.tv_section_title) != null
                && root.findViewById(R.id.btn_section_action) != null
                && root.getId() != android.R.id.content) {
            out.add(root);
            return;
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                findHeaders(g.getChildAt(i), out);
            }
        }
    }

    private void bindHeader(View header, int titleRes, int actionRes,
                            View.OnClickListener onAction) {
        ((TextView) header.findViewById(R.id.tv_section_title)).setText(titleRes);
        View btn = header.findViewById(R.id.btn_section_action);
        if (onAction == null || actionRes == 0) {
            btn.setVisibility(View.GONE);
            return;
        }
        ((com.google.android.material.button.MaterialButton) btn).setText(actionRes);
        btn.setOnClickListener(onAction);
    }

    private void bind(Patient p) {
        patient = p;
        ((TextView) findViewById(R.id.tv_detail_name)).setText(p.fullName);

        TextView status = findViewById(R.id.tv_detail_status);
        boolean active = p.isActive();
        status.setText(active ? R.string.patient_status_active : R.string.patient_status_inactive);
        status.setTextColor(getColor(active ? R.color.status_completed : R.color.status_cancelled));
        status.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getColor(active ? R.color.status_completed_bg : R.color.status_cancelled_bg)));

        View root = getWindow().getDecorView();
        Views.field(root, R.id.field_patient_phone, R.string.patient_phone, p.phone);
        Views.field(root, R.id.field_patient_address, R.string.patient_address, diaChi(p));
        Views.field(root, R.id.field_patient_dob, R.string.patient_dob, ngaySinh(p));
        Views.donDuongKe(root, R.id.field_patient_phone);

        findViewById(R.id.btn_deactivate).setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private String diaChi(Patient p) {
        if (p.addressLine == null || p.addressLine.trim().isEmpty()) {
            return p.districtName;
        }
        return p.districtName == null ? p.addressLine : p.addressLine + ", " + p.districtName;
    }

    private String ngaySinh(Patient p) {
        if (p.dateOfBirth == null) {
            return null;
        }
        String ngay = Dates.fmtDate(p.dateOfBirth);
        return p.age() >= 0
                ? ngay + " · " + getString(R.string.patient_age_fmt, p.age())
                : ngay;
    }

    private void bindAssessment(Assessment a) {
        TextView version = findViewById(R.id.tv_assessment_version);
        ChipGroup group = findViewById(R.id.chip_group_adl);
        group.removeAllViews();

        if (a == null) {
            version.setText(R.string.patient_no_assessment);
            return;
        }
        String label = getString(R.string.assess_version_fmt, a.versionNo,
                Dates.fmtDate(a.assessedAt.toLocalDate()),
                AssessmentService.dependencyLabel(a));
        if (AssessmentService.isStale(a)) {
            label = label + " · " + getString(R.string.assess_stale);
            version.setTextColor(getColor(R.color.severity_medium));
        }
        version.setText(label);

        for (AdlDomain d : a.items) {
            if (d.level == null) {
                continue;
            }
            Chip chip = new Chip(this);
            chip.setText(getString(R.string.assess_chip_fmt, d.domainName, d.level.label()));
            chip.setCheckable(false);
            chip.setClickable(false);
            group.addView(chip);
        }
    }

    private void bindContact(View row, PatientContact k, int position) {
        Views.text(row, R.id.tv_contact_name, k.fullName);
        Views.text(row, R.id.tv_contact_meta,
                (k.relationship == null ? "" : k.relationship.label() + " · ") + k.phone);
        Views.show(row, R.id.tv_contact_primary, k.isPrimary);
        row.findViewById(R.id.btn_contact_call).setOnClickListener(v -> dial(k.phone));
    }

    private void bindShift(View row, Shift s, int position) {
        Views.text(row, R.id.tv_row_start, Dates.fmtTime(s.startAt));
        Views.text(row, R.id.tv_row_end, Dates.fmtTime(s.endAt));
        Views.text(row, R.id.tv_row_patient, Dates.friendlyDay(s.startAt.toLocalDate()));
        Views.text(row, R.id.tv_row_service, s.serviceName);
        Views.text(row, R.id.tv_row_caregiver,
                s.caregiverName == null ? getString(R.string.schedule_unassigned_slot)
                        : s.caregiverName);
        StatusPill.apply(row.findViewById(R.id.tv_row_status), s.status);
        Views.show(row, R.id.btn_row_assign, false);
    }

    private void dial(String phone) {
        if (phone == null) {
            return;
        }
        try {
            startActivity(new android.content.Intent(android.content.Intent.ACTION_DIAL,
                    android.net.Uri.parse("tel:" + phone)));
        } catch (RuntimeException e) {
            snack(getString(R.string.err_no_dialer));
        }
    }

    private void deactivate() {
        confirm(getString(R.string.patient_deactivate),
                getString(R.string.patient_deactivate_confirm,
                        patient == null ? "" : patient.fullName),
                getString(R.string.patient_deactivate),
                () -> callService(() -> {
                    service.deactivate(patientId);
                    return true;
                }, ok -> {
                    toast(getString(R.string.patient_deactivated));
                    finish();
                }));
    }
}
