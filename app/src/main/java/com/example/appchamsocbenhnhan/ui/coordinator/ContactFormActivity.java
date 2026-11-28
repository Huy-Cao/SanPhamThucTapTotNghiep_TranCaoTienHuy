package com.example.appchamsocbenhnhan.ui.coordinator;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.domain.model.Relationship;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.util.ArrayList;
import java.util.List;

public class ContactFormActivity extends FormActivity {

    private static final String EXTRA_PATIENT_ID = "patient_id";

    private final PatientService service = new PatientService();

    private long patientId;
    private MaterialButton btnSave;

    public static void start(Context ctx, long patientId) {
        Intent i = new Intent(ctx, ContactFormActivity.class);
        i.putExtra(EXTRA_PATIENT_ID, patientId);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contact_form);
        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        List<Option> rels = new ArrayList<>();
        for (Relationship r : Relationship.values()) {
            rels.add(new Option(r.ordinal(), r.label()));
        }
        bindDropdown(R.id.act_contact_rel, rels);

        View callout = findViewById(R.id.callout_primary);
        ((TextView) callout.findViewById(R.id.callout_title))
                .setText(R.string.contact_primary_title);
        ((TextView) callout.findViewById(R.id.callout_message))
                .setText(R.string.contact_primary_hint);
        callout.setVisibility(View.GONE);

        MaterialSwitch primary = findViewById(R.id.sw_contact_primary);
        primary.setOnCheckedChangeListener((b, checked) ->
                callout.setVisibility(checked ? View.VISIBLE : View.GONE));

        btnSave = findViewById(R.id.btn_save_contact);
        btnSave.setOnClickListener(v -> save());
    }

    private void save() {
        hideKeyboard();
        setError(R.id.til_contact_name, null);
        setError(R.id.til_contact_rel, null);
        setError(R.id.til_contact_phone, null);

        PatientContact k = new PatientContact();
        k.patientId = patientId;
        k.fullName = textOf(R.id.et_contact_name);
        if (isBlank(k.fullName)) {
            setError(R.id.til_contact_name, getString(R.string.err_required_name));
            return;
        }
        Long rel = chosenOf(R.id.act_contact_rel);
        if (rel == null) {
            setError(R.id.til_contact_rel, getString(R.string.err_required_relationship));
            return;
        }
        k.relationship = Relationship.values()[rel.intValue()];

        k.phone = textOf(R.id.et_contact_phone);
        if (isBlank(k.phone)) {
            setError(R.id.til_contact_phone, getString(R.string.err_required_phone));
            return;
        }
        k.email = textOf(R.id.et_contact_email);
        k.isPrimary = ((MaterialSwitch) findViewById(R.id.sw_contact_primary)).isChecked();
        k.canViewCare = ((MaterialSwitch) findViewById(R.id.sw_contact_view)).isChecked();

        setBusy(btnSave, true);
        callService(() -> service.saveContact(k), id -> {
            toast(getString(R.string.contact_saved));
            finish();
        }, () -> setBusy(btnSave, false));
    }
}
