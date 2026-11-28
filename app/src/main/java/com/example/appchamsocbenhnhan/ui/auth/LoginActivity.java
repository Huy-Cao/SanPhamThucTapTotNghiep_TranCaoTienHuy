package com.example.appchamsocbenhnhan.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.domain.service.AuthService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.RoleRouter;

public class LoginActivity extends BaseActivity {

    private final AuthService auth = new AuthService();

    private TextInputLayout tilUser;
    private TextInputLayout tilPass;
    private TextInputEditText etUser;
    private TextInputEditText etPass;
    private MaterialButton btnLogin;

    @Override
    protected boolean requiresLogin() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        tilUser = findViewById(R.id.til_username);
        tilPass = findViewById(R.id.til_password);
        etUser = findViewById(R.id.et_username);
        etPass = findViewById(R.id.et_password);
        btnLogin = findViewById(R.id.btn_login);

        btnLogin.setOnClickListener(v -> doLogin());

        etPass.setOnEditorActionListener((v, actionId, event) -> {
            doLogin();
            return true;
        });

        findViewById(R.id.btn_forgot).setOnClickListener(v ->
                snack(getString(R.string.login_forgot_hint)));
    }

    private void doLogin() {
        hideKeyboard();
        tilUser.setError(null);
        tilPass.setError(null);

        String user = etUser.getText() == null ? "" : etUser.getText().toString();
        String pass = etPass.getText() == null ? "" : etPass.getText().toString();

        if (TextUtils.isEmpty(user.trim())) {
            tilUser.setError(getString(R.string.login_err_username));
            return;
        }
        if (TextUtils.isEmpty(pass)) {
            tilPass.setError(getString(R.string.login_err_password));
            return;
        }

        setBusy(btnLogin, true);
        btnLogin.setText(R.string.login_in_progress);

        callService(
                () -> auth.login(user, pass),
                u -> {
                    toast(getString(R.string.login_welcome_back, u.displayName()));
                    RoleRouter.goHome(this);
                    finish();
                },
                () -> {
                    setBusy(btnLogin, false);
                    btnLogin.setText(R.string.login_button);
                });
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (Session.isLoggedIn()) {
            RoleRouter.goHome(this);
            finish();
        }
    }
}
