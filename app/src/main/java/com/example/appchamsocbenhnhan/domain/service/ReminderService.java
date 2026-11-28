package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.ReminderDao;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.ReminderSeverity;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class ReminderService {

    private final ReminderDao dao = new ReminderDao();
    private final NotificationDao notifDao = new NotificationDao();

    public static class Summary {
        public int sent;
        public int skippedDuplicate;
        public int skippedDailyLimit;
        public int skippedQuietHours;

        public int totalSkipped() {
            return skippedDuplicate + skippedDailyLimit + skippedQuietHours;
        }

        @Override
        public String toString() {
            return "đã gửi " + sent + ", bỏ qua " + totalSkipped()
                    + " (trùng " + skippedDuplicate
                    + ", quá hạn mức " + skippedDailyLimit
                    + ", ngoài giờ " + skippedQuietHours + ")";
        }
    }

    public Summary run() {
        return run(LocalTime.now());
    }

    public Summary run(LocalTime now) {
        Session.requireCoordinator();

        List<ReminderDao.Candidate> all = Tx.read(c -> {
            List<ReminderDao.Candidate> list = new ArrayList<>();
            list.addAll(dao.unconfirmedShifts(c, Rules.REMIND_UNCONFIRMED_HOURS));
            list.addAll(dao.upcomingShifts(c, Rules.REMIND_UPCOMING_HOURS));
            list.addAll(dao.expiringCertificates(c, Rules.CERT_EXPIRY_WARNING_DAYS));
            list.addAll(dao.staleAssessments(c, Rules.ASSESSMENT_REVIEW_DAYS));
            return list;
        });

        Summary s = new Summary();
        boolean quiet = inQuietHours(now);

        for (ReminderDao.Candidate k : all) {
            ReminderSeverity sev = k.type.severity();

            if (!sev.bypassesLimits() && quiet) {
                s.skippedQuietHours++;
                continue;
            }
            try {
                boolean ok = sendOne(k, sev);
                if (ok) {
                    s.sent++;
                } else {
                    s.skippedDailyLimit++;
                }
            } catch (AppException e) {

                s.skippedDuplicate++;
            }
        }
        return s;
    }

    private boolean sendOne(ReminderDao.Candidate k, ReminderSeverity sev) {
        return Tx.write(c -> {
            if (dao.alreadySent(c, k.dedupeKey)) {
                throw new AppException(
                        com.example.appchamsocbenhnhan.core.error.ErrorCode.CONFLICT,
                        "Đã nhắc việc này rồi.");
            }
            if (!sev.bypassesLimits()
                    && dao.sentTodayTo(c, k.userId) >= Rules.MAX_REMINDERS_PER_DAY) {
                return false;
            }
            dao.insert(c, k.type, k.userId, k.dedupeKey, sev, k.refType, k.refId);
            notifDao.push(c, k.userId, k.title, k.message,
                    NotificationDao.T_REMINDER, k.refType, k.refId);
            return true;
        });
    }

    public static boolean inQuietHours(LocalTime now) {
        int h = now.getHour();
        return h >= Rules.QUIET_HOURS_FROM || h < Rules.QUIET_HOURS_TO;
    }
}
