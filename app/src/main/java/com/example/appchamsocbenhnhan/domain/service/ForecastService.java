package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AnalyticsDao;
import com.example.appchamsocbenhnhan.data.model.StaffingForecast;
import com.example.appchamsocbenhnhan.domain.Rules;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public class ForecastService {

    private final AnalyticsDao dao = new AnalyticsDao();

    public List<StaffingForecast> forecast(int weeks) {
        Session.requireCoordinator();
        if (weeks < 1 || weeks > 12) {
            throw Validate.error("Chỉ dự báo được từ 1 đến 12 tuần. "
                    + "Xa hơn thì lịch còn quá ít ca nên con số không nói lên điều gì.");
        }

        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        LocalDate to = from.plusWeeks(weeks - 1L);

        return Tx.read(c -> {
            List<StaffingForecast> rows = dao.weeklyDemand(c, from, to);
            int caregivers = dao.assignableCaregiverCount(c);

            for (StaffingForecast f : rows) {
                int leaveDays = dao.approvedLeaveDaysInWeek(c, f.weekStart);

                double lost = leaveDays * (Rules.MAX_HOURS_PER_WEEK / 7.0);
                f.availableHours = Math.max(0,
                        caregivers * (double) Rules.MAX_HOURS_PER_WEEK - lost);
            }
            return rows;
        });
    }

    public static LocalDate weekStartOf(LocalDate d) {
        if (d == null) {
            return null;
        }
        return d.minusDays(d.getDayOfWeek().getValue() - 1L);
    }

    public static boolean isMonday(LocalDate d) {
        return d != null && d.getDayOfWeek() == DayOfWeek.MONDAY;
    }
}
