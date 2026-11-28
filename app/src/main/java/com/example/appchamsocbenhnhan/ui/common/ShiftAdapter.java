package com.example.appchamsocbenhnhan.ui.common;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Shift;

import java.util.ArrayList;
import java.util.List;

public class ShiftAdapter extends RecyclerView.Adapter<ShiftAdapter.VH> {

    public interface OnClick {
        void onShift(Shift shift);
    }

    private final List<Shift> items = new ArrayList<>();
    private final OnClick onClick;

    public ShiftAdapter(OnClick onClick) {
        this.onClick = onClick;
    }

    public void submit(List<Shift> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_shift, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Shift s = items.get(position);

        h.start.setText(Dates.fmtTime(s.startAt));
        h.end.setText(Dates.fmtTime(s.endAt));
        h.patient.setText(s.patientName);
        h.service.setText(h.itemView.getContext().getString(
                R.string.shift_service_hours, s.serviceName, s.scheduledHours()));
        h.address.setText(s.patientAddress == null ? "" : s.patientAddress);

        StatusPill.apply(h.status, s.status);

        h.itemView.setOnClickListener(v -> {
            if (onClick != null) {
                onClick.onShift(s);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView start;
        final TextView end;
        final TextView patient;
        final TextView service;
        final TextView address;
        final TextView status;

        VH(@NonNull View v) {
            super(v);
            start = v.findViewById(R.id.tv_start_time);
            end = v.findViewById(R.id.tv_end_time);
            patient = v.findViewById(R.id.tv_patient_name);
            service = v.findViewById(R.id.tv_service);
            address = v.findViewById(R.id.tv_address);
            status = v.findViewById(R.id.tv_status);
        }
    }
}
