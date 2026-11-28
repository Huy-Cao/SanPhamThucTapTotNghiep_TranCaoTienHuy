package com.example.appchamsocbenhnhan.ui.admin;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.model.UserStatus;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class UserListActivity extends BaseActivity {

    private final AdminService service = new AdminService();

    private SimpleAdapter<AdminService.UserRow> adapter;
    private TextView tvEmpty;
    private RoleCode filter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_list);

        tvEmpty = findViewById(R.id.tv_user_empty);
        adapter = new SimpleAdapter<>(R.layout.item_user, this::bind, this::showActions);
        Views.vertical(findViewById(R.id.list_users), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_user_filter);
        if (chips != null) {
            chips.setOnCheckedStateChangeListener((g, ids) -> {
                if (ids.isEmpty()) {
                    return;
                }
                int id = ids.get(0);
                filter = id == R.id.chip_user_admin ? RoleCode.ADMIN
                        : id == R.id.chip_user_coord ? RoleCode.COORDINATOR
                        : id == R.id.chip_user_cg ? RoleCode.CAREGIVER
                        : id == R.id.chip_user_family ? RoleCode.FAMILY : null;
                load();
            });
        }

        ExtendedFloatingActionButton fab = findViewById(R.id.fab_add_user);
        fab.setOnClickListener(v -> open(UserFormActivity.class));

        BottomNav.attach(this, R.id.nav_users);
    }

    private void bind(View row, AdminService.UserRow u, int position) {
        Views.text(row, R.id.tv_user_name, u.fullName);
        Views.text(row, R.id.tv_user_login, u.username);

        ChipGroup roles = row.findViewById(R.id.chip_group_user_roles);
        roles.removeAllViews();
        if (u.roles != null) {
            for (String code : u.roles.split(",")) {
                RoleCode r = RoleCode.from(code);
                if (r == null) {
                    continue;
                }
                Chip chip = new Chip(this);
                chip.setText(r.label());
                chip.setCheckable(false);
                chip.setClickable(false);
                roles.addView(chip);
            }
        }

        TextView status = row.findViewById(R.id.tv_user_status);
        boolean active = u.status == UserStatus.ACTIVE;
        status.setText(u.status == null ? "" : u.status.label());
        status.setTextColor(getColor(active ? R.color.status_completed : R.color.status_cancelled));
        status.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getColor(active ? R.color.status_completed_bg : R.color.status_cancelled_bg)));
    }

    private void showActions(AdminService.UserRow u) {
        boolean active = u.status == UserStatus.ACTIVE;
        String[] actions = {
                active ? getString(R.string.user_lock) : getString(R.string.user_unlock),
                getString(R.string.user_reset_password),
                getString(R.string.user_edit_roles)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(u.fullName)
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        toggleStatus(u, active);
                    } else if (which == 1) {
                        resetPassword(u);
                    } else {
                        doiVaiTro(u);
                    }
                })
                .show();
    }

    private void doiVaiTro(AdminService.UserRow u) {

        final RoleCode[] tatCa = {
                RoleCode.ADMIN, RoleCode.COORDINATOR, RoleCode.CAREGIVER, RoleCode.FAMILY
        };
        String[] nhan = new String[tatCa.length];
        final boolean[] chon = new boolean[tatCa.length];

        Set<RoleCode> dangCo = EnumSet.noneOf(RoleCode.class);
        if (u.roles != null) {
            for (String code : u.roles.split(",")) {
                RoleCode r = RoleCode.from(code);
                if (r != null) {
                    dangCo.add(r);
                }
            }
        }
        for (int i = 0; i < tatCa.length; i++) {
            nhan[i] = tatCa[i].label();
            chon[i] = dangCo.contains(tatCa[i]);
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.user_edit_roles))

                .setMultiChoiceItems(nhan, chon, (d, i, co) -> chon[i] = co)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    Set<RoleCode> moi = EnumSet.noneOf(RoleCode.class);
                    for (int i = 0; i < tatCa.length; i++) {
                        if (chon[i]) {
                            moi.add(tatCa[i]);
                        }
                    }
                    if (moi.isEmpty()) {
                        snack(getString(R.string.user_err_roles));
                        return;
                    }
                    if (moi.equals(dangCo)) {
                        return;
                    }
                    callService(() -> {
                        service.setRoles(u.userId, moi);
                        return true;
                    }, ok -> {
                        snack(getString(R.string.user_roles_changed));
                        load();
                    });
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void toggleStatus(AdminService.UserRow u, boolean currentlyActive) {
        UserStatus target = currentlyActive ? UserStatus.LOCKED : UserStatus.ACTIVE;
        confirm(currentlyActive ? getString(R.string.user_lock) : getString(R.string.user_unlock),
                getString(currentlyActive ? R.string.user_lock_msg : R.string.user_unlock_msg,
                        u.fullName),
                getString(R.string.action_confirm),
                () -> callService(() -> {
                    service.setUserStatus(u.userId, target);
                    return true;
                }, ok -> {
                    toast(getString(R.string.user_status_changed));
                    load();
                }));
    }

    private void resetPassword(AdminService.UserRow u) {
        String temp = "HomeCare@" + (1000 + new java.util.Random().nextInt(9000));
        confirm(getString(R.string.user_reset_password),
                getString(R.string.user_reset_msg, u.fullName, temp),
                getString(R.string.action_confirm),
                () -> callService(() -> {
                    service.resetPassword(u.userId, temp);
                    return true;
                }, ok -> new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.user_reset_done_title)
                        .setMessage(getString(R.string.user_reset_done_msg, u.username, temp))
                        .setPositiveButton(R.string.action_close, null)
                        .show()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.listUsers(null, filter),
                (List<AdminService.UserRow> items) -> {
                    adapter.submit(items);
                    tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }
}
