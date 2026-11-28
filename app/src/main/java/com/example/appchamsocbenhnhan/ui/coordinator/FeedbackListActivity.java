package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.ShiftFeedback;
import com.example.appchamsocbenhnhan.domain.model.FeedbackStatus;
import com.example.appchamsocbenhnhan.domain.service.FeedbackService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class FeedbackListActivity extends BaseActivity {

    private final FeedbackService service = new FeedbackService();

    private SimpleAdapter<ShiftFeedback> adapter;
    private TextView tvEmpty;

    private FeedbackStatus statusFilter;
    private boolean attentionOnly = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_feedback_list);

        tvEmpty = findViewById(R.id.tv_feedback_empty);

        adapter = new SimpleAdapter<>(R.layout.item_feedback, this::bind, this::onItem);
        Views.vertical(findViewById(R.id.list_feedback), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_feedback_filter);
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            if (id == R.id.chip_fb_new) {
                attentionOnly = false;
                statusFilter = FeedbackStatus.NEW;
            } else if (id == R.id.chip_fb_all) {
                attentionOnly = false;
                statusFilter = null;
            } else {
                attentionOnly = true;
                statusFilter = null;
            }
            load();
        });
        load();
    }

    private void bind(View row, ShiftFeedback f, int position) {
        Views.text(row, R.id.tv_fb_rating,
                getString(R.string.feedback_rating_fmt, f.rating, f.patientName));
        Views.text(row, R.id.tv_fb_comment,
                f.comment == null ? "" : f.comment);
        Views.text(row, R.id.tv_fb_meta, getString(R.string.feedback_meta_fmt,
                Dates.fmtDate(f.shiftStart.toLocalDate()),
                f.caregiverName == null ? "" : f.caregiverName));

        ((TextView) row.findViewById(R.id.tv_fb_status))
                .setText(f.status == null ? "" : f.status.label());

        boolean handled = f.handledByName != null;
        Views.show(row, R.id.tv_fb_handling, handled);
        if (handled) {
            Views.text(row, R.id.tv_fb_handling, getString(R.string.feedback_handled_fmt,
                    f.status.label(), f.handledByName));
        }
    }

    private void onItem(ShiftFeedback f) {
        if (f.status == FeedbackStatus.RESOLVED) {
            return;
        }
        EditText input = new EditText(this);
        input.setHint(R.string.feedback_handle_hint);
        input.setMinLines(2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.feedback_handle_title)
                .setMessage(f.comment == null ? "" : f.comment)
                .setView(input)
                .setNeutralButton(R.string.action_cancel, null)
                .setNegativeButton(R.string.feedback_ack_action, (d, w) ->
                        handle(f, FeedbackStatus.ACKNOWLEDGED, input.getText().toString()))
                .setPositiveButton(R.string.feedback_resolve_action, (d, w) ->
                        handle(f, FeedbackStatus.RESOLVED, input.getText().toString()))
                .show();
    }

    private void handle(ShiftFeedback f, FeedbackStatus to, String note) {
        callService(() -> {
            service.handle(f.feedbackId, to, note);
            return true;
        }, ok -> {
            toast(getString(R.string.feedback_handled_toast));
            load();
        });
    }

    private void load() {
        callService(() -> attentionOnly
                        ? service.needingAttention(100)
                        : service.list(statusFilter, 100),
                list -> {
                    adapter.submit(list);
                    tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }
}
