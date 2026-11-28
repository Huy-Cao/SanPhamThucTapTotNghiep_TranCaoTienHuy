package com.example.appchamsocbenhnhan.ui.admin;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.model.AuditLog;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class AuditLogActivity extends BaseActivity {

    private final AdminService service = new AdminService();

    private SimpleAdapter<AuditLog> adapter;
    private TextView tvEmpty;
    private String action;
    private String keyword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_audit_log);

        BottomNav.attach(this, R.id.nav_audit);

        tvEmpty = findViewById(R.id.tv_audit_empty);
        adapter = new SimpleAdapter<>(R.layout.item_audit_log, this::bind, null);
        Views.vertical(findViewById(R.id.list_audit), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_audit_filter);
        if (chips != null) {
            chips.setOnCheckedStateChangeListener((g, ids) -> {
                if (ids.isEmpty()) {
                    return;
                }
                int id = ids.get(0);
                action = id == R.id.chip_audit_create ? AuditDao.CREATE
                        : id == R.id.chip_audit_update ? AuditDao.UPDATE
                        : id == R.id.chip_audit_delete ? AuditDao.DELETE : null;
                load();
            });
        }

        TextInputEditText search = findViewById(R.id.et_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                keyword = e.toString().trim();
            }
        });
        search.setOnEditorActionListener((v, id, ev) -> {
            load();
            hideKeyboard();
            return true;
        });
    }

    private void bind(View row, AuditLog a, int position) {
        Views.text(row, R.id.tv_audit_action,
                (a.userName == null ? getString(R.string.audit_system) : a.userName)
                        + " · " + a.detail);
        Views.text(row, R.id.tv_audit_meta,
                a.action + " · " + a.entityType + " · " + Dates.fmtDateTime(a.createdAt));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.auditLog(action, keyword, 200), (List<AuditLog> items) -> {
            adapter.submit(items);
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
