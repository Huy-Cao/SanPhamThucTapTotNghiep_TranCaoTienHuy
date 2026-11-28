package com.example.appchamsocbenhnhan.ui.family;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.ShiftFeedback;
import com.example.appchamsocbenhnhan.domain.service.FeedbackService;
import com.example.appchamsocbenhnhan.ui.common.FormActivity;

import java.util.ArrayList;
import java.util.List;

public class FeedbackFormActivity extends FormActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";
    public static final String EXTRA_SHIFT_LABEL = "shift_label";

    private final FeedbackService service = new FeedbackService();

    private long shiftId;
    private ShiftFeedback existing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_feedback_form);

        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);

        String label = getIntent().getStringExtra(EXTRA_SHIFT_LABEL);
        if (label != null) {
            ((TextView) findViewById(R.id.tv_fbf_shift)).setText(label);
        }

        List<Option> stars = new ArrayList<>();
        for (int i = 5; i >= 1; i--) {
            stars.add(new Option(i, getString(R.string.feedback_star_fmt, i)));
        }
        bindDropdown(R.id.dd_fb_rating, stars);

        findViewById(R.id.btn_fb_submit).setOnClickListener(v -> submit());
        loadExisting();
    }

    private void loadExisting() {
        callService(() -> service.myFeedbackFor(shiftId), f -> {
            existing = f;
            if (f == null) {
                return;
            }
            presetChoice(R.id.dd_fb_rating, f.rating);
            setText(R.id.et_fb_comment, f.comment);

            if (!f.editable) {
                findViewById(R.id.dd_fb_rating).setEnabled(false);
                findViewById(R.id.et_fb_comment).setEnabled(false);
                findViewById(R.id.btn_fb_submit).setVisibility(android.view.View.GONE);
                android.widget.TextView lyDo = findViewById(R.id.tv_fb_locked);
                if (lyDo != null) {
                    lyDo.setVisibility(android.view.View.VISIBLE);
                    lyDo.setText(f.notEditableReason);
                }
            }
        });
    }

    private void submit() {
        setError(R.id.til_fb_rating, null);

        Long rating = chosenOf(R.id.dd_fb_rating);
        if (rating == null) {
            setError(R.id.til_fb_rating, getString(R.string.feedback_err_rating));
            return;
        }
        String comment = textOf(R.id.et_fb_comment);
        int stars = rating.intValue();

        View nut = findViewById(R.id.btn_fb_submit);
        setBusy(nut, true);

        if (existing == null) {
            callService(() -> service.submit(shiftId, stars, comment), id -> {
                toast(getString(R.string.feedback_submitted));
                setResult(RESULT_OK);
                finish();
            }, () -> setBusy(nut, false));
        } else {
            callService(() -> {
                service.update(existing.feedbackId, stars, comment);
                return true;
            }, ok -> {
                toast(getString(R.string.feedback_updated));
                setResult(RESULT_OK);
                finish();
            }, () -> setBusy(nut, false));
        }
    }
}
