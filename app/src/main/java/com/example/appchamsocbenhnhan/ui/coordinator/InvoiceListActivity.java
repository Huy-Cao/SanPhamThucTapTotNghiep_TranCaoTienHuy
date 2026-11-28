package com.example.appchamsocbenhnhan.ui.coordinator;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.chip.ChipGroup;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Money;
import com.example.appchamsocbenhnhan.data.model.Invoice;
import com.example.appchamsocbenhnhan.domain.model.InvoiceStatus;
import com.example.appchamsocbenhnhan.domain.service.InvoiceService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.SimpleAdapter;
import com.example.appchamsocbenhnhan.ui.common.Views;

import java.math.BigDecimal;

public class InvoiceListActivity extends BaseActivity {

    private final InvoiceService service = new InvoiceService();

    private SimpleAdapter<Invoice> adapter;
    private TextView tvEmpty;
    private InvoiceStatus filter = InvoiceStatus.ISSUED;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invoice_list);

        tvEmpty = findViewById(R.id.tv_invoice_empty);

        adapter = new SimpleAdapter<>(R.layout.item_invoice, this::bind,
                v -> open(InvoiceDetailActivity.class,
                        InvoiceDetailActivity.EXTRA_INVOICE_ID, v.invoiceId));
        Views.vertical(findViewById(R.id.list_invoices), adapter);

        ChipGroup chips = findViewById(R.id.chip_group_invoice_filter);
        chips.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            int id = ids.get(0);
            if (id == R.id.chip_inv_draft) {
                filter = InvoiceStatus.DRAFT;
            } else if (id == R.id.chip_inv_all) {
                filter = null;
            } else {
                filter = InvoiceStatus.ISSUED;
            }
            load();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void bind(View row, Invoice v, int position) {

        Views.text(row, R.id.tv_inv_name, v.patientName);
        Views.text(row, R.id.tv_inv_period, getString(R.string.invoice_period_fmt,
                Dates.fmtDate(v.periodStart), Dates.fmtDate(v.periodEnd)));
        Views.text(row, R.id.tv_inv_amount, getString(R.string.invoice_amount_fmt,
                Money.money(v.totalAmount)));

        ((TextView) row.findViewById(R.id.tv_inv_status))
                .setText(v.status == null ? "" : v.status.label());

        boolean owing = v.status == InvoiceStatus.ISSUED
                && v.remaining().compareTo(BigDecimal.ZERO) > 0;
        Views.show(row, R.id.tv_inv_remaining, owing);
        if (owing) {
            Views.text(row, R.id.tv_inv_remaining,
                    getString(R.string.invoice_remaining_fmt, Money.money(v.remaining())));
        }
    }

    private void load() {
        callService(() -> service.list(filter, 100), list -> {
            adapter.submit(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
