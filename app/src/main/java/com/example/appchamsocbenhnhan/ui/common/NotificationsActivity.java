package com.example.appchamsocbenhnhan.ui.common;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.model.Notification;

import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends BaseActivity {

    private final NotificationDao dao = new NotificationDao();
    private Adapter adapter;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_mark_all_read) {
                markAllRead();
                return true;
            }
            return false;
        });

        tvEmpty = findViewById(R.id.tv_notif_empty);
        RecyclerView list = findViewById(R.id.list_notifications);
        adapter = new Adapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        long uid = Session.userId();
        callService(() -> dao.forUser(uid, 100), items -> {
            adapter.submit(items);
            tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void markAllRead() {
        long uid = Session.userId();
        callService(() -> {
            dao.markAllRead(uid);
            return true;
        }, ok -> load());
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {

        private final List<Notification> items = new ArrayList<>();

        void submit(List<Notification> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_notification, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Notification n = items.get(position);
            h.title.setText(n.title);
            h.message.setText(n.message);
            h.time.setText(Dates.timeAgo(n.createdAt));
            h.dot.setVisibility(n.read ? View.INVISIBLE : View.VISIBLE);

            h.itemView.setOnClickListener(v -> {
                if (!n.read) {
                    long uid = Session.userId();
                    callService(() -> {
                        dao.markRead(n.notificationId, uid);
                        return true;
                    }, ok -> {
                        n.read = true;
                        notifyItemChanged(position);
                    });
                }
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final TextView title;
            final TextView message;
            final TextView time;
            final View dot;

            VH(@NonNull View v) {
                super(v);
                title = v.findViewById(R.id.tv_notif_title);
                message = v.findViewById(R.id.tv_notif_message);
                time = v.findViewById(R.id.tv_notif_time);
                dot = v.findViewById(R.id.dot_unread);
            }
        }
    }
}
