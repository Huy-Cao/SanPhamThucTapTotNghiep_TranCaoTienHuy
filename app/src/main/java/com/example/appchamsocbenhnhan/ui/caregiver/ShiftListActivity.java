package com.example.appchamsocbenhnhan.ui.caregiver;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.tabs.TabLayout;

import com.example.appchamsocbenhnhan.ui.common.BottomNav;
import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.ui.common.BaseActivity;
import com.example.appchamsocbenhnhan.ui.common.ShiftAdapter;

import java.util.ArrayList;
import java.util.List;

public class ShiftListActivity extends BaseActivity {

    private final ShiftExecutionService service = new ShiftExecutionService();

    private ShiftAdapter adapter;
    private TextView tvEmpty;
    private int tab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shift_list);

        BottomNav.attach(this, R.id.nav_shifts);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvEmpty = findViewById(R.id.tv_list_empty);
        RecyclerView list = findViewById(R.id.list_shifts);
        adapter = new ShiftAdapter(s ->
                open(ShiftDetailActivity.class, ShiftDetailActivity.EXTRA_SHIFT_ID, s.shiftId));
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        TabLayout tabs = findViewById(R.id.tabs);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab t) {
                tab = t.getPosition();
                load();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab t) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab t) {
            }
        });
        load();
    }

    private void load() {
        List<ShiftStatus> statuses = new ArrayList<>();
        if (tab == 0) {
            statuses.add(ShiftStatus.ASSIGNED);
            statuses.add(ShiftStatus.ACCEPTED);
        } else if (tab == 1) {
            statuses.add(ShiftStatus.IN_PROGRESS);
        } else {
            statuses.add(ShiftStatus.COMPLETED);
            statuses.add(ShiftStatus.CANCELLED);
        }
        callService(
                () -> service.myShiftsByStatus(statuses, 100),
                (List<Shift> shifts) -> {
                    adapter.submit(shifts);
                    tvEmpty.setVisibility(shifts.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }
}
