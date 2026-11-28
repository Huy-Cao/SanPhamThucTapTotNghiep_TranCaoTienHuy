package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.AssignmentSuggestion;
import com.example.appchamsocbenhnhan.domain.service.AssignmentRecommender;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class AssignmentSuggestionActivity extends BaseActivity {

    public static final String EXTRA_SHIFT_ID = "shift_id";

    private final AssignmentRecommender recommender = new AssignmentRecommender();
    private final SchedulingService scheduling = new SchedulingService();

    private SimpleAdapter<AssignmentSuggestion> adapter;
    private TextView tvEmpty;
    private long shiftId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assignment_suggestions);

        shiftId = getIntent().getLongExtra(EXTRA_SHIFT_ID, 0);
        tvEmpty = findViewById(R.id.tv_suggest_empty);

        adapter = new SimpleAdapter<>(R.layout.item_suggestion, this::bind, this::confirm);
        Views.vertical(findViewById(R.id.list_suggestions), adapter);
        load();
    }

    private void bind(View row, AssignmentSuggestion s, int position) {
        Views.text(row, R.id.tv_sug_name, s.caregiverName());
        Views.text(row, R.id.tv_sug_score, getString(R.string.suggest_score_fmt, s.score));
        Views.text(row, R.id.tv_sug_reasons,
                s.reasons == null ? "" : String.join(System.lineSeparator(), s.reasons));
    }

    private void confirm(AssignmentSuggestion s) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.assign_confirm_title)
                .setMessage(getString(R.string.assign_confirm_msg, s.caregiverName()))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            scheduling.assign(shiftId, s.caregiverId());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.assign_done, s.caregiverName()));
                            setResult(RESULT_OK);
                            finish();
                        }))
                .show();
    }

    private void load() {
        callService(() -> recommender.suggest(shiftId, 20), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
