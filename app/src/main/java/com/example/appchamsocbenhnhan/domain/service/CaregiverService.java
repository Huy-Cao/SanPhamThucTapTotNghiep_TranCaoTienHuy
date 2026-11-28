package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.CaregiverDao;
import com.example.appchamsocbenhnhan.data.dao.LookupDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.Proficiency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class CaregiverService {

    private final CaregiverDao dao = new CaregiverDao();
    private final AuditDao auditDao = new AuditDao();

    public List<Caregiver> search(String keyword, CaregiverStatus status) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.search(c, keyword, status, 200));
    }

    public Caregiver detail(long caregiverId) {
        return Tx.read(c -> {
            Caregiver g = dao.byId(c, caregiverId);
            if (g == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Hồ sơ không tồn tại.");
            }
            return g;
        });
    }

    public Caregiver myProfile() {
        Session.requireCaregiver();
        long uid = Session.userId();
        return Tx.read(c -> dao.byUserId(c, uid));
    }

    public List<Skill> skillsOf(long caregiverId) {
        return Tx.read(c -> dao.skillsOf(c, caregiverId));
    }

    public List<Skill> skillMatrix(long caregiverId) {
        Session.requireAdmin();
        return Tx.read(c -> dao.skillMatrix(c, caregiverId));
    }

    public List<Certificate> certificatesOf(long caregiverId) {
        return Tx.read(c -> dao.certificates(c, caregiverId));
    }

    public long create(Caregiver g) {
        Session.requireAdmin();
        long actor = Session.userId();
        validate(g);

        return Tx.write(c -> {

            boolean isCaregiverRole = Sql.queryLong(c,
                    "SELECT COUNT(*) FROM user_roles ur JOIN roles r ON r.role_id = ur.role_id "
                  + "WHERE ur.user_id = ? AND r.role_code = 'CAREGIVER'", g.userId) > 0;
            if (!isCaregiverRole) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Tài khoản được chọn chưa có vai trò Điều dưỡng viên. "
                      + "Hãy gán vai trò trước khi tạo hồ sơ nhân sự.");
            }
            if (g.caregiverCode == null || g.caregiverCode.trim().isEmpty()) {
                g.caregiverCode = LookupDao.nextCode(c, "caregivers", "caregiver_code", "CG", 4);
            }
            long id = dao.insert(c, g);
            dao.changeStatus(c, id, CaregiverStatus.AVAILABLE, "Khởi tạo hồ sơ", actor);
            auditDao.log(c, actor, AuditDao.CREATE, "CAREGIVER", id,
                    "Tạo hồ sơ nhân sự " + g.caregiverCode);
            return id;
        });
    }

    public void update(Caregiver g) {
        Session.requireAdmin();
        long actor = Session.userId();
        validate(g);
        Tx.writeVoid(c -> {
            if (g.caregiverCode == null || g.caregiverCode.trim().isEmpty()) {
                Caregiver cu = dao.byId(c, g.caregiverId);
                if (cu != null) {
                    g.caregiverCode = cu.caregiverCode;
                }
            }
            dao.update(c, g);
            auditDao.log(c, actor, AuditDao.UPDATE, "CAREGIVER", g.caregiverId,
                    "Sửa hồ sơ nhân sự");
        });
    }

    public void changeStatus(long caregiverId, CaregiverStatus to, String reason) {
        Validate.notNull(to, "trạng thái");
        long actor = Session.userId();
        boolean self = Session.user().caregiverId != null
                && Session.user().caregiverId == caregiverId;

        if (!self) {
            Session.requireCoordinator();
        }
        if (to == CaregiverStatus.INACTIVE && !Session.user().isAdmin()) {
            throw new AppException(ErrorCode.PERMISSION,
                    "Chỉ quản trị viên mới chuyển hồ sơ sang ngừng hoạt động.");
        }

        Tx.writeVoid(c -> {
            if (to == CaregiverStatus.ON_LEAVE || to == CaregiverStatus.INACTIVE) {
                long upcoming = Sql.queryLong(c,
                        "SELECT COUNT(*) FROM shift_assignments a "
                      + "JOIN shifts s ON s.shift_id = a.shift_id "
                      + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
                      + "AND a.status IN ('PENDING','ACCEPTED') "
                      + "AND s.start_datetime > SYSDATETIME()", caregiverId);
                if (upcoming > 0) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            "Còn " + upcoming + " ca đã nhận trong tương lai. "
                          + "Hãy chuyển các ca đó cho người khác trước.");
                }
            }
            dao.changeStatus(c, caregiverId, to, Validate.clean(reason), actor);
            auditDao.log(c, actor, AuditDao.UPDATE, "CAREGIVER", caregiverId,
                    "Đổi trạng thái sang " + to.name());
        });
    }

    public void setSkill(long caregiverId, int skillId, boolean owned, Proficiency p) {
        Session.requireAdmin();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            if (owned) {
                dao.setSkill(c, caregiverId, skillId, p == null ? Proficiency.BASIC : p);
            } else {

                long affected = Sql.queryLong(c,
                        "SELECT COUNT(*) FROM shift_assignments a "
                      + "JOIN shifts s ON s.shift_id = a.shift_id "
                      + "JOIN care_plans cp ON cp.care_plan_id = s.care_plan_id "
                      + "JOIN service_requests sr ON sr.request_id = cp.request_id "
                      + "JOIN service_type_required_skills rs "
                      + "  ON rs.service_type_id = sr.service_type_id AND rs.skill_id = ? "
                      + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
                      + "AND a.status IN ('PENDING','ACCEPTED') "
                      + "AND s.start_datetime > SYSDATETIME()", skillId, caregiverId);
                if (affected > 0) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            "Người này đang có " + affected + " ca sắp tới cần kỹ năng đó. "
                          + "Hãy chuyển các ca đó cho người khác trước khi bỏ kỹ năng.");
                }
                dao.removeSkill(c, caregiverId, skillId);
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "CAREGIVER_SKILL", caregiverId,
                    (owned ? "Thêm" : "Bỏ") + " kỹ năng #" + skillId);
        });
    }

    public long addCertificate(Certificate t) {
        Session.requireAdmin();
        long actor = Session.userId();

        t.certificateName = Validate.requiredMax(t.certificateName, 150, "tên chứng chỉ");
        Validate.maxLength(t.issuedBy, 150, "nơi cấp");
        Validate.notNull(t.issueDate, "ngày cấp");
        if (t.issueDate.isAfter(LocalDate.now())) {
            throw Validate.error("Ngày cấp không thể ở tương lai.");
        }
        if (t.expiryDate != null && !t.expiryDate.isAfter(t.issueDate)) {
            throw Validate.error("Ngày hết hạn phải sau ngày cấp.");
        }

        return Tx.write(c -> {
            long id = dao.insertCertificate(c, t);
            auditDao.log(c, actor, AuditDao.CREATE, "CERTIFICATE", id,
                    "Thêm chứng chỉ " + t.certificateName);
            return id;
        });
    }

    private void validate(Caregiver g) {
        Validate.notNull(g.hourlyRate, "đơn giá theo giờ");
        Validate.positive(g.hourlyRate, "đơn giá theo giờ");
        if (g.hourlyRate.compareTo(new BigDecimal("10000000")) > 0) {
            throw Validate.error("Đơn giá cao bất thường. Vui lòng kiểm tra lại.");
        }
        if (g.yearsOfExp < 0 || g.yearsOfExp > 70) {
            throw Validate.error("Số năm kinh nghiệm không hợp lệ.");
        }
        if (g.hireDate != null && g.hireDate.isAfter(LocalDate.now())) {
            throw Validate.error("Ngày vào làm không thể ở tương lai.");
        }
        Validate.maxLength(g.bio, 1000, "giới thiệu");
    }
}
