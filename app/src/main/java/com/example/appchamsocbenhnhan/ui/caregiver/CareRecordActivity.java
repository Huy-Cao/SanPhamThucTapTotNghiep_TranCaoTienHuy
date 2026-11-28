package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import com.example.appchamsocbenhnhan.ui.platform.AndroidVitalDeviceAdapter;
import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.platform.VitalDevicePort;
import com.example.appchamsocbenhnhan.ui.platform.AndroidSpeechAdapter;
import com.example.appchamsocbenhnhan.domain.model.NoteSource;
import com.example.appchamsocbenhnhan.core.platform.SpeechPort;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.RoleRouter;

import java.math.BigDecimal;

public class CareRecordActivity extends BaseActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";

    private final ShiftExecutionService service = new ShiftExecutionService();

    private long shiftId;
    private ChipGroup conditionGroup;
    private TextInputEditText etSystolic;
    private TextInputEditText etDiastolic;
    private TextInputEditText etPulse;
    private TextInputEditText etTemp;
    private TextInputEditText etNote;
    private MaterialButton btnSubmit;

    private AndroidSpeechAdapter speech;

    private String voiceRaw;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_care_record);
        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        conditionGroup = findViewById(R.id.chip_group_condition);
        etSystolic = findViewById(R.id.et_systolic);
        etDiastolic = findViewById(R.id.et_diastolic);
        etPulse = findViewById(R.id.et_pulse);
        etTemp = findViewById(R.id.et_temperature);
        etNote = findViewById(R.id.et_record_note);

        findViewById(R.id.btn_pick_template).setOnClickListener(v -> pickTemplate());

        MaterialButton btnDevice = findViewById(R.id.btn_read_device);
        AndroidVitalDeviceAdapter device = new AndroidVitalDeviceAdapter(this);
        if (device.hasHardware()) {

            btnDevice.setOnClickListener(v -> withPermissions(
                    quyenBluetooth(), () -> readFromDevice(device, btnDevice)));
        } else {

            btnDevice.setVisibility(View.GONE);
        }

        speech = new AndroidSpeechAdapter(this);
        MaterialButton btnVoice = findViewById(R.id.btn_voice_note);
        if (speech.isAvailable()) {

            btnVoice.setOnClickListener(v -> withPermissions(
                    new String[]{android.Manifest.permission.RECORD_AUDIO},
                    () -> startListening(btnVoice)));
        } else {

            btnVoice.setVisibility(View.GONE);
        }

        btnSubmit = findViewById(R.id.btn_submit_record);

        btnSubmit.setOnClickListener(v -> confirmAndSubmit());
    }

    private String[] quyenBluetooth() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            return new String[]{android.Manifest.permission.BLUETOOTH_CONNECT};
        }

        return new String[0];
    }

    private void pickTemplate() {
        callService(() -> new com.example.appchamsocbenhnhan.domain.service
                        .NoteTemplateService().forShift(shiftId),
                list -> {
                    if (list.isEmpty()) {
                        snack(getString(R.string.template_none_for_shift));
                        return;
                    }
                    String[] titles = new String[list.size()];
                    for (int i = 0; i < list.size(); i++) {
                        titles[i] = list.get(i).title;
                    }
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.template_pick_title)
                            .setItems(titles, (d, which) -> {
                                android.widget.EditText et = findViewById(R.id.et_record_note);
                                String cur = et.getText() == null ? "" : et.getText().toString();
                                String body = list.get(which).body;
                                et.setText(cur.trim().isEmpty()
                                        ? body : cur + System.lineSeparator() + body);
                                et.setSelection(et.getText().length());
                            })
                            .setNegativeButton(R.string.action_cancel, null)
                            .show();
                });
    }

    private void confirmAndSubmit() {
        hideKeyboard();
        ConditionCode condition = selectedCondition();
        if (condition == null) {
            snack(getString(R.string.record_err_condition));
            return;
        }
        confirm(getString(R.string.record_confirm_title),
                getString(R.string.record_confirm_msg),
                getString(R.string.record_submit),
                () -> submit(condition));
    }

    private void submit(ConditionCode condition) {
        setBusy(btnSubmit, true);
        callService(() -> {

            String note = textOf(etNote);
            boolean fromVoice = voiceRaw != null && !voiceRaw.trim().isEmpty();
            service.completeShift(shiftId, condition,
                    intOf(etSystolic), intOf(etDiastolic), intOf(etPulse),
                    decimalOf(etTemp), note, null, null,
                    fromVoice ? NoteSource.VOICE : NoteSource.TYPED,
                    fromVoice ? voiceRaw : null);
            return true;
        }, ok -> {
            toast(getString(R.string.record_done_toast));
            RoleRouter.goHome(this);
            finish();
        }, () -> setBusy(btnSubmit, false));
    }

    private void startListening(MaterialButton btnVoice) {
        btnVoice.setEnabled(false);
        btnVoice.setText(getString(R.string.voice_listening));

        speech.listen(new SpeechPort.Listener() {
            @Override
            public void onResult(SpeechPort.Result result) {
                runOnUiThread(() -> {
                    resetVoiceButton(btnVoice);
                    if (!result.hasText()) {
                        snack(getString(R.string.voice_low_confidence));
                        return;
                    }
                    voiceRaw = result.rawText;

                    String current = textOf(etNote);
                    String merged = current == null || current.trim().isEmpty()
                            ? result.rawText
                            : current + System.lineSeparator() + result.rawText;
                    etNote.setText(merged);
                    etNote.setSelection(merged.length());

                    if (result.lowConfidence()) {
                        snack(getString(R.string.voice_low_confidence));
                    }

                    snack(getString(R.string.voice_review_msg));
                });
            }

            @Override
            public void onError(String reason) {
                runOnUiThread(() -> {
                    resetVoiceButton(btnVoice);
                    snack(reason);
                });
            }
        });
    }

    private void readFromDevice(VitalDevicePort device, MaterialButton btn) {
        btn.setEnabled(false);
        btn.setText(getString(R.string.device_reading));

        device.read(new VitalDevicePort.Listener() {
            @Override
            public void onReadings(java.util.List<VitalMeasurement> readings) {
                runOnUiThread(() -> {
                    resetDeviceButton(btn);
                    if (readings.isEmpty()) {
                        return;
                    }
                    if (readings.size() == 1) {
                        fillFrom(readings.get(0));
                        return;
                    }
                    String[] items = new String[readings.size()];
                    for (int i = 0; i < readings.size(); i++) {
                        VitalMeasurement m = readings.get(i);
                        items[i] = m.describe()
                                + (m.measuredAt == null ? "" : "  ·  "
                                    + Dates.fmtDateTime(m.measuredAt));
                    }
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(
                            CareRecordActivity.this)
                            .setTitle(getString(R.string.device_pick_title))
                            .setMessage(getString(R.string.device_pick_msg))
                            .setItems(items, (d, which) -> fillFrom(readings.get(which)))
                            .setNegativeButton(android.R.string.cancel, null)
                            .show();
                });
            }

            @Override
            public void onError(String reason) {
                runOnUiThread(() -> {
                    resetDeviceButton(btn);
                    snack(reason);
                });
            }
        });
    }

    private void fillFrom(VitalMeasurement m) {
        if (m.systolic != null) {
            etSystolic.setText(String.valueOf(m.systolic));
        }
        if (m.diastolic != null) {
            etDiastolic.setText(String.valueOf(m.diastolic));
        }
        if (m.pulse != null) {
            etPulse.setText(String.valueOf(m.pulse));
        }
    }

    private void resetDeviceButton(MaterialButton b) {
        b.setEnabled(true);
        b.setText(getString(R.string.device_read_action));
    }

    private void resetVoiceButton(MaterialButton b) {
        b.setEnabled(true);
        b.setText(getString(R.string.voice_note_action));
    }

    @Override
    protected void onDestroy() {
        if (speech != null) {
            speech.release();
        }
        super.onDestroy();
    }

    private ConditionCode selectedCondition() {
        int id = conditionGroup.getCheckedChipId();
        if (id == View.NO_ID) {
            return null;
        }
        if (id == R.id.chip_condition_stable) {
            return ConditionCode.STABLE;
        }
        if (id == R.id.chip_condition_improved) {
            return ConditionCode.IMPROVED;
        }
        if (id == R.id.chip_condition_worse) {
            return ConditionCode.WORSE;
        }
        return ConditionCode.CRITICAL;
    }

    private Integer intOf(TextInputEditText et) {
        String s = textOf(et);
        if (TextUtils.isEmpty(s)) {
            return null;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private BigDecimal decimalOf(TextInputEditText et) {
        String s = textOf(et);
        if (TextUtils.isEmpty(s)) {
            return null;
        }
        try {
            return new BigDecimal(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String textOf(TextInputEditText et) {
        return et.getText() == null ? null : et.getText().toString();
    }
}
