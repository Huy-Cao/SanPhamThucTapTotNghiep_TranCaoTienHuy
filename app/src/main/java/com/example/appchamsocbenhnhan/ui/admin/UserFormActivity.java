package com.example.appchamsocbenhnhan.ui.admin;

import android.os.Bundle;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.model.UserStatus;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class UserFormActivity extends FormActivity {

    private final AdminService service = new AdminService();
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_form);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        List<Option> statuses = new ArrayList<>();
        for (UserStatus s : UserStatus.values()) {
            statuses.add(new Option(s.ordinal(), s.label()));
        }
        bindDropdown(R.id.act_user_status, statuses);
        presetChoice(R.id.act_user_status, UserStatus.ACTIVE.ordinal());

        btnSave = findViewById(R.id.btn_save_user);
        btnSave.setOnClickListener(v -> save());
    }

    private void save() {
        hideKeyboard();
        setError(R.id.til_user_fullname, null);
        setError(R.id.til_user_username, null);
        setError(R.id.til_user_email, null);
        setError(R.id.til_user_password, null);

        String name = textOf(R.id.et_user_fullname);
        String username = textOf(R.id.et_user_username);
        String email = textOf(R.id.et_user_email);
        String phone = textOf(R.id.et_user_phone);
        String password = textOf(R.id.et_user_password);

        if (isBlank(name)) {
            setError(R.id.til_user_fullname, getString(R.string.err_required_name));
            return;
        }
        if (isBlank(username)) {
            setError(R.id.til_user_username, getString(R.string.user_err_username));
            return;
        }
        if (isBlank(email)) {
            setError(R.id.til_user_email, getString(R.string.user_err_email));
            return;
        }
        if (isBlank(password)) {
            setError(R.id.til_user_password, getString(R.string.user_err_password));
            return;
        }

        Set<RoleCode> roles = selectedRoles();
        if (roles.isEmpty()) {
            snack(getString(R.string.user_err_roles));
            return;
        }

        setBusy(btnSave, true);
        callService(() -> service.createUser(name, username, email, phone, password, roles),
                id -> {
                    toast(getString(R.string.user_created));
                    finish();
                },
                () -> setBusy(btnSave, false));
    }

    private Set<RoleCode> selectedRoles() {
        Set<RoleCode> set = EnumSet.noneOf(RoleCode.class);
        addIf(set, R.id.chip_role_admin, RoleCode.ADMIN);
        addIf(set, R.id.chip_role_coord, RoleCode.COORDINATOR);
        addIf(set, R.id.chip_role_cg, RoleCode.CAREGIVER);
        addIf(set, R.id.chip_role_family, RoleCode.FAMILY);
        return set;
    }

    private void addIf(Set<RoleCode> set, int chipId, RoleCode role) {
        Chip c = findViewById(chipId);
        if (c != null && c.isChecked()) {
            set.add(role);
        }
    }
}
