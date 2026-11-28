package com.example.appchamsocbenhnhan.ui.common;

import android.os.Bundle;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.service.AuthService;
import com.example.appchamsocbenhnhan.domain.service.ProfileService;

public class ProfileActivity extends BaseActivity {

    private final ProfileService service = new ProfileService();
    private final AuthService auth = new AuthService();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        findViewById(R.id.row_profile_edit).setOnClickListener(v ->
                open(EditProfileActivity.class));
        findViewById(R.id.row_profile_password).setOnClickListener(v ->
                open(ChangePasswordActivity.class));
        findViewById(R.id.row_profile_notifications).setOnClickListener(v ->
                open(NotificationsActivity.class));

        findViewById(R.id.btn_logout).setOnClickListener(v ->
                confirm(getString(R.string.profile_logout),
                        getString(R.string.profile_logout_confirm),
                        getString(R.string.profile_logout),
                        () -> {
                            auth.logout();
                            goToLogin();
                        }));
    }

    @Override
    protected void onResume() {
        super.onResume();

        callService(service::myProfile, this::hien);
    }

    private void hien(ProfileService.MyProfile m) {
        text(R.id.tv_profile_name, m.fullName);
        text(R.id.tv_profile_roles, tenVaiTro(m.roles));
        text(R.id.tv_profile_username, m.username);
        text(R.id.tv_profile_email, m.email);
        text(R.id.tv_profile_phone, m.phone);
        text(R.id.tv_profile_address, diaChi(m));
    }

    private void text(int id, String value) {

        ((TextView) findViewById(id)).setText(
                value == null || value.trim().isEmpty() ? "—" : value);
    }

    private String diaChi(ProfileService.MyProfile m) {
        StringBuilder sb = new StringBuilder();
        if (m.addressLine != null && !m.addressLine.trim().isEmpty()) {
            sb.append(m.addressLine.trim());
        }
        if (m.districtName != null && !m.districtName.isEmpty()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(m.districtName);
        }
        if (m.provinceName != null && !m.provinceName.isEmpty()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(m.provinceName);
        }
        return sb.toString();
    }

    private String tenVaiTro(String roles) {
        if (roles == null || roles.trim().isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String code : roles.split(",")) {
            String ma = code.trim();
            if (ma.isEmpty()) {
                continue;
            }
            RoleCode r = RoleCode.from(ma);
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(r != null ? r.label() : ma);
        }
        return sb.toString();
    }
}
