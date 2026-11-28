package com.example.appchamsocbenhnhan.ui.common;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appchamsocbenhnhan.R;

public final class Views {

    private Views() {
    }

    public static void text(View root, int id, String value) {
        TextView tv = root.findViewById(id);
        if (tv != null) {
            tv.setText(value == null ? "" : value);
        }
    }

    public static void text(View root, int id, int stringRes) {
        TextView tv = root.findViewById(id);
        if (tv != null) {
            tv.setText(stringRes);
        }
    }

    public static void field(View root, int includeId, int labelRes, String value) {
        View row = root.findViewById(includeId);
        if (row == null) {
            return;
        }
        boolean co = value != null && !value.trim().isEmpty();
        row.setVisibility(co ? View.VISIBLE : View.GONE);
        if (co) {
            text(row, R.id.tv_field_label, labelRes);
            text(row, R.id.tv_field_value, value);
        }
    }

    public static void donDuongKe(View root, int trongThe) {
        View mot = root.findViewById(trongThe);
        if (mot == null || !(mot.getParent() instanceof ViewGroup)) {
            return;
        }
        ViewGroup the = (ViewGroup) mot.getParent();
        int n = the.getChildCount();

        for (int i = 0; i < n; i++) {
            View v = the.getChildAt(i);
            if (v.getClass() != View.class) {
                continue;
            }
            the.getChildAt(i).setVisibility(
                    coDongHien(the, 0, i) && coDongHien(the, i + 1, n)
                            ? View.VISIBLE : View.GONE);
        }
    }

    private static boolean coDongHien(ViewGroup the, int tu, int den) {
        for (int i = tu; i < den; i++) {
            View v = the.getChildAt(i);
            if (v.getClass() != View.class && v.getVisibility() == View.VISIBLE) {
                return true;
            }
        }
        return false;
    }

    public static void show(View root, int id, boolean visible) {
        View v = root.findViewById(id);
        if (v != null) {
            v.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    public static void vertical(RecyclerView list, RecyclerView.Adapter<?> adapter) {
        list.setLayoutManager(new LinearLayoutManager(list.getContext()));
        list.setAdapter(adapter);
        list.setNestedScrollingEnabled(false);
    }
}
