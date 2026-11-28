package com.example.appchamsocbenhnhan.core.offline;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class OfflineQueue {

    public static final int MAX_QUEUE = 200;

    public static final int MAX_ATTEMPTS = 5;

    private final ActionStore store;

    public OfflineQueue(ActionStore store) {
        this.store = store;
    }

    public static final class SyncResult {
        public int sent;
        public int failed;
        public int dead;
        public int skipped;

        public String describe() {
            StringBuilder sb = new StringBuilder();
            sb.append("Đã gửi ").append(sent).append(" thao tác");
            if (failed > 0) {
                sb.append(", ").append(failed).append(" chưa gửi được, sẽ thử lại");
            }
            if (dead > 0) {
                sb.append(", ").append(dead)
                  .append(" không gửi được nữa — hãy báo điều phối viên");
            }
            if (sent == 0 && failed == 0 && dead == 0) {
                return "Không có thao tác nào đang chờ gửi.";
            }
            return sb.append('.').toString();
        }
    }

    public interface Sender {

        void send(PendingAction action) throws AppException;
    }

    public void enqueue(PendingAction a) {
        if (a == null || a.actionId == null || a.actionId.trim().isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION,
                    "Thiếu mã thao tác. Không có mã thì không chặn được việc gửi trùng.");
        }
        if (!allowedOffline(a.type)) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Thao tác này không làm được khi mất mạng. Hãy chờ có mạng rồi thử lại.");
        }
        if (a.reason == null || a.reason.trim().isEmpty()) {
            throw new AppException(ErrorCode.VALIDATION,
                    "Thao tác ngoại tuyến bắt buộc nêu lý do, để khi đối chiếu về sau "
                  + "bản ghi không có khoảng trống nào không giải thích được.");
        }
        if (a.deviceAt == null) {
            a.deviceAt = LocalDateTime.now();
        }

        List<PendingAction> all = store.readAll();

        for (PendingAction old : all) {
            if (a.actionId.equals(old.actionId)) {
                return;
            }
        }
        if (all.size() >= MAX_QUEUE) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Hàng đợi đã đầy (" + MAX_QUEUE + " thao tác chờ gửi). "
                  + "Hãy tìm chỗ có sóng để gửi bớt, hoặc báo điều phối viên.");
        }
        all.add(a);
        store.writeAll(all);
    }

    public SyncResult sync(Sender sender) {
        SyncResult r = new SyncResult();
        List<PendingAction> all = store.readAll();
        if (all.isEmpty()) {
            return r;
        }

        List<PendingAction> remaining = new ArrayList<>();
        boolean stopped = false;

        for (PendingAction a : all) {
            if (a.dead) {
                r.dead++;
                remaining.add(a);
                continue;
            }
            if (stopped) {
                r.skipped++;
                remaining.add(a);
                continue;
            }
            try {
                sender.send(a);
                r.sent++;
            } catch (AppException e) {
                a.attempts++;
                a.lastError = e.getMessage();
                if (isPermanent(e) || a.attempts >= MAX_ATTEMPTS) {
                    a.dead = true;
                    r.dead++;
                } else {
                    r.failed++;
                    stopped = true;
                }
                remaining.add(a);
            } catch (RuntimeException e) {
                a.attempts++;
                a.lastError = "Lỗi ngoài dự kiến khi gửi.";
                if (a.attempts >= MAX_ATTEMPTS) {
                    a.dead = true;
                    r.dead++;
                } else {
                    r.failed++;
                    stopped = true;
                }
                remaining.add(a);
            }
        }

        store.writeAll(remaining);
        return r;
    }

    public static boolean isPermanent(AppException e) {
        if (e == null || e.code() == null) {
            return false;
        }
        switch (e.code()) {
            case CONNECTION:

                return false;
            case UNEXPECTED:

                return false;
            case VALIDATION:
            case BUSINESS_RULE:
            case PERMISSION:
            case CONFLICT:

                return true;
            case AUTH:

                return false;
            default:
                return false;
        }
    }

    public List<PendingAction> pending() {
        return store.readAll();
    }

    public int pendingCount() {
        int n = 0;
        for (PendingAction a : store.readAll()) {
            if (!a.dead) {
                n++;
            }
        }
        return n;
    }

    public int deadCount() {
        int n = 0;
        for (PendingAction a : store.readAll()) {
            if (a.dead) {
                n++;
            }
        }
        return n;
    }

    public int discardDead() {
        List<PendingAction> all = store.readAll();
        List<PendingAction> keep = new ArrayList<>();
        int n = 0;
        for (PendingAction a : all) {
            if (a.dead) {
                n++;
            } else {
                keep.add(a);
            }
        }
        if (n > 0) {
            store.writeAll(keep);
        }
        return n;
    }

    public void clear() {
        store.clear();
    }

    public static boolean allowedOffline(String type) {
        if (type == null) {
            return false;
        }
        return ALLOWED.contains(type.trim().toUpperCase(java.util.Locale.ROOT));
    }

    private static final Set<String> ALLOWED = new HashSet<>(java.util.Arrays.asList(
            "CHECK_IN", "CHECK_OUT", "TASK_DONE", "VITAL_RECORD",
            "CARE_NOTE", "MEDICATION_RECORD", "INCIDENT_REPORT"));
}
