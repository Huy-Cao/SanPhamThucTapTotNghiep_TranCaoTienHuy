package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Money;
import com.example.appchamsocbenhnhan.data.model.StaffingForecast;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.math.BigDecimal;

public class StaffingForecastActivity extends BaseActivity {

    private final com.example.appchamsocbenhnhan.domain.service.ForecastService service =
            new com.example.appchamsocbenhnhan.domain.service.ForecastService();

    private SimpleAdapter<StaffingForecast> adapter;
    private TextView tvEmpty;

    private static final int WEEKS = 6;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_staffing_forecast);

        tvEmpty = findViewById(R.id.tv_forecast_empty);

        adapter = new SimpleAdapter<>(R.layout.item_forecast, this::bind, null);
        Views.vertical(findViewById(R.id.list_forecast), adapter);
        load();
    }

    private void bind(View row, StaffingForecast f, int position) {
        Views.text(row, R.id.tv_fc_week, getString(R.string.forecast_week_fmt,
                Dates.fmtDate(f.weekStart), Dates.fmtDate(f.weekEnd())));
        Views.text(row, R.id.tv_fc_demand, getString(R.string.forecast_demand_fmt,
                f.totalShifts, hours(f.requiredHours), f.unassignedShifts));
        Views.text(row, R.id.tv_fc_gap, getString(R.string.forecast_gap_fmt,
                hours(f.unassignedHours), hours(f.availableHours)));

        ((TextView) row.findViewById(R.id.tv_fc_status)).setText(
                f.isShort() ? R.string.forecast_short : R.string.forecast_ok);
    }

    private static String hours(double v) {
        return Money.hours(BigDecimal.valueOf(v));
    }

    private void load() {
        callService(() -> service.forecast(WEEKS), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
