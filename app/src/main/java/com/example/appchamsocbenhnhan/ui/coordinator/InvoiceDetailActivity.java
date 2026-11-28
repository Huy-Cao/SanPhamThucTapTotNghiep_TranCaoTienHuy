package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Money;
import com.example.appchamsocbenhnhan.data.model.Invoice;
import com.example.appchamsocbenhnhan.data.model.InvoiceLine;
import com.example.appchamsocbenhnhan.domain.model.InvoiceStatus;
import com.example.appchamsocbenhnhan.domain.model.PaymentMethod;
import com.example.appchamsocbenhnhan.domain.service.InvoiceService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class InvoiceDetailActivity extends BaseActivity {

    public static final String EXTRA_INVOICE_ID = "invoice_id";

    private final InvoiceService service = new InvoiceService();

    private SimpleAdapter<InvoiceLine> adapter;
    private TextView tvEmpty;
    private long invoiceId;
    private Invoice current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invoice_detail);

        invoiceId = getIntent().getLongExtra(EXTRA_INVOICE_ID, 0);
        tvEmpty = findViewById(R.id.tv_ivd_lines_empty);

        adapter = new SimpleAdapter<>(R.layout.item_invoice_line, this::bind, null);
        Views.vertical(findViewById(R.id.list_invoice_lines), adapter);

        findViewById(R.id.btn_inv_primary).setOnClickListener(v -> onPrimary());
        findViewById(R.id.btn_inv_cancel).setOnClickListener(v -> askCancel());
        load();
    }

    private void bind(View row, InvoiceLine l, int position) {
        Views.text(row, R.id.tv_ivl_desc, l.description);
        Views.text(row, R.id.tv_ivl_calc, getString(R.string.invoice_line_calc_fmt,
                Money.hours(l.hours), Money.money(l.unitPrice)));
        Views.text(row, R.id.tv_ivl_amount, getString(R.string.invoice_amount_fmt,
                Money.money(l.amount)));
    }

    private void onPrimary() {
        if (current == null) {
            return;
        }
        if (current.status == InvoiceStatus.DRAFT) {
            confirmIssue();
        } else if (current.status == InvoiceStatus.ISSUED) {
            askPayment();
        }
    }

    private void confirmIssue() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.invoice_issue_action)
                .setMessage(getString(R.string.invoice_issue_confirm,
                        current.invoiceCode, Money.money(current.totalAmount)))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.issue(invoiceId);
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.invoice_issued_toast));
                            load();
                        }))
                .show();
    }

    private void askPayment() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_l);
        box.setPadding(pad, pad, pad, 0);

        EditText amount = new EditText(this);
        amount.setHint(R.string.invoice_pay_amount_hint);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER);

        amount.setText(current.remaining().toBigInteger().toString());

        EditText note = new EditText(this);
        note.setHint(R.string.invoice_pay_note_hint);

        box.addView(amount);
        box.addView(note);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.invoice_pay_action)
                .setView(box)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> {
                    BigDecimal v;
                    try {
                        v = new BigDecimal(amount.getText().toString().trim());
                    } catch (RuntimeException e) {
                        snack(getString(R.string.invoice_err_amount));
                        return;
                    }
                    callService(() -> service.recordPayment(invoiceId, v,
                                    LocalDateTime.now(), PaymentMethod.CASH,
                                    note.getText().toString()),
                            id -> {
                                toast(getString(R.string.invoice_paid_toast));
                                load();
                            });
                })
                .show();
    }

    private void askCancel() {
        EditText input = new EditText(this);
        input.setHint(R.string.invoice_cancel_hint);
        input.setMinLines(2);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.invoice_cancel_action)
                .setView(input)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_confirm, (d, w) -> callService(
                        () -> {
                            service.cancel(invoiceId, input.getText().toString());
                            return true;
                        },
                        ok -> {
                            toast(getString(R.string.invoice_cancelled_toast));
                            load();
                        }))
                .show();
    }

    private void load() {
        callService(() -> service.byId(invoiceId), this::show);
    }

    private void show(Invoice v) {
        current = v;
        ((TextView) findViewById(R.id.tv_ivd_code)).setText(v.invoiceCode);
        ((TextView) findViewById(R.id.tv_ivd_patient)).setText(
                getString(R.string.invoice_patient_fmt, v.patientName,
                        Dates.fmtDate(v.periodStart), Dates.fmtDate(v.periodEnd)));
        ((TextView) findViewById(R.id.tv_ivd_amount)).setText(
                getString(R.string.invoice_amount_fmt, Money.money(v.totalAmount)));
        ((TextView) findViewById(R.id.tv_ivd_paid)).setText(
                getString(R.string.invoice_paid_fmt,
                        Money.money(v.paidAmount), Money.money(v.remaining())));

        View root = findViewById(android.R.id.content);
        boolean cancelled = v.status == InvoiceStatus.CANCELLED;
        Views.show(root, R.id.tv_ivd_cancel, cancelled);
        if (cancelled) {
            Views.text(root, R.id.tv_ivd_cancel,
                    getString(R.string.invoice_cancelled_fmt, v.cancelReason));
        }

        MaterialButton primary = findViewById(R.id.btn_inv_primary);
        if (v.status == InvoiceStatus.DRAFT) {
            primary.setVisibility(View.VISIBLE);
            primary.setText(R.string.invoice_issue_action);
        } else if (v.status == InvoiceStatus.ISSUED) {
            primary.setVisibility(View.VISIBLE);
            primary.setText(R.string.invoice_pay_action);
        } else {
            primary.setVisibility(View.GONE);
        }

        Views.show(root, R.id.btn_inv_cancel,
                v.status == InvoiceStatus.DRAFT || v.status == InvoiceStatus.ISSUED);

        adapter.submit(v.lines);
        tvEmpty.setVisibility(v.lines == null || v.lines.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
