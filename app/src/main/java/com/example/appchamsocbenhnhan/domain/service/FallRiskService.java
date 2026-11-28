package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.dao.AnalyticsDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.model.FallRisk;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.domain.Rules;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FallRiskService {

    private final AnalyticsDao dao = new AnalyticsDao();
    private final PatientDao patientDao = new PatientDao();

    public FallRisk forPatient(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> assess(c, patientId));
    }

    public List<FallRisk> ranked(int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> {
            List<FallRisk> out = new ArrayList<>();
            for (Patient p : patientDao.search(c, null,
                    com.example.appchamsocbenhnhan.domain.model.EntityStatus.ACTIVE, 500)) {
                out.add(assess(c, p.patientId));
            }
            Collections.sort(out, (a, b) -> b.score - a.score);
            return out.size() > limit ? out.subList(0, limit) : out;
        });
    }

    private FallRisk assess(Connection c, long patientId) throws SQLException {
        FallRisk r = new FallRisk();
        r.patientId = patientId;
        r.factors = new ArrayList<>();

        Patient p = patientDao.byId(c, patientId);
        r.patientName = p == null ? "" : p.fullName;

        r.hasEnoughData = dao.hasCurrentAssessment(c, patientId);

        int falls = dao.fallCount(c, patientId, Rules.FALL_HISTORY_DAYS);
        if (falls > 0) {
            int pts = falls * Rules.FALL_POINTS_PER_INCIDENT;
            r.score += pts;
            r.factors.add("Đã té ngã " + falls + " lần trong "
                    + Rules.FALL_HISTORY_DAYS + " ngày qua (+" + pts + "). "
                    + "Đây là dấu hiệu dự báo mạnh nhất.");
        }

        if (r.hasEnoughData) {
            int dependent = dao.dependentDomainCount(c, patientId);
            if (dependent > 0) {
                r.score += dependent;
                r.factors.add("Cần hỗ trợ ở " + dependent + " lĩnh vực sinh hoạt (+"
                        + dependent + ").");
            }
        } else {
            r.factors.add("Chưa có bản đánh giá nhu cầu đang hiệu lực, "
                    + "nên ước lượng này còn thiếu một phần quan trọng.");
        }

        int meds = dao.activeMedicationCount(c, patientId);
        if (meds >= Rules.POLYPHARMACY_THRESHOLD) {
            r.score += Rules.POLYPHARMACY_POINTS;
            r.factors.add("Đang dùng " + meds + " loại thuốc (+"
                    + Rules.POLYPHARMACY_POINTS + "). Dùng nhiều thuốc cùng lúc là "
                    + "yếu tố nguy cơ đã được ghi nhận.");
        }

        Integer age = dao.patientAge(c, patientId);
        if (age != null && age >= Rules.FALL_AGE_THRESHOLD) {
            r.score += Rules.FALL_AGE_POINTS;
            r.factors.add(age + " tuổi (+" + Rules.FALL_AGE_POINTS + ").");
        }

        if (r.factors.isEmpty()) {
            r.factors.add("Không ghi nhận yếu tố nguy cơ nào trong dữ liệu hiện có.");
        }
        return r;
    }
}
