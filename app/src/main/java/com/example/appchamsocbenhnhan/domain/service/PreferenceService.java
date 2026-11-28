package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.CaregiverDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.dao.PreferenceDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientPreference;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;

import java.util.List;

public class PreferenceService {

    private final PreferenceDao dao = new PreferenceDao();
    private final PatientDao patientDao = new PatientDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();
    private final AuditDao auditDao = new AuditDao();

    public List<PatientPreference> forPatient(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.activeForPatient(c, patientId));
    }

    public List<PatientPreference> historyForPatient(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.historyForPatient(c, patientId));
    }

    public int familiarity(long patientId, long caregiverId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.completedShiftsTogether(c, patientId, caregiverId));
    }

    public long set(long patientId, long caregiverId, PreferenceKind kind, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Validate.notNull(kind, "loại đánh dấu");
        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do");
        if (why.length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do phải rõ ràng, ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự. "
                    + "Đây là quyết định ảnh hưởng tới công việc của người khác.");
        }

        return Tx.write(c -> {
            Patient p = patientDao.byId(c, patientId);
            if (p == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ người bệnh không tồn tại.");
            }
            if (p.status == EntityStatus.INACTIVE) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hồ sơ người bệnh đã ngừng sử dụng dịch vụ.");
            }
            Caregiver g = caregiverDao.byId(c, caregiverId);
            if (g == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hồ sơ người chăm sóc không tồn tại.");
            }

            if (kind == PreferenceKind.BLOCKED) {
                int holding = dao.upcomingShiftsTogether(c, patientId, caregiverId);
                if (holding > 0) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            g.fullName + " còn " + holding + " ca chưa kết thúc với "
                          + p.fullName + ". Hãy phân công lại những ca đó cho người khác "
                          + "trước khi chặn, nếu không đến ngày người này vẫn tới nhà "
                          + "người bệnh.");
                }
            }

            PatientPreference existing = dao.active(c, patientId, caregiverId);
            if (existing != null) {
                if (existing.kind == kind) {
                    throw new AppException(ErrorCode.CONFLICT,
                            "Cặp này đã được đánh dấu “" + kind.label() + "” rồi.");
                }

                dao.revoke(c, existing.preferenceId, actor,
                        "Thay bằng đánh dấu “" + kind.label() + "”.");
            }

            long id = dao.insert(c, patientId, caregiverId, kind, why, actor);
            auditDao.log(c, actor, AuditDao.CREATE, "PREFERENCE", id,
                    "Đánh dấu “" + kind.label() + "”: " + g.fullName + " với " + p.fullName);
            return id;
        });
    }

    public void revoke(long preferenceId, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do gỡ");
        if (why.length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do gỡ phải rõ ràng, ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự.");
        }

        Tx.writeVoid(c -> {
            PatientPreference f = dao.byId(c, preferenceId);
            if (f == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Đánh dấu không tồn tại.");
            }
            if (!f.active) {
                throw new AppException(ErrorCode.CONFLICT, "Đánh dấu này đã được gỡ rồi.");
            }
            if (dao.revoke(c, preferenceId, actor, why) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Đánh dấu vừa được người khác gỡ. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "PREFERENCE", preferenceId,
                    "Gỡ đánh dấu “" + f.kind.label() + "” của " + f.caregiverName
                  + " với " + f.patientName);
        });
    }
}
