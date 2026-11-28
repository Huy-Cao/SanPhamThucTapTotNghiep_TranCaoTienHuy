package com.example.appchamsocbenhnhan.ui.admin;

import android.os.Bundle;
import android.view.View;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class CaregiverFormActivity extends FormActivity {

    public static final String EXTRA_CAREGIVER_ID = "caregiver_id";

    private final CaregiverService service = new CaregiverService();
    private final AdminService admin = new AdminService();

    private long caregiverId;
    private Caregiver editing;
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_caregiver_form);
        caregiverId = getIntent().getLongExtra(EXTRA_CAREGIVER_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        bindDatePicker(R.id.act_cg_hire, LocalDate.now().minusYears(50), LocalDate.now());

        btnSave = findViewById(R.id.btn_save_caregiver);
        btnSave.setOnClickListener(v -> save());

        if (caregiverId > 0) {

            findViewById(R.id.til_cg_account).setVisibility(View.GONE);
            callService(() -> service.detail(caregiverId), this::fill);
            addSkillShortcut();
        } else {
            loadAccounts();
        }
    }

    private void loadAccounts() {
        callService(() -> admin.listUsers(null,
                        com.example.appchamsocbenhnhan.domain.model.RoleCode.CAREGIVER),
                users -> {
                    List<Option> opts = new ArrayList<>();
                    for (AdminService.UserRow u : users) {
                        opts.add(new Option(u.userId, u.fullName + " · " + u.username));
                    }
                    bindDropdown(R.id.act_cg_account, opts);
                });
    }

    private void addSkillShortcut() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.getMenu().clear();
        toolbar.getMenu().add(0, 1, 0, R.string.cg_skills_title)
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        toolbar.getMenu().add(0, 2, 1, R.string.cert_add)
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                open(CaregiverSkillsActivity.class,
                        CaregiverSkillsActivity.EXTRA_CAREGIVER_ID, caregiverId);
            } else if (item.getItemId() == 2) {
                CertificateFormActivity.start(this, caregiverId);
            }
            return true;
        });
    }

    private void fill(Caregiver g) {
        editing = g;
        setText(R.id.et_cg_exp, String.valueOf(g.yearsOfExp));
        setText(R.id.et_cg_rate, g.hourlyRate == null ? "" : g.hourlyRate.toPlainString());
        setText(R.id.et_cg_bio, g.bio);
        presetDate(R.id.act_cg_hire, g.hireDate);
    }

    private void save() {
        hideKeyboard();
        setError(R.id.til_cg_account, null);
        setError(R.id.til_cg_rate, null);

        Caregiver g = new Caregiver();
        g.caregiverId = caregiverId;

        g.caregiverCode = null;
        g.hireDate = dateOf(R.id.act_cg_hire);
        Integer exp = intOf(R.id.et_cg_exp);
        g.yearsOfExp = exp == null ? 0 : exp;
        g.hourlyRate = moneyOf(R.id.et_cg_rate);
        g.bio = textOf(R.id.et_cg_bio);

        if (g.hourlyRate == null) {
            setError(R.id.til_cg_rate, getString(R.string.cg_err_rate));
            return;
        }

        if (caregiverId == 0) {
            Long userId = chosenOf(R.id.act_cg_account);
            if (userId == null) {
                setError(R.id.til_cg_account, getString(R.string.cg_err_account));
                return;
            }
            g.userId = userId;
        } else if (editing != null) {
            g.userId = editing.userId;
        }

        setBusy(btnSave, true);
        callService(() -> {
            if (caregiverId > 0) {
                service.update(g);
                return caregiverId;
            }
            return service.create(g);
        }, id -> {
            toast(getString(R.string.cg_saved));
            open(CaregiverSkillsActivity.class,
                    CaregiverSkillsActivity.EXTRA_CAREGIVER_ID, id);
            finish();
        }, () -> setBusy(btnSave, false));
    }
}
