package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AssessmentDao;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.Assessment;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.AdlLevel;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;

import java.time.LocalDateTime;
import java.util.List;

public class AssessmentService {

    private final AssessmentDao dao = new AssessmentDao();
    private final PatientDao patientDao = new PatientDao();
    private final AuditDao auditDao = new AuditDao();

    public Assessment current(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.current(c, patientId));
    }

    public List<AdlDomain> blankSheet() {
        Session.requireCoordinator();
        return Tx.read(c -> dao.itemsOf(c, -1));
    }

    public List<Assessment> history(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.history(c, patientId));
    }

    public Assessment byId(long assessmentId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.byId(c, assessmentId));
    }

    public long save(long patientId, List<AdlDomain> items, String summary) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.maxLength(summary, 1000, "nhận xét chung");

        if (items == null || items.isEmpty()) {
            throw Validate.business("Chưa có lĩnh vực nào để chấm.");
        }
        for (AdlDomain d : items) {
            if (d.level == null) {
                throw Validate.business("Chưa chấm mức độ cho lĩnh vực \u201C"
                        + d.domainName + "\u201D. Phải chấm đủ mọi lĩnh vực thì kế hoạch "
                        + "chăm sóc mới đúng nhu cầu thật.");
            }
            Validate.maxLength(d.note, 255, "ghi chú lĩnh vực " + d.domainName);
        }

        return Tx.write(c -> {
            Patient p = patientDao.byId(c, patientId);
            if (p == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ người bệnh không tồn tại.");
            }
            if (p.status == EntityStatus.INACTIVE) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hồ sơ đã ngừng sử dụng nên không đánh giá được. "
                      + "Hãy mở lại hồ sơ trước.");
            }

            int version = dao.nextVersion(c, patientId);
            dao.clearCurrent(c, patientId);
            long id = dao.insert(c, patientId, version, actor, Validate.clean(summary));

            for (AdlDomain d : items) {
                dao.insertItem(c, id, d.domainId, d.level, Validate.clean(d.note));
            }

            auditDao.log(c, actor, AuditDao.CREATE, "ASSESSMENT", id,
                    "Đánh giá nhu cầu phiên bản " + version + " cho " + p.fullName);
            return id;
        });
    }

    public static int dependencyScore(Assessment a) {
        if (a == null || a.items == null) {
            return 0;
        }
        int n = 0;
        for (AdlDomain d : a.items) {
            if (d.level != null && d.level != AdlLevel.INDEPENDENT) {
                n++;
            }
        }
        return n;
    }

    public static String dependencyLabel(Assessment a) {
        if (a == null || a.items == null || a.items.isEmpty()) {
            return "Chưa đánh giá";
        }
        int score = dependencyScore(a);
        int total = a.items.size();
        if (score == 0) {
            return "Tự lập hoàn toàn";
        }
        if (score <= total / 3) {
            return "Phụ thuộc nhẹ";
        }
        if (score <= total * 2 / 3) {
            return "Phụ thuộc trung bình";
        }
        return "Phụ thuộc nhiều";
    }

    public static boolean isStale(Assessment a) {
        if (a == null || a.assessedAt == null) {
            return true;
        }
        return a.assessedAt.isBefore(
                LocalDateTime.now().minusDays(Rules.ASSESSMENT_REVIEW_DAYS));
    }

    public int countNeedingReassessment() {
        Session.requireCoordinator();
        return Tx.read(c ->
                dao.patientsNeedingReassessment(c, Rules.ASSESSMENT_REVIEW_DAYS).size());
    }
}
