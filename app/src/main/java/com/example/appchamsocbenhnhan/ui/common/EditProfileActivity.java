package com.example.appchamsocbenhnhan.ui.common;

import android.os.Bundle;
import android.view.View;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.dao.LookupDao;
import com.example.appchamsocbenhnhan.domain.service.ProfileService;

import java.util.ArrayList;
import java.util.List;

public class EditProfileActivity extends FormActivity {

    private final ProfileService service = new ProfileService();
    private final LookupDao lookup = new LookupDao();

    private ProfileService.MyProfile dangSua;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        View callout = findViewById(R.id.callout_profile_readonly);
        ((android.widget.TextView) callout.findViewById(R.id.callout_title))
                .setText(R.string.profile_readonly_title);
        ((android.widget.TextView) callout.findViewById(R.id.callout_message))
                .setText(R.string.profile_readonly_msg);

        MaterialButton btnSave = findViewById(R.id.btn_save_profile);
        btnSave.setOnClickListener(v -> luu(btnSave));

        napTinh();
        callService(service::myProfile, this::hien);
    }

    private void hien(ProfileService.MyProfile m) {
        dangSua = m;
        setText(R.id.et_profile_name, m.fullName);
        setText(R.id.et_profile_phone, m.phone);
        setText(R.id.et_profile_address, m.addressLine);
        setText(R.id.et_profile_avatar, m.avatarUrl);
        setText(R.id.et_profile_username, m.username);
        setText(R.id.et_profile_email, m.email);

        setText(R.id.act_profile_province, m.provinceName);
        setText(R.id.act_profile_district, m.districtName);
    }

    private void napTinh() {
        callService(lookup::provinces, provinces -> {
            List<Option> opts = new ArrayList<>();
            for (LookupDao.Item i : provinces) {
                opts.add(new Option(i.id, i.name));
            }
            bindDropdown(R.id.act_profile_province, opts);
            MaterialAutoCompleteTextView prov = findViewById(R.id.act_profile_province);
            prov.setOnItemClickListener((parent, view, position, id) -> {
                long provinceId = opts.get(position).id;
                presetChoice(R.id.act_profile_province, provinceId);
                napQuan((int) provinceId);
            });
        });
    }

    private void napQuan(int provinceId) {
        callService(() -> lookup.districts(provinceId), districts -> {
            List<Option> opts = new ArrayList<>();
            for (LookupDao.Item i : districts) {
                opts.add(new Option(i.id, i.name));
            }
            bindDropdown(R.id.act_profile_district, opts);

            setText(R.id.act_profile_district, null);
        });
    }

    private void luu(View btn) {
        Long quan = chosenOf(R.id.act_profile_district);

        Integer districtId = quan != null ? quan.intValue()
                : (dangSua != null ? dangSua.districtId : null);

        setBusy(btn, true);
        callService(() -> {
            service.updateMyProfile(
                    textOf(R.id.et_profile_name),
                    textOf(R.id.et_profile_phone),
                    textOf(R.id.et_profile_avatar),
                    textOf(R.id.et_profile_address),
                    districtId);
            return true;
        }, ok -> {
            toast(getString(R.string.profile_saved));
            finish();
        }, () -> setBusy(btn, false));
    }
}
