package com.example.appchamsocbenhnhan.ui.family;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Incident;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class FamilyIncidentsActivity extends BaseActivity {

    private final FamilyService service = new FamilyService();
    private SimpleAdapter<Incident> adapter;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_family_incidents);

        View callout = findViewById(R.id.callout_readonly);
        ((TextView) callout.findViewById(R.id.callout_title))
                .setText(R.string.family_readonly_title);
        ((TextView) callout.findViewById(R.id.callout_message))
                .setText(R.string.family_incidents_readonly_msg);

        tvEmpty = findViewById(R.id.tv_fam_incidents_empty);
        adapter = new SimpleAdapter<>(R.layout.item_incident, this::bind, null);
        Views.vertical(findViewById(R.id.list_fam_incidents), adapter);

        BottomNav.attach(this, R.id.nav_family_incidents);
    }

    private void bind(View row, Incident i, int position) {
        Views.text(row, R.id.tv_inc_type, i.type == null ? "" : i.type.label());
        Views.text(row, R.id.tv_inc_patient, i.patientName);
        Views.text(row, R.id.tv_inc_desc, i.description);
        Views.text(row, R.id.tv_inc_time, Dates.timeAgo(i.occurredAt));

        StatusPill.apply(row.findViewById(R.id.tv_inc_severity), i.severity);
        StatusPill.apply(row.findViewById(R.id.tv_inc_status), i.status);

        View bar = row.findViewById(R.id.bar_severity);
        int color = i.severity == Severity.CRITICAL ? R.color.severity_critical
                : i.severity == Severity.HIGH ? R.color.severity_high
                : i.severity == Severity.MEDIUM ? R.color.severity_medium
                : R.color.severity_low;
        bar.setBackgroundColor(getColor(color));
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(service::myPatients, (List<Patient> patients) -> {
            if (patients.isEmpty()) {
                snack(getString(R.string.family_no_patient));
                return;
            }
            long id = patients.get(0).patientId;
            callService(() -> service.incidents(id, 50), items -> {
                adapter.submit(items);
                tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }
}
