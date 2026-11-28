package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.FallRisk;
import com.example.appchamsocbenhnhan.data.model.TrendFinding;
import com.example.appchamsocbenhnhan.domain.model.TrendSeverity;
import com.example.appchamsocbenhnhan.domain.service.FallRiskService;
import com.example.appchamsocbenhnhan.domain.service.VitalTrendService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.ArrayList;
import java.util.List;

public class CareAlertsActivity extends BaseActivity {

    private final VitalTrendService trends = new VitalTrendService();
    private final FallRiskService fallRisk = new FallRiskService();

    private SimpleAdapter<TrendFinding> trendAdapter;
    private SimpleAdapter<FallRisk> fallAdapter;
    private TextView tvTrendEmpty;
    private TextView tvFallEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_care_alerts);

        tvTrendEmpty = findViewById(R.id.tv_trends_empty);
        tvFallEmpty = findViewById(R.id.tv_fall_empty);

        trendAdapter = new SimpleAdapter<>(R.layout.item_trend, this::bindTrend,
                t -> open(PatientInsightsActivity.class,
                        PatientInsightsActivity.EXTRA_PATIENT_ID, t.patientId));
        Views.vertical(findViewById(R.id.list_trends), trendAdapter);

        fallAdapter = new SimpleAdapter<>(R.layout.item_fall_risk, this::bindFall, null);
        Views.vertical(findViewById(R.id.list_fall_risk), fallAdapter);

        load();
    }

    private void bindTrend(View row, TrendFinding t, int position) {
        Views.text(row, R.id.tv_trend_patient,
                getString(R.string.trend_patient_fmt, t.patientName, t.metric));
        Views.text(row, R.id.tv_trend_message, t.message);
        Views.text(row, R.id.tv_trend_evidence,
                t.evidence == null ? "" : String.join(System.lineSeparator(), t.evidence));

        ((TextView) row.findViewById(R.id.tv_trend_severity))
                .setText(t.severity == null ? "" : t.severity.label());

        int color = t.severity == TrendSeverity.URGENT ? R.color.severity_critical
                : t.severity == TrendSeverity.CONCERN ? R.color.severity_high
                : R.color.severity_medium;
        row.findViewById(R.id.bar_trend)
                .setBackgroundTintList(getColorStateList(color));
    }

    private void bindFall(View row, FallRisk r, int position) {
        Views.text(row, R.id.tv_fall_patient, r.patientName);
        Views.text(row, R.id.tv_fall_factors,
                r.factors == null ? "" : String.join(" ", r.factors));
        ((TextView) row.findViewById(R.id.tv_fall_level)).setText(r.level());
    }

    private void load() {
        callService(trends::scanAll, list -> {
            trendAdapter.submit(list);
            tvTrendEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
        callService(() -> fallRisk.ranked(50), list -> {
            List<FallRisk> high = new ArrayList<>();
            for (FallRisk r : list) {
                if (r.isHigh()) {
                    high.add(r);
                }
            }
            fallAdapter.submit(high);
            tvFallEmpty.setVisibility(high.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
