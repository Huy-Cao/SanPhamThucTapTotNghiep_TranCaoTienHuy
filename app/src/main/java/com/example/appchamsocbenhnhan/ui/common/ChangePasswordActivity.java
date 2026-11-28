package com.example.appchamsocbenhnhan.ui.common;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.domain.service.AuthService;

public class ChangePasswordActivity extends FormActivity {

    private final AuthService auth = new AuthService();
    private MaterialButton btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        View callout = findViewById(R.id.callout_pwd);
        ((TextView) callout.findViewById(R.id.callout_title)).setText(R.string.pwd_safe_title);
        ((TextView) callout.findViewById(R.id.callout_message)).setText(R.string.pwd_safe_msg);

        btnSave = findViewById(R.id.btn_save_password);
        btnSave.setOnClickListener(v -> save());
    }

    private void save() {
        hideKeyboard();
        setError(R.id.til_pwd_current, null);
        setError(R.id.til_pwd_new, null);
        setError(R.id.til_pwd_confirm, null);

        String current = textOf(R.id.et_pwd_current);
        String next = textOf(R.id.et_pwd_new);
        String confirm = textOf(R.id.et_pwd_confirm);

        if (isBlank(current)) {
            setError(R.id.til_pwd_current, getString(R.string.pwd_err_current));
            return;
        }
        if (isBlank(next)) {
            setError(R.id.til_pwd_new, getString(R.string.pwd_err_new));
            return;
        }
        if (!next.equals(confirm)) {
            setError(R.id.til_pwd_confirm, getString(R.string.pwd_err_mismatch));
            return;
        }

        setBusy(btnSave, true);
        callService(() -> {
            auth.changeMyPassword(current, next, confirm);
            return true;
        }, ok -> {
            toast(getString(R.string.pwd_changed));
            finish();
        }, () -> setBusy(btnSave, false));
    }
}
