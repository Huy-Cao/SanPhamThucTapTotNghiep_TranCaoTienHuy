package com.example.appchamsocbenhnhan.ui.coordinator;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AssignCaregiverActivity extends BaseActivity {

    private static final String EXTRA_SHIFT_ID = "shift_id";

    private final SchedulingService service = new SchedulingService();

    private long shiftId;
    private Adapter adapter;

    private final List<CaregiverCandidate> tatCa = new ArrayList<>();

    private TextView tieuDeNhom;
    private TextView khiTrong;

    public static void start(Context ctx, long shiftId) {
        Intent i = new Intent(ctx, AssignCaregiverActivity.class);
        i.putExtra(EXTRA_SHIFT_ID, shiftId);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assign_caregiver);
        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);

        findViewById(R.id.btn_view_suggestions).setOnClickListener(v ->
                open(AssignmentSuggestionActivity.class,
                        AssignmentSuggestionActivity.EXTRA_SHIFT_ID, shiftId));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        RecyclerView list = findViewById(R.id.list_candidates);
        adapter = new Adapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        list.setNestedScrollingEnabled(false);

        tieuDeNhom = findViewById(R.id.tv_group_suitable);
        khiTrong = findViewById(R.id.tv_candidate_empty);

        ((com.google.android.material.textfield.TextInputEditText)
                findViewById(R.id.et_cand_search))
                .addTextChangedListener(new android.text.TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int a, int b, int c) {
                    }

                    @Override
                    public void afterTextChanged(android.text.Editable e) {
                        loc(e == null ? "" : e.toString());
                    }
                });
    }

    private void loc(String tuKhoa) {
        String k = khongDau(tuKhoa).trim();
        List<CaregiverCandidate> hienRa = new ArrayList<>();
        for (CaregiverCandidate c : tatCa) {
            if (k.isEmpty() || khongDau(c.caregiver.fullName).contains(k)) {
                hienRa.add(c);
            }
        }
        adapter.submit(hienRa);

        int phanCongDuoc = 0;
        for (CaregiverCandidate c : hienRa) {
            if (c.isAssignable()) {
                phanCongDuoc++;
            }
        }

        tieuDeNhom.setVisibility(hienRa.isEmpty() ? View.GONE : View.VISIBLE);
        tieuDeNhom.setText(getString(R.string.assign_group_count,
                phanCongDuoc, hienRa.size()));

        khiTrong.setVisibility(hienRa.isEmpty() ? View.VISIBLE : View.GONE);
        khiTrong.setText(tatCa.isEmpty()
                ? R.string.candidate_empty : R.string.assign_search_empty);
    }

    private static String khongDau(String s) {
        if (s == null) {
            return "";
        }
        String tach = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(tach.length());
        for (int i = 0; i < tach.length(); i++) {
            char c = tach.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK) {
                continue;
            }

            sb.append(c == 'đ' ? 'd' : c == 'Đ' ? 'D' : c);
        }
        return sb.toString().toLowerCase(new Locale("vi", "VN"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(() -> service.shiftDetail(shiftId), this::bindShift);
        callService(() -> service.candidatesFor(shiftId), items -> {
            tatCa.clear();
            tatCa.addAll(items);
            loc(((TextView) findViewById(R.id.et_cand_search)).getText().toString());
        });
    }

    private void bindShift(Shift s) {
        if (s == null) {
            return;
        }

        View canhBao = findViewById(R.id.callout_replace);
        boolean daCoNguoi = s.caregiverName != null && !s.caregiverName.trim().isEmpty();
        canhBao.setVisibility(daCoNguoi ? View.VISIBLE : View.GONE);
        if (daCoNguoi) {
            ((TextView) canhBao.findViewById(R.id.callout_title))
                    .setText(R.string.assign_replace_title);
            ((TextView) canhBao.findViewById(R.id.callout_message))
                    .setText(getString(R.string.assign_replace_msg, s.caregiverName));
        }
        ((TextView) findViewById(R.id.tv_assign_shift)).setText(getString(
                R.string.assign_shift_line, s.patientName,
                Dates.friendlyDay(s.startAt.toLocalDate()),
                Dates.fmtRange(s.startAt, s.endAt)));
        ((TextView) findViewById(R.id.tv_assign_service)).setText(getString(
                R.string.assign_service_line, s.serviceName,
                s.patientAddress == null ? "" : s.patientAddress));
    }

    private void doAssign(CaregiverCandidate k) {
        String name = k.caregiver.fullName;
        confirm(getString(R.string.assign_confirm_title),
                getString(R.string.assign_confirm_msg, name),
                getString(R.string.assign_confirm),
                () -> callService(() -> {
                    service.assign(shiftId, k.caregiver.caregiverId);
                    return true;
                }, ok -> {
                    toast(getString(R.string.assign_done, name));
                    finish();
                }));
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {

        private final List<CaregiverCandidate> items = new ArrayList<>();

        void submit(List<CaregiverCandidate> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_caregiver_candidate, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            CaregiverCandidate k = items.get(position);

            h.name.setText(k.caregiver.fullName);
            h.meta.setText(getString(R.string.assign_cand_meta,
                    k.caregiver.yearsOfExp, k.hoursThatDay));
            h.rate.setText(formatMoney(k.caregiver.hourlyRate));

            boolean ok = k.isAssignable();
            h.verdict.setText(ok ? R.string.assign_suitable : R.string.assign_not_suitable);
            paintPill(h.verdict, ok);

            setReason(h.iconSkill, h.textSkill, k.hasAllSkills,
                    getString(R.string.assign_reason_ok_skill),
                    getString(R.string.assign_reason_missing_fmt,
                            android.text.TextUtils.join(", ", k.missingSkills)));

            setReason(h.iconConflict, h.textConflict, !k.hasConflict,
                    getString(R.string.assign_reason_free),
                    k.conflictDetail == null
                            ? getString(R.string.assign_reason_conflict) : k.conflictDetail);

            h.itemView.setAlpha(ok ? 1f : 0.55f);
            h.itemView.setOnClickListener(v -> {
                if (!ok) {
                    snack(getString(R.string.assign_blocked_hint));
                    return;
                }
                if (k.hasWarning()) {

                    confirm(getString(R.string.assign_warn_title),
                            warningText(k),
                            getString(R.string.assign_confirm),
                            () -> doAssign(k));
                } else {
                    doAssign(k);
                }
            });
        }

        private String warningText(CaregiverCandidate k) {
            StringBuilder sb = new StringBuilder();
            if (!k.certificateValid) {
                sb.append(getString(R.string.assign_warn_cert)).append("\n");
            }
            if (k.restTooShort) {
                sb.append(getString(R.string.assign_warn_rest)).append("\n");
            }
            if (k.hoursThatDay > 8) {
                sb.append(getString(R.string.assign_warn_hours, k.hoursThatDay)).append("\n");
            }
            return sb.toString().trim();
        }

        private void setReason(ImageView icon, TextView text, boolean ok,
                               String okMsg, String badMsg) {
            text.setText(ok ? okMsg : badMsg);
            int color = ContextCompat.getColor(AssignCaregiverActivity.this,
                    ok ? R.color.status_completed : R.color.severity_critical);
            icon.setImageResource(ok ? R.drawable.ic_check_circle : R.drawable.ic_block);
            icon.setImageTintList(android.content.res.ColorStateList.valueOf(color));
            text.setTextColor(color);
        }

        private void paintPill(TextView pill, boolean ok) {
            int fg = ContextCompat.getColor(AssignCaregiverActivity.this,
                    ok ? R.color.status_completed : R.color.severity_critical);
            int bg = ContextCompat.getColor(AssignCaregiverActivity.this,
                    ok ? R.color.status_completed_bg : R.color.severity_critical_bg);
            pill.setTextColor(fg);
            pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(bg));
            pill.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    ok ? R.drawable.ic_check_circle : R.drawable.ic_block, 0, 0, 0);
            androidx.core.widget.TextViewCompat.setCompoundDrawableTintList(
                    pill, android.content.res.ColorStateList.valueOf(fg));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final TextView name;
            final TextView meta;
            final TextView verdict;
            final TextView rate;
            final ImageView iconSkill;
            final TextView textSkill;
            final ImageView iconConflict;
            final TextView textConflict;

            VH(@NonNull View v) {
                super(v);
                name = v.findViewById(R.id.tv_cand_name);
                meta = v.findViewById(R.id.tv_cand_meta);
                verdict = v.findViewById(R.id.tv_cand_verdict);
                rate = v.findViewById(R.id.tv_cand_rate);
                iconSkill = v.findViewById(R.id.iv_reason_skill);
                textSkill = v.findViewById(R.id.tv_reason_skill);
                iconConflict = v.findViewById(R.id.iv_reason_conflict);
                textConflict = v.findViewById(R.id.tv_reason_conflict);
            }
        }
    }

    private String formatMoney(java.math.BigDecimal v) {
        if (v == null) {
            return "";
        }
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        return getString(R.string.money_per_hour, nf.format(v));
    }
}
