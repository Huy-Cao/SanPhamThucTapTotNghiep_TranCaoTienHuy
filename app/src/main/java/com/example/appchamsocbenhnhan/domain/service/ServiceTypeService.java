package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.ServiceTypeDao;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Skill;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

public class ServiceTypeService {

    private static final Pattern CODE = Pattern.compile("^[A-Z][A-Z0-9_]{2,29}$");

    private static final BigDecimal MAX_RATE = new BigDecimal("10000000");

    private final ServiceTypeDao dao = new ServiceTypeDao();
    private final AuditDao auditDao = new AuditDao();

    public List<ServiceType> list(boolean onlyActive) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.all(c, onlyActive));
    }

    public ServiceType byId(int id) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.byId(c, id));
    }

    public List<Skill> skillMatrix(int serviceTypeId) {
        Session.requireAdmin();
        return Tx.read(c -> dao.skillMatrix(c, serviceTypeId));
    }

    public int create(ServiceType t) {
        Session.requireAdmin();
        long actor = Session.userId();
        validate(t, true);

        return Tx.write(c -> {
            int id = dao.insert(c, t);
            auditDao.log(c, actor, AuditDao.CREATE, "SERVICE_TYPE", (long) id,
                    "Thêm dịch vụ " + t.serviceCode);
            return id;
        });
    }

    public void update(ServiceType t) {
        Session.requireAdmin();
        long actor = Session.userId();
        validate(t, false);

        Tx.writeVoid(c -> {
            ServiceType old = dao.byId(c, t.serviceTypeId);
            if (old == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Loại dịch vụ không tồn tại.");
            }
            dao.update(c, t);
            auditDao.log(c, actor, AuditDao.UPDATE, "SERVICE_TYPE", (long) t.serviceTypeId,
                    "Sửa dịch vụ " + old.serviceCode
                            + (old.defaultHourlyRate.compareTo(t.defaultHourlyRate) != 0
                               ? ", đơn giá " + old.defaultHourlyRate + " thành "
                                 + t.defaultHourlyRate : ""));
        });
    }

    public void setActive(int serviceTypeId, boolean active) {
        Session.requireAdmin();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            ServiceType t = dao.byId(c, serviceTypeId);
            if (t == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Loại dịch vụ không tồn tại.");
            }
            if (t.active == active) {
                return;
            }
            if (!active) {
                int live = dao.countLiveRequests(c, serviceTypeId);
                if (live > 0) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            "Còn " + live + " yêu cầu dịch vụ chưa kết thúc đang dùng loại này. "
                          + "Hãy hoàn thành hoặc huỷ các yêu cầu đó trước khi ngừng cung cấp.");
                }
            }
            dao.setActive(c, serviceTypeId, active);
            auditDao.log(c, actor, AuditDao.UPDATE, "SERVICE_TYPE", (long) serviceTypeId,
                    (active ? "Mở lại" : "Ngừng cung cấp") + " dịch vụ " + t.serviceCode);
        });
    }

    public void setRequiredSkill(int serviceTypeId, int skillId, boolean required) {
        Session.requireAdmin();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            ServiceType t = dao.byId(c, serviceTypeId);
            if (t == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Loại dịch vụ không tồn tại.");
            }

            if (required) {
                List<String> affected = dao.caregiversMissingSkill(c, serviceTypeId, skillId);
                if (!affected.isEmpty()) {
                    throw new AppException(ErrorCode.BUSINESS_RULE,
                            "Không thêm được kỹ năng này. Có " + affected.size()
                          + " người đang giữ ca sắp tới của dịch vụ nhưng chưa có kỹ năng đó: "
                          + String.join(", ", affected)
                          + ". Hãy bổ sung kỹ năng cho họ, hoặc chuyển các ca đó cho người khác.");
                }
                dao.addRequiredSkill(c, serviceTypeId, skillId);
            } else {
                dao.removeRequiredSkill(c, serviceTypeId, skillId);
            }

            auditDao.log(c, actor, AuditDao.UPDATE, "SERVICE_TYPE", (long) serviceTypeId,
                    (required ? "Thêm" : "Bỏ") + " kỹ năng bắt buộc #" + skillId
                            + " của dịch vụ " + t.serviceCode);
        });
    }

    private void validate(ServiceType t, boolean isNew) {
        t.serviceName = Validate.requiredMax(t.serviceName, 100, "tên dịch vụ");
        Validate.maxLength(t.description, 500, "mô tả");
        Validate.notNull(t.defaultHourlyRate, "đơn giá mặc định");
        Validate.positive(t.defaultHourlyRate, "đơn giá mặc định");

        if (t.defaultHourlyRate.compareTo(MAX_RATE) > 0) {
            throw Validate.error("Đơn giá cao bất thường. Vui lòng kiểm tra lại số đã nhập.");
        }
        if (isNew) {
            String code = Validate.required(t.serviceCode, "mã dịch vụ")
                    .toUpperCase(java.util.Locale.ROOT);
            if (!CODE.matcher(code).matches()) {
                throw Validate.error("Mã dịch vụ gồm chữ in hoa, số và gạch dưới, "
                        + "bắt đầu bằng chữ, dài từ 3 đến 30 ký tự. Ví dụ: NIGHT_CARE.");
            }
            t.serviceCode = code;
        }
        t.description = Validate.clean(t.description);
    }
}
