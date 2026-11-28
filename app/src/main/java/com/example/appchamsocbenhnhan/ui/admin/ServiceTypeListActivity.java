package com.example.appchamsocbenhnhan.ui.admin;

import android.os.Bundle;
import android.view.View;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.service.ServiceTypeService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public class ServiceTypeListActivity extends BaseActivity {

    private final ServiceTypeService service = new ServiceTypeService();
    private SimpleAdapter<ServiceType> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_service_type_list);

        BottomNav.attach(this, R.id.nav_services);

        adapter = new SimpleAdapter<>(R.layout.item_service_type, this::bind, this::editDialog);
        Views.vertical(findViewById(R.id.list_services), adapter);

        ExtendedFloatingActionButton fab = findViewById(R.id.fab_add_service);
        fab.setOnClickListener(v -> createDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.list(false), items -> {
            adapter.submit(items);
            Views.show(findViewById(android.R.id.content), R.id.tv_service_empty,
                    items.isEmpty());
        });
    }

    private void bind(View row, ServiceType t, int position) {

        Views.text(row, R.id.tv_svc_name, t.serviceName
                + (t.active ? "" : " · " + getString(R.string.svc_inactive)));
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        Views.text(row, R.id.tv_svc_rate, getString(R.string.money_per_hour,
                nf.format(t.defaultHourlyRate)));

        row.setAlpha(t.active ? 1f : 0.5f);

        ChipGroup group = row.findViewById(R.id.chip_group_svc_skills);
        group.removeAllViews();
        if (t.requiredSkills != null) {
            for (Skill s : t.requiredSkills) {
                Chip chip = new Chip(this);
                chip.setText(s.skillName);
                chip.setCheckable(false);
                chip.setClickable(false);
                group.addView(chip);
            }
        }

        row.setOnLongClickListener(v -> {
            toggleActive(t);
            return true;
        });
    }

    private void toggleActive(ServiceType t) {
        boolean target = !t.active;
        confirm(getString(target ? R.string.svc_reopen_title : R.string.svc_close_title),
                getString(target ? R.string.svc_reopen_msg : R.string.svc_close_msg,
                        t.serviceName),
                getString(R.string.action_confirm),
                () -> callService(() -> {
                    service.setActive(t.serviceTypeId, target);
                    return true;
                }, ok -> {
                    toast(getString(target ? R.string.svc_reopened : R.string.svc_closed));
                    onResume();
                }));
    }

    private void createDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_service_type, null);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.service_add)
                .setView(content)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    ServiceType t = new ServiceType();
                    t.serviceCode = text(content, R.id.et_svc_code);
                    t.serviceName = text(content, R.id.et_svc_name);
                    t.description = text(content, R.id.et_svc_desc);
                    t.defaultHourlyRate = money(content, R.id.et_svc_rate);
                    callService(() -> service.create(t), id -> {
                        toast(getString(R.string.svc_saved));
                        onResume();
                    });
                })
                .show();
    }

    private void editDialog(ServiceType t) {
        View content = getLayoutInflater().inflate(R.layout.dialog_service_type, null);
        ((TextInputEditText) content.findViewById(R.id.et_svc_code)).setText(t.serviceCode);
        content.findViewById(R.id.et_svc_code).setEnabled(false);
        ((TextInputEditText) content.findViewById(R.id.et_svc_name)).setText(t.serviceName);
        ((TextInputEditText) content.findViewById(R.id.et_svc_desc)).setText(t.description);
        ((TextInputEditText) content.findViewById(R.id.et_svc_rate))
                .setText(t.defaultHourlyRate.toPlainString());

        new MaterialAlertDialogBuilder(this)
                .setTitle(t.serviceName)
                .setView(content)
                .setNeutralButton(R.string.service_required_skills,
                        (d, w) -> skillDialog(t))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    t.serviceName = text(content, R.id.et_svc_name);
                    t.description = text(content, R.id.et_svc_desc);
                    t.defaultHourlyRate = money(content, R.id.et_svc_rate);
                    callService(() -> {
                        service.update(t);
                        return true;
                    }, ok -> {
                        toast(getString(R.string.svc_saved));
                        onResume();
                    });
                })
                .show();
    }

    private void skillDialog(ServiceType t) {
        callService(() -> service.skillMatrix(t.serviceTypeId), skills -> {
            String[] names = new String[skills.size()];
            boolean[] checked = new boolean[skills.size()];
            for (int i = 0; i < skills.size(); i++) {
                names[i] = skills.get(i).skillName;
                checked[i] = skills.get(i).owned;
            }
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.service_required_skills)
                    .setMultiChoiceItems(names, checked, (d, which, isChecked) ->
                            callService(() -> {
                                service.setRequiredSkill(t.serviceTypeId,
                                        skills.get(which).skillId, isChecked);
                                return true;
                            }, ok -> {
                            }, () -> {
                            }))
                    .setPositiveButton(R.string.action_close, (d, w) -> onResume())
                    .show();
        });
    }

    private String text(View root, int id) {
        TextInputEditText et = root.findViewById(id);
        return et.getText() == null ? null : et.getText().toString().trim();
    }

    private BigDecimal money(View root, int id) {
        String s = text(root, id);
        if (s == null || s.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(s.replaceAll("[^0-9.]", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
