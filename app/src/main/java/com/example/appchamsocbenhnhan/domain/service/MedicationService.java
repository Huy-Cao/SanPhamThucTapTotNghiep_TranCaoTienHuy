package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.MedicationDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Medication;
import com.example.appchamsocbenhnhan.data.model.MedicationAdministration;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.AdministrationStatus;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

public class MedicationService {

    private final MedicationDao dao = new MedicationDao();
    private final PatientDao patientDao = new PatientDao();
    private final ShiftDao shiftDao = new ShiftDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();

    public List<Medication> activeFor(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.activeFor(c, patientId));
    }

    public List<Medication> historyFor(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.historyFor(c, patientId));
    }

    public List<Medication> forMyShift(long shiftId) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        return Tx.read(c -> {
            requireOwnShift(c, shiftId, cg);
            return dao.forShift(c, shiftId);
        });
    }

    public List<MedicationAdministration> recordsOfShift(long shiftId) {
        return Tx.read(c -> {
            Access.requireShift(c, shiftId);
            return dao.forShiftRecords(c, shiftId);
        });
    }

    public List<MedicationAdministration> historyOf(long medicationId, int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.historyOf(c, medicationId, limit));
    }

    public int unrecordedCount(long shiftId) {
        return Tx.read(c -> {
            Access.requireShift(c, shiftId);
            return dao.unrecordedCount(c, shiftId);
        });
    }

    public long create(Medication m) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Validate.notNull(m, "thông tin thuốc");
        m.drugName = Validate.requiredMax(Validate.clean(m.drugName), 200, "tên thuốc");
        m.dose = Validate.requiredMax(Validate.clean(m.dose), 100, "liều dùng");
        m.frequency = Validate.requiredMax(Validate.clean(m.frequency), 100, "cách dùng");
        m.instruction = Validate.maxLength(Validate.clean(m.instruction), 500, "hướng dẫn");
        m.prescribedBy = Validate.maxLength(Validate.clean(m.prescribedBy), 150, "người kê");
        Validate.notNull(m.route, "đường dùng");
        Validate.notNull(m.startDate, "ngày bắt đầu");
        if (m.endDate != null && m.endDate.isBefore(m.startDate)) {
            throw Validate.error("Ngày kết thúc phải từ ngày bắt đầu trở đi.");
        }

        final Medication med = m;
        return Tx.write(c -> {
            Patient p = patientDao.byId(c, med.patientId);
            if (p == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ người bệnh không tồn tại.");
            }
            if (p.status == EntityStatus.INACTIVE) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Hồ sơ người bệnh đã ngừng sử dụng dịch vụ.");
            }

            boolean dup = Sql.exists(c,
                    "SELECT 1 FROM medications WHERE patient_id = ? AND is_active = 1 "
                  + "AND LOWER(drug_name) = ?",
                    med.patientId, med.drugName.toLowerCase(Locale.ROOT));
            if (dup) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Người bệnh đang dùng thuốc “" + med.drugName + "”. "
                      + "Nếu đổi liều thì phải ngừng thuốc cũ trước, để lịch sử đã cho dùng "
                      + "không bị hiểu nhầm sang liều mới.");
            }

            long id = dao.insert(c, med, actor);
            auditDao.log(c, actor, AuditDao.CREATE, "MEDICATION", id,
                    "Thêm thuốc " + med.drugName + " " + med.dose + " cho " + p.fullName);
            return id;
        });
    }

    public void updateSafeFields(long medicationId, String instruction, String prescribedBy,
                                 java.time.LocalDate endDate) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String ins = Validate.maxLength(Validate.clean(instruction), 500, "hướng dẫn");
        String by = Validate.maxLength(Validate.clean(prescribedBy), 150, "người kê");

        Tx.writeVoid(c -> {
            Medication m = dao.byId(c, medicationId);
            if (m == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Thuốc không tồn tại.");
            }
            if (!m.active) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Thuốc này đã ngừng nên không sửa được.");
            }
            if (endDate != null && m.startDate != null && endDate.isBefore(m.startDate)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ngày kết thúc phải từ ngày bắt đầu trở đi.");
            }
            dao.updateSafeFields(c, medicationId, ins, by, endDate);
            auditDao.log(c, actor, AuditDao.UPDATE, "MEDICATION", medicationId,
                    "Sửa hướng dẫn dùng thuốc " + m.drugName);
        });
    }

    public void stop(long medicationId, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do ngừng");
        if (why.length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do ngừng thuốc phải rõ ràng, ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự.");
        }

        Tx.writeVoid(c -> {
            Medication m = dao.byId(c, medicationId);
            if (m == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Thuốc không tồn tại.");
            }
            if (!m.active) {
                throw new AppException(ErrorCode.CONFLICT, "Thuốc này đã ngừng rồi.");
            }
            if (dao.stop(c, medicationId, actor, why) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Thuốc vừa được người khác ngừng. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "MEDICATION", medicationId,
                    "Ngừng thuốc " + m.drugName + ": " + why);
        });
    }

    public long record(long shiftId, long medicationId, AdministrationStatus status,
                       LocalDateTime at, String reason, String patientWords) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Validate.notNull(status, "kết quả cho dùng");
        Validate.notNull(at, "thời điểm cho dùng");
        String why = Validate.maxLength(Validate.clean(reason), 500, "lý do");
        String words = Validate.maxLength(Validate.clean(patientWords), 500, "lời người bệnh");

        if (status.needsReason() && (why == null || why.trim().isEmpty())) {
            throw Validate.error("Kết quả “" + status.label() + "” bắt buộc nêu lý do. "
                    + "Liều không vào người bệnh mà không nói vì sao là một khoảng trống "
                    + "trong hồ sơ chăm sóc.");
        }

        if (at.isAfter(ServerClock.now().plusSeconds(Rules.CLOCK_TOLERANCE_SECONDS))) {
            throw Validate.business("Thời điểm cho dùng không được ở tương lai.");
        }

        return Tx.write(c -> {
            Shift s = requireOwnShift(c, shiftId, cg);
            if (s.status != ShiftStatus.IN_PROGRESS && s.status != ShiftStatus.COMPLETED) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Ca đang ở trạng thái “" + s.status.label()
                      + "” nên chưa ghi nhận thuốc được. Hãy bấm bắt đầu ca trước.");
            }

            Medication m = dao.byId(c, medicationId);
            if (m == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Thuốc không tồn tại.");
            }
            if (!m.active) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Thuốc “" + m.drugName + "” đã được ngừng nên không ghi nhận được.");
            }
            if (m.patientId != s.patientId) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Thuốc này không thuộc người bệnh của ca đang làm.");
            }
            if (!m.isActiveOn(s.startAt.toLocalDate())) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Thuốc “" + m.drugName + "” không nằm trong khoảng ngày phải dùng "
                      + "của ca này.");
            }

            LocalDateTime earliest = s.startAt.minusMinutes(Rules.MED_RECORD_TOLERANCE_MINUTES);
            LocalDateTime latest = s.endAt.plusMinutes(Rules.MED_RECORD_TOLERANCE_MINUTES);
            if (at.isBefore(earliest) || at.isAfter(latest)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Thời điểm cho dùng phải nằm trong khoảng ca, từ "
                      + Dates.fmtDateTime(earliest) + " đến " + Dates.fmtDateTime(latest)
                      + ". Hồ sơ thuốc phải ghi ngay lúc cho dùng thì mới có giá trị.");
            }

            boolean alert = status.needsCoordinatorAlert();
            long id = dao.insertAdministration(c, medicationId, shiftId, status, at,
                    why, words, alert, actor);

            if (alert) {
                notifDao.pushToCoordinators(c,
                        "Thuốc chưa được dùng: " + m.drugName,
                        s.patientName + " — " + status.label().toLowerCase(Locale.ROOT)
                            + ". Lý do: " + why,
                        NotificationDao.T_MEDICATION_ALERT, "SHIFT", shiftId);
            }

            auditDao.log(c, actor, AuditDao.CREATE, "MEDICATION_ADMIN", id,
                    "Ghi nhận " + m.drugName + " " + m.dose + ": " + status.label());
            return id;
        });
    }

    private Shift requireOwnShift(java.sql.Connection c, long shiftId, long caregiverId)
            throws java.sql.SQLException {
        Shift s = shiftDao.byId(c, shiftId);
        if (s == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
        }
        Long holder = shiftDao.activeCaregiverId(c, shiftId);
        if (holder == null || holder != caregiverId) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Đây không phải ca của bạn.");
        }
        return s;
    }
}
