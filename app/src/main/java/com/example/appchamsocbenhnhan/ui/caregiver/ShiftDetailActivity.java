package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.ui.platform.AndroidLocationAdapter;
import com.example.appchamsocbenhnhan.data.model.GeoPoint;
import com.example.appchamsocbenhnhan.core.platform.LocationPort;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.StatusPill;

import java.util.List;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

public class ShiftDetailActivity extends BaseActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";

    private final ShiftExecutionService service = new ShiftExecutionService();

    private long shiftId;
    private Shift shift;

    private TextView tvStatus;
    private TextView tvTime;
    private TextView tvDay;
    private TextView tvPatient;
    private TextView tvAddress;
    private TextView tvService;
    private MaterialButton btnPrimary;
    private MaterialButton btnSecondary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shift_detail);

        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_report_incident && shift != null) {
                IncidentReportActivity.start(this, shift.patientId, shift.shiftId);
                return true;
            }
            return false;
        });

        tvStatus = findViewById(R.id.tv_detail_status);
        tvTime = findViewById(R.id.tv_detail_date);
        tvDay = findViewById(R.id.tv_detail_day);
        tvPatient = findViewById(R.id.tv_patient_name);
        tvAddress = findViewById(R.id.tv_patient_address);
        tvService = findViewById(R.id.tv_service_name);
        btnPrimary = findViewById(R.id.btn_accept);
        btnSecondary = findViewById(R.id.btn_reject);

        View handover = findViewById(R.id.btn_view_handover);
        if (handover != null) {
            handover.setOnClickListener(v ->
                    open(HandoverActivity.class, HandoverActivity.EXTRA_SHIFT_ID, shiftId));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        callService(() -> service.myShiftDetail(shiftId), s -> {
            shift = s;
            bind(s);
        });
    }

    private void bind(Shift s) {
        StatusPill.apply(tvStatus, s.status);
        hienNguoiLienHe(s);
        tvTime.setText(Dates.fmtRange(s.startAt, s.endAt));
        tvDay.setText(getString(R.string.shift_day_hours,
                Dates.friendlyDay(s.startAt.toLocalDate()), s.scheduledHours()));
        tvPatient.setText(s.patientName);
        tvAddress.setText(s.patientAddress);
        tvService.setText(s.serviceName);
        hienGhiChuDieuPhoi(s);
        hienCongViec();
        bindActions(s);
    }

    private void hienCongViec() {
        android.view.ViewGroup vung = findViewById(R.id.container_task_preview);
        if (vung == null) {
            return;
        }
        callService(() -> service.tasksOf(shiftId), (List<TaskRecord> ds) -> {
            vung.removeAllViews();
            for (TaskRecord t : ds) {
                View dong = getLayoutInflater().inflate(
                        R.layout.part_task_preview_row, vung, false);
                ((TextView) dong.findViewById(R.id.tv_prev_task)).setText(t.taskName);
                dong.findViewById(R.id.tv_prev_mandatory)
                        .setVisibility(t.mandatory ? View.VISIBLE : View.GONE);
                vung.addView(dong);
            }
        });
    }

    private void hienGhiChuDieuPhoi(Shift s) {
        View card = findViewById(R.id.card_coordinator_note);
        boolean co = s.note != null && !s.note.trim().isEmpty();
        card.setVisibility(co ? View.VISIBLE : View.GONE);
        if (co) {
            ((TextView) findViewById(R.id.tv_coordinator_note)).setText(s.note.trim());
        }
    }

    private void hienNguoiLienHe(Shift s) {
        TextView tv = findViewById(R.id.tv_contact);
        View btn = findViewById(R.id.btn_call);
        if (tv == null || btn == null) {
            return;
        }
        if (s.contactPhone == null || s.contactPhone.trim().isEmpty()) {
            tv.setText(R.string.shift_contact_none);
            btn.setVisibility(View.GONE);
            return;
        }
        String quanHe = s.contactRelationship == null ? null
                : com.example.appchamsocbenhnhan.domain.model.Relationship
                        .from(s.contactRelationship) == null ? null
                : com.example.appchamsocbenhnhan.domain.model.Relationship
                        .from(s.contactRelationship).label();
        tv.setText((s.contactName == null ? "" : s.contactName)
                + (quanHe == null ? "" : " (" + quanHe + ")")
                + " · " + s.contactPhone);
        btn.setVisibility(View.VISIBLE);
        btn.setOnClickListener(v -> startActivity(new android.content.Intent(
                android.content.Intent.ACTION_DIAL,
                android.net.Uri.parse("tel:" + s.contactPhone.trim()))));
    }

    private void bindActions(Shift s) {
        btnPrimary.setVisibility(View.VISIBLE);
        btnSecondary.setVisibility(View.GONE);

        if (s.status == ShiftStatus.ASSIGNED) {
            btnPrimary.setText(R.string.shift_accept);
            btnPrimary.setIconResource(R.drawable.ic_check);
            btnPrimary.setOnClickListener(v -> accept());

            btnSecondary.setVisibility(View.VISIBLE);
            btnSecondary.setText(R.string.shift_reject);
            btnSecondary.setOnClickListener(v -> showRejectSheet());

        } else if (s.status == ShiftStatus.ACCEPTED) {
            btnPrimary.setText(R.string.shift_check_in);
            btnPrimary.setIconResource(R.drawable.ic_play);
            btnPrimary.setOnClickListener(v -> checkIn());

            TextView hint = findViewById(R.id.tv_shift_checkin_hint);
            if (hint != null && s.checkInWindowHint != null) {
                hint.setVisibility(View.VISIBLE);
                hint.setText(s.checkInWindowHint);
            }
            btnPrimary.setEnabled(s.canCheckInNow);

        } else if (s.status == ShiftStatus.IN_PROGRESS) {
            btnPrimary.setText(R.string.checklist_title);
            btnPrimary.setIconResource(R.drawable.ic_checklist);
            btnPrimary.setOnClickListener(v ->
                    open(ShiftChecklistActivity.class,
                            ShiftChecklistActivity.EXTRA_SHIFT_ID, shiftId));

        } else {

            btnPrimary.setVisibility(View.GONE);
        }
    }

    private void accept() {
        setBusy(btnPrimary, true);
        callService(() -> {
            service.acceptShift(shiftId);
            return true;
        }, ok -> {
            toast(getString(R.string.shift_accepted_toast));
            load();
        }, () -> setBusy(btnPrimary, false));
    }

    private void checkIn() {

        withPermissions(new String[]{
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
        }, this::checkInSauKhiXinQuyen);
    }

    private void checkInSauKhiXinQuyen() {
        LocationPort location = new AndroidLocationAdapter(this);
        GeoPoint at = location.current();

        if (at == null && !location.hasPermission()) {

            snack(getString(R.string.location_no_permission));
        }
        doCheckIn(at, null);
    }

    private void doCheckIn(GeoPoint at, String locationNote) {
        setBusy(btnPrimary, true);
        callService(() -> {
            service.checkIn(shiftId, at, locationNote);
            return true;
        }, ok -> {
            open(ShiftChecklistActivity.class,
                    ShiftChecklistActivity.EXTRA_SHIFT_ID, shiftId);
        }, () -> setBusy(btnPrimary, false), e -> {

            if (locationNote == null && at != null
                    && e.code() == ErrorCode.VALIDATION
                    && e.getMessage() != null && e.getMessage().contains("Vị trí")) {
                askLocationReason(at);
                return true;
            }
            return false;
        });
    }

    private void askLocationReason(GeoPoint at) {
        TextInputEditText input = new TextInputEditText(this);
        input.setHint(getString(R.string.location_reason_hint));
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.location_reason_hint))
                .setMessage(getString(R.string.location_needs_reason))
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String reason = input.getText() == null
                            ? "" : input.getText().toString().trim();
                    if (reason.isEmpty()) {
                        snack(getString(R.string.location_needs_reason));
                        return;
                    }
                    doCheckIn(at, reason);
                })
                .show();
    }

    private void showRejectSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.sheet_reject_shift, null);
        sheet.setContentView(v);

        ChipGroup group = v.findViewById(R.id.chip_group_reason);
        TextInputEditText etNote = v.findViewById(R.id.et_reject_note);

        v.findViewById(R.id.btn_reject_cancel).setOnClickListener(x -> sheet.dismiss());
        v.findViewById(R.id.btn_reject_confirm).setOnClickListener(x -> {
            int checked = group.getCheckedChipId();
            if (checked == View.NO_ID) {
                snack(getString(R.string.reject_err_reason));
                return;
            }
            Chip chip = v.findViewById(checked);
            String note = etNote.getText() == null ? "" : etNote.getText().toString().trim();
            String reason = chip.getText().toString();
            if (!note.isEmpty()) {
                reason = reason + " — " + note;
            }
            final String finalReason = reason;

            sheet.dismiss();
            callService(() -> {
                service.rejectShift(shiftId, finalReason);
                return true;
            }, ok -> {
                toast(getString(R.string.shift_rejected_toast));
                finish();
            });
        });
        sheet.show();
    }
}
