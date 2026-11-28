package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.util.Geo;
import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.LookupDao;
import com.example.appchamsocbenhnhan.data.dao.PatientDao;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;

import java.util.List;

public class PatientService {

    private final PatientDao dao = new PatientDao();
    private final AuditDao auditDao = new AuditDao();

    public List<Patient> search(String keyword, EntityStatus status) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.search(c, keyword, status, 200));
    }

    public Patient detail(long patientId) {
        Session.requireCoordinator();
        return Tx.read(c -> {
            Patient p = dao.byId(c, patientId);
            if (p == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ người bệnh không tồn tại.");
            }
            return p;
        });
    }

    public List<PatientContact> contacts(long patientId) {
        return Tx.read(c -> {
            Access.requirePatient(c, patientId);
            return dao.contacts(c, patientId);
        });
    }

    public List<Patient> checkDuplicates(Patient p) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.findPossibleDuplicates(
                c, Validate.clean(p.fullName), p.dateOfBirth, Validate.clean(p.phone)));
    }

    public long create(Patient p) {
        Session.requireCoordinator();
        long actor = Session.userId();
        validate(p);

        return Tx.write(c -> {
            if (p.patientCode == null || p.patientCode.trim().isEmpty()) {
                p.patientCode = LookupDao.nextCode(c, "patients", "patient_code", "BN", 6);
            }
            p.status = EntityStatus.ACTIVE;
            long id = dao.insert(c, p, actor);
            auditDao.log(c, actor, AuditDao.CREATE, "PATIENT", id,
                    "Thêm người bệnh " + p.fullName);
            return id;
        });
    }

    public void update(Patient p) {
        Session.requireCoordinator();
        long actor = Session.userId();
        validate(p);

        Tx.writeVoid(c -> {
            dao.update(c, p);
            auditDao.log(c, actor, AuditDao.UPDATE, "PATIENT", p.patientId,
                    "Sửa hồ sơ " + p.fullName);
        });
    }

    public void setCoordinates(long patientId, Double latitude, Double longitude) {
        Session.requireCoordinator();
        long actor = Session.userId();

        boolean clearing = latitude == null && longitude == null;
        if (!clearing && !Geo.isValid(latitude, longitude)) {
            throw Validate.error("Toạ độ không hợp lệ. Vĩ độ phải trong khoảng -90 đến 90, "
                    + "kinh độ trong khoảng -180 đến 180, và phải nhập đủ cả hai.");
        }

        Tx.writeVoid(c -> {
            Patient old = dao.byId(c, patientId);
            if (old == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ người bệnh không tồn tại.");
            }
            Sql.update(c, "UPDATE patients SET latitude = ?, longitude = ?, "
                        + "updated_at = SYSDATETIME() WHERE patient_id = ?",
                    latitude, longitude, patientId);

            auditDao.log(c, actor, AuditDao.UPDATE, "PATIENT", patientId,
                    clearing
                        ? "Gỡ toạ độ nhà người bệnh (trước đó: "
                            + old.latitude + ", " + old.longitude + ")"
                        : "Đặt toạ độ nhà người bệnh: " + latitude + ", " + longitude
                            + (old.hasCoords()
                                ? " (trước đó: " + old.latitude + ", " + old.longitude + ")"
                                : " (trước đó chưa có)"));
        });
    }

    public void deactivate(long patientId) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            Patient p = dao.byId(c, patientId);
            if (p == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ không tồn tại.");
            }
            if (p.status == EntityStatus.INACTIVE) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ đã ngừng sử dụng.");
            }
            int future = dao.countFutureShifts(c, patientId);
            if (future > 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Còn " + future + " ca chăm sóc chưa hoàn thành trong tương lai. "
                      + "Hãy huỷ các ca đó trước khi ngừng hồ sơ.");
            }
            dao.setStatus(c, patientId, EntityStatus.INACTIVE);
            auditDao.log(c, actor, AuditDao.UPDATE, "PATIENT", patientId,
                    "Ngừng sử dụng hồ sơ");
        });
    }

    public void reactivate(long patientId) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Tx.writeVoid(c -> {
            dao.setStatus(c, patientId, EntityStatus.ACTIVE);
            auditDao.log(c, actor, AuditDao.UPDATE, "PATIENT", patientId,
                    "Mở lại hồ sơ");
        });
    }

    public long saveContact(PatientContact k) {
        Session.requireCoordinator();
        long actor = Session.userId();

        k.fullName = Validate.requiredMax(k.fullName, 100, "họ tên người liên hệ");
        Validate.notNull(k.relationship, "quan hệ với người bệnh");
        Validate.requiredPhone(k.phone, "số điện thoại");
        Validate.email(k.email, "email");

        return Tx.write(c -> {
            long id;
            if (k.contactId > 0) {
                if (k.isPrimary) {
                    dao.clearPrimaryContact(c, k.patientId, k.contactId);
                }
                dao.updateContact(c, k);
                id = k.contactId;
            } else {
                if (k.isPrimary) {
                    dao.clearPrimaryContact(c, k.patientId, -1);
                }
                id = dao.insertContact(c, k);
            }
            auditDao.log(c, actor, k.contactId > 0 ? AuditDao.UPDATE : AuditDao.CREATE,
                    "PATIENT_CONTACT", id, "Lưu người liên hệ " + k.fullName);
            return id;
        });
    }

    private void validate(Patient p) {
        p.fullName = Validate.requiredMax(p.fullName, 100, "họ tên người bệnh");
        Validate.notNull(p.gender, "giới tính");
        Validate.birthDate(p.dateOfBirth);
        Validate.phone(p.phone, "số điện thoại");
        Validate.maxLength(p.addressLine, 255, "địa chỉ");
        Validate.maxLength(p.note, 500, "ghi chú");
        p.phone = Validate.clean(p.phone);
        p.addressLine = Validate.clean(p.addressLine);
        p.note = Validate.clean(p.note);
    }
}
