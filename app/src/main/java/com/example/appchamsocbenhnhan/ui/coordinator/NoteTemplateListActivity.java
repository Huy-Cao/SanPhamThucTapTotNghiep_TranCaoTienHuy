package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.NoteTemplate;
import com.example.appchamsocbenhnhan.domain.service.NoteTemplateService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

public class NoteTemplateListActivity extends BaseActivity {

    private final NoteTemplateService service = new NoteTemplateService();

    private SimpleAdapter<NoteTemplate> adapter;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_templates);

        tvEmpty = findViewById(R.id.tv_template_empty);

        adapter = new SimpleAdapter<>(R.layout.item_note_template, this::bind, null);
        Views.vertical(findViewById(R.id.list_templates), adapter);

        findViewById(R.id.btn_template_add).setOnClickListener(v -> askAdd());
        load();
    }

    private void bind(View row, NoteTemplate t, int position) {
        Views.text(row, R.id.tv_tpl_title, t.title);
        Views.text(row, R.id.tv_tpl_body, t.body);
        ((TextView) row.findViewById(R.id.tv_tpl_scope)).setText(
                t.isGeneral() ? getString(R.string.template_scope_all) : t.serviceName);

        row.findViewById(R.id.btn_tpl_retire).setOnClickListener(v -> askRetire(t));
    }

    private void askAdd() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_l);
        box.setPadding(pad, pad, pad, 0);

        EditText title = new EditText(this);
        title.setHint(R.string.template_title_hint);
        EditText body = new EditText(this);
        body.setHint(R.string.template_body_hint);
        body.setMinLines(3);

        box.addView(title);
        box.addView(body);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.template_add_action)
                .setView(box)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> callService(
                        () -> service.create(null, title.getText().toString(),
                                body.getText().toString()),
                        id -> {
                            toast(getString(R.string.template_saved));
                            load();
                        }))
                .show();
    }

    private void askRetire(NoteTemplate t) {
        EditText input = new EditText(this);
        input.setHint(R.string.template_retire_hint);
        input.setMinLines(2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.template_retire_action)
                .setMessage(t.title)
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.retire(t.templateId, input.getText().toString());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.template_retired));
                            load();
                        }))
                .show();
    }

    private void load() {
        callService(() -> service.list(null), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
