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
import com.example.appchamsocbenhnhan.ui.common.StatusPill;

import java.util.List;

public class FamilyHomeActivity extends BaseActivity {

    private final FamilyService service = new FamilyService();

    private long patientId;

    private boolean coCaKeTiep;

    private boolean coBaoCao;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_family_patient);

        findViewById(R.id.card_next_shift).setOnClickListener(v -> {

            if (patientId > 0 && coCaKeTiep) {
                open(FamilyCaregiverActivity.class,
                        FamilyCaregiverActivity.EXTRA_PATIENT_ID, patientId);
            }
        });
        findViewById(R.id.card_recent_report).setOnClickListener(v -> {
            if (coBaoCao) {
                open(FamilyScheduleActivity.class);
            }
        });
        findViewById(R.id.btn_contact_coordinator).setOnClickListener(v ->
                snack(getString(R.string.family_contact_hint)));

        BottomNav.attach(this, R.id.nav_family_home);
    }

    @Override
    protected void onResume() {
        super.onResume();
        callService(service::myPatients, this::bind);
    }

    private void bind(List<Patient> patients) {
        if (patients.isEmpty()) {
            snack(getString(R.string.family_no_patient));
            return;
        }
        Patient p = patients.get(0);
        patientId = p.patientId;
        ((TextView) findViewById(R.id.tv_fam_patient_name)).setText(p.fullName);
        ((TextView) findViewById(R.id.tv_fam_patient_meta)).setText(
                getString(R.string.family_patient_meta, p.age()));

        loadLiveStatus();
        napCaKeTiep();
        napBaoCaoGanNhat();
    }

    private void loadLiveStatus() {
        callService(() -> service.liveStatus(patientId), s -> {
            View card = findViewById(R.id.card_live_shift);
            if (card == null || s == null) {
                return;
            }
            TextView main = findViewById(R.id.tv_live_main);
            TextView progress = findViewById(R.id.tv_live_progress);

            if (s.hasActiveShift) {
                card.setVisibility(View.VISIBLE);
                main.setText(getString(R.string.live_in_progress_fmt,
                        s.caregiverName,
                        s.hasArrived() ? Dates.fmtTime(s.checkInAt)
                                : Dates.fmtTime(s.scheduledStart)));
                progress.setVisibility(View.VISIBLE);
                progress.setText(getString(R.string.live_progress_fmt,
                        s.doneTasks, s.totalTasks, s.progressPercent()));
            } else if (s.nextShiftStart != null) {
                card.setVisibility(View.VISIBLE);
                main.setText(getString(R.string.live_next_fmt,
                        Dates.fmtDateTime(s.nextShiftStart)));
                progress.setVisibility(View.GONE);
            } else {
                card.setVisibility(View.VISIBLE);
                main.setText(R.string.live_none);
                progress.setVisibility(View.GONE);
            }
        });
    }

    private void napCaKeTiep() {
        callService(() -> service.upcomingShifts(patientId, 1), (List<Shift> ds) -> {
            TextView gio = findViewById(R.id.tv_fam_next_time);
            TextView dichVu = findViewById(R.id.tv_fam_next_service);
            TextView nguoi = findViewById(R.id.tv_fam_caregiver);

            if (ds.isEmpty()) {
                coCaKeTiep = false;
                gio.setText(R.string.family_no_upcoming);
                dichVu.setText(R.string.family_no_upcoming_hint);
                nguoi.setText(R.string.family_caregiver_pending);
                return;
            }
            Shift s = ds.get(0);
            coCaKeTiep = true;
            gio.setText(getString(R.string.two_parts,
                    Dates.friendlyDay(s.startAt.toLocalDate()),
                    Dates.fmtRange(s.startAt, s.endAt)));
            dichVu.setText(getString(R.string.family_service_hours,
                    s.serviceName == null ? "" : s.serviceName,
                    Dates.humanDuration(Math.round(s.scheduledHours() * 60))));
            nguoi.setText(s.caregiverName == null || s.caregiverName.isEmpty()
                    ? getString(R.string.family_caregiver_pending) : s.caregiverName);
        });
    }

    private void napBaoCaoGanNhat() {
        callService(() -> service.finishedShifts(patientId, 1), (List<Shift> ds) -> {
            TextView ngay = findViewById(R.id.tv_fam_report_date);
            TextView ghiChu = findViewById(R.id.tv_fam_report_note);
            TextView tinhTrang = findViewById(R.id.tv_fam_condition);

            if (ds.isEmpty()) {
                coBaoCao = false;
                ngay.setVisibility(View.GONE);
                tinhTrang.setVisibility(View.GONE);
                ghiChu.setText(R.string.family_no_recent_report);
                return;
            }
            Shift s = ds.get(0);
            ngay.setVisibility(View.VISIBLE);
            ngay.setText(getString(R.string.two_parts,
                    Dates.friendlyDay(s.startAt.toLocalDate()),
                    Dates.fmtRange(s.startAt, s.endAt)));

            callService(() -> service.shiftReport(s.shiftId), r -> {
                if (r == null || r.record == null) {
                    coBaoCao = false;
                    tinhTrang.setVisibility(View.GONE);
                    ghiChu.setText(R.string.family_no_report);
                    return;
                }
                coBaoCao = true;
                StatusPill.apply(tinhTrang, r.record.condition);
                ghiChu.setText(r.record.note == null || r.record.note.isEmpty()
                        ? getString(R.string.family_no_note) : r.record.note);
            });
        });
    }
}
