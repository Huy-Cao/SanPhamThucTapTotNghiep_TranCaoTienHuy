package com.example.appchamsocbenhnhan.ui.family;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.util.List;

public class FamilyScheduleActivity extends BaseActivity {

    private final FamilyService service = new FamilyService();
    private SimpleAdapter<Shift> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_family_schedule);

        View callout = findViewById(R.id.callout_readonly);
        ((TextView) callout.findViewById(R.id.callout_title))
                .setText(R.string.family_readonly_title);
        ((TextView) callout.findViewById(R.id.callout_message))
                .setText(R.string.family_view_only);

        adapter = new SimpleAdapter<>(R.layout.part_schedule_row, this::bind,
                s -> open(FamilyReportActivity.class,
                        FamilyReportActivity.EXTRA_SHIFT_ID, s.shiftId));
        Views.vertical(findViewById(R.id.list_fam_shifts), adapter);

        BottomNav.attach(this, R.id.nav_family_reports);
    }

    private void bind(View row, Shift s, int position) {
        Views.text(row, R.id.tv_row_start, Dates.fmtTime(s.startAt));
        Views.text(row, R.id.tv_row_end, Dates.fmtTime(s.endAt));
        Views.text(row, R.id.tv_row_patient, Dates.friendlyDay(s.startAt.toLocalDate()));
        Views.text(row, R.id.tv_row_service, s.serviceName);
        Views.text(row, R.id.tv_row_caregiver,
                s.caregiverName == null ? getString(R.string.family_cg_pending)
                        : s.caregiverName);
        StatusPill.apply(row.findViewById(R.id.tv_row_status), s.status);
        Views.show(row, R.id.btn_row_assign, false);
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
            callService(() -> service.recentShifts(id, 50), items -> {
                adapter.submit(items);
                Views.show(findViewById(android.R.id.content),
                        R.id.tv_fam_shifts_empty, items.isEmpty());
            });
        });
    }
}
