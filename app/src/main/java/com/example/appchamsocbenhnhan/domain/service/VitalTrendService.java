package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.dao.AnalyticsDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.TrendFinding;
import com.example.appchamsocbenhnhan.data.model.VitalReading;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.TrendSeverity;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class VitalTrendService {

    private final AnalyticsDao dao = new AnalyticsDao();
    private final PatientDao patientDao = new PatientDao();

    public List<TrendFinding> findingsFor(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> analyse(c, patientId));
    }

    public List<TrendFinding> scanAll() {
        Session.requireCoordinator();
        return Tx.read(c -> {
            List<TrendFinding> out = new ArrayList<>();
            for (Long pid : dao.patientsWithVitals(c)) {
                out.addAll(analyse(c, pid));
            }

            Collections.sort(out, (a, b) -> b.severity.ordinal() - a.severity.ordinal());
            return out;
        });
    }

    private List<TrendFinding> analyse(Connection c, long patientId) throws SQLException {
        List<TrendFinding> out = new ArrayList<>();
        List<VitalReading> readings = dao.recentVitals(c, patientId, Rules.VITAL_HISTORY_SIZE);
        if (readings.isEmpty()) {
            return out;
        }
        Patient p = patientDao.byId(c, patientId);
        String name = p == null ? "" : p.fullName;

        VitalReading latest = readings.get(0);

        checkAbsolute(out, patientId, name, latest);
        checkBloodPressureTrend(out, patientId, name, readings);
        return out;
    }

    private void checkAbsolute(List<TrendFinding> out, long patientId, String name,
                               VitalReading v) {
        if (v.systolic != null && v.systolic >= Rules.SBP_URGENT_HIGH) {
            out.add(finding(patientId, name, TrendSeverity.URGENT, "Huyết áp tâm thu",
                    "Huyết áp tâm thu " + v.systolic + " mmHg đo lúc "
                  + Dates.fmtDateTime(v.recordedAt) + ", vượt ngưỡng cần xem ngay.",
                    one("Đo " + Dates.fmtDateTime(v.recordedAt) + ": " + v.systolic + " mmHg")));
        } else if (v.systolic != null && v.systolic <= Rules.SBP_URGENT_LOW) {
            out.add(finding(patientId, name, TrendSeverity.URGENT, "Huyết áp tâm thu",
                    "Huyết áp tâm thu " + v.systolic + " mmHg đo lúc "
                  + Dates.fmtDateTime(v.recordedAt) + ", thấp bất thường.",
                    one("Đo " + Dates.fmtDateTime(v.recordedAt) + ": " + v.systolic + " mmHg")));
        }

        if (v.temperature != null
                && v.temperature.compareTo(BigDecimal.valueOf(Rules.TEMP_FEVER)) >= 0) {
            out.add(finding(patientId, name, TrendSeverity.CONCERN, "Nhiệt độ",
                    "Nhiệt độ " + v.temperature + " độ C đo lúc "
                  + Dates.fmtDateTime(v.recordedAt) + ".",
                    one("Đo " + Dates.fmtDateTime(v.recordedAt) + ": " + v.temperature + " độ C")));
        }

        if (v.pulse != null
                && (v.pulse >= Rules.PULSE_HIGH || v.pulse <= Rules.PULSE_LOW)) {
            out.add(finding(patientId, name, TrendSeverity.CONCERN, "Mạch",
                    "Mạch " + v.pulse + " lần một phút đo lúc "
                  + Dates.fmtDateTime(v.recordedAt) + ", ngoài khoảng thường gặp.",
                    one("Đo " + Dates.fmtDateTime(v.recordedAt) + ": " + v.pulse + " lần/phút")));
        }
    }

    private void checkBloodPressureTrend(List<TrendFinding> out, long patientId, String name,
                                         List<VitalReading> readings) {
        List<VitalReading> withBp = new ArrayList<>();
        for (VitalReading v : readings) {
            if (v.hasBloodPressure()) {
                withBp.add(v);
            }
        }
        if (withBp.size() < Rules.VITAL_WINDOW_SIZE + Rules.VITAL_BASELINE_MIN) {
            return;
        }

        double recentSum = 0;
        List<String> evidence = new ArrayList<>();
        for (int i = 0; i < Rules.VITAL_WINDOW_SIZE; i++) {
            VitalReading v = withBp.get(i);
            recentSum += v.systolic;
            evidence.add("Đo " + Dates.fmtDateTime(v.recordedAt) + ": " + v.systolic + " mmHg");
        }
        double recentAvg = recentSum / Rules.VITAL_WINDOW_SIZE;

        double baseSum = 0;
        int baseCount = 0;
        for (int i = Rules.VITAL_WINDOW_SIZE; i < withBp.size(); i++) {
            baseSum += withBp.get(i).systolic;
            baseCount++;
        }
        if (baseCount < Rules.VITAL_BASELINE_MIN) {
            return;
        }
        double baseline = baseSum / baseCount;
        double delta = recentAvg - baseline;

        if (Math.abs(delta) < Rules.SBP_TREND_DELTA) {
            return;
        }

        Collections.reverse(evidence);
        evidence.add("Mức thường ngày của người bệnh: khoảng "
                + Math.round(baseline) + " mmHg (" + baseCount + " lần đo trước đó)");

        String huong = delta > 0 ? "tăng" : "giảm";
        out.add(finding(patientId, name, TrendSeverity.WATCH, "Huyết áp tâm thu",
                "Huyết áp tâm thu " + Rules.VITAL_WINDOW_SIZE + " lần đo gần nhất trung bình "
              + Math.round(recentAvg) + " mmHg, " + huong + " khoảng "
              + Math.abs(Math.round(delta)) + " mmHg so với mức thường ngày của người bệnh. "
              + "Nên theo dõi thêm và trao đổi với gia đình.",
                evidence));
    }

    private static TrendFinding finding(long patientId, String name, TrendSeverity sev,
                                        String metric, String message, List<String> evidence) {
        TrendFinding f = new TrendFinding();
        f.patientId = patientId;
        f.patientName = name;
        f.severity = sev;
        f.metric = metric;
        f.message = message;
        f.evidence = evidence;
        return f;
    }

    private static List<String> one(String s) {
        List<String> l = new ArrayList<>();
        l.add(s);
        return l;
    }
}
