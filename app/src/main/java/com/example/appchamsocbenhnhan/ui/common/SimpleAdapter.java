package com.example.appchamsocbenhnhan.ui.common;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class SimpleAdapter<T> extends RecyclerView.Adapter<SimpleAdapter.VH> {

    public interface Binder<T> {
        void bind(View row, T item, int position);
    }

    public interface OnClick<T> {
        void onItem(T item);
    }

    private final int layoutRes;
    private final Binder<T> binder;
    private final OnClick<T> onClick;
    private final List<T> items = new ArrayList<>();

    public SimpleAdapter(int layoutRes, Binder<T> binder, OnClick<T> onClick) {
        this.layoutRes = layoutRes;
        this.binder = binder;
        this.onClick = onClick;
    }

    public void submit(List<T> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public List<T> items() {
        return items;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext())
                .inflate(layoutRes, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        T item = items.get(position);
        binder.bind(holder.itemView, item, position);
        holder.itemView.setOnClickListener(v -> {
            if (onClick != null) {
                onClick.onItem(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        VH(@NonNull View itemView) {
            super(itemView);
        }
    }
}
