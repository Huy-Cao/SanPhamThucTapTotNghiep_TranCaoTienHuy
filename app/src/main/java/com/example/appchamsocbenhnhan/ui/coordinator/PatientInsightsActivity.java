package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.TrendFinding;
import com.example.appchamsocbenhnhan.domain.model.TrendSeverity;
import com.example.appchamsocbenhnhan.domain.service.FallRiskService;
import com.example.appchamsocbenhnhan.domain.service.VitalTrendService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class PatientInsightsActivity extends BaseActivity {

    public static final String EXTRA_PATIENT_ID = "patient_id";

    private final VitalTrendService trends = new VitalTrendService();
    private final FallRiskService fallRisk = new FallRiskService();

    private SimpleAdapter<TrendFinding> adapter;
    private TextView tvEmpty;
    private long patientId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_insights);

        patientId = getIntent().getLongExtra(EXTRA_PATIENT_ID, 0);
        tvEmpty = findViewById(R.id.tv_ins_trends_empty);

        adapter = new SimpleAdapter<>(R.layout.item_trend, this::bindTrend, null);
        Views.vertical(findViewById(R.id.list_ins_trends), adapter);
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
        row.findViewById(R.id.bar_trend).setBackgroundTintList(getColorStateList(color));
    }

    private void load() {
        callService(() -> fallRisk.forPatient(patientId), r -> {
            ((TextView) findViewById(R.id.tv_ins_fall_level)).setText(r.level());
            ((TextView) findViewById(R.id.tv_ins_fall_factors)).setText(
                    r.factors == null ? "" : String.join(System.lineSeparator(), r.factors));
        });
        callService(() -> trends.findingsFor(patientId), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
