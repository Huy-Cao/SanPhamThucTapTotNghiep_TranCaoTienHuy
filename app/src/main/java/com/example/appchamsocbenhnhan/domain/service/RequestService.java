package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.LookupDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.model.CarePlan;
import com.example.appchamsocbenhnhan.data.model.PlanTask;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RequestService {

    private final AuditDao auditDao = new AuditDao();
    private final NotificationDao notifDao = new NotificationDao();

    private static final String COLS =
            "r.request_id, r.request_code, r.patient_id, p.full_name AS patient_name, "
          + "r.service_type_id, st.service_name, r.requested_by, r.start_date, r.end_date, "
          + "r.hours_per_day, r.agreed_hourly_rate, r.status, r.approved_by, r.approved_at, "
          + "r.reject_reason, r.note, r.created_at";

    private static final String FROM =
            " FROM service_requests r "
          + " JOIN patients p ON p.patient_id = r.patient_id "
          + " JOIN service_types st ON st.service_type_id = r.service_type_id ";

    public List<ServiceRequest> list(RequestStatus status, int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> {
            if (status == null) {
                return Sql.query(c, "SELECT TOP (?) " + COLS + FROM
                              + "ORDER BY r.created_at DESC",
                        RequestService::map, limit);
            }
            return Sql.query(c, "SELECT TOP (?) " + COLS + FROM + "WHERE r.status = ? "
                          + "ORDER BY r.created_at DESC",
                    RequestService::map, limit, status.name());
        });
    }

    public ServiceRequest byId(long requestId) {
        return Tx.read(c -> byIdInternal(c, requestId));
    }

    private ServiceRequest byIdInternal(Connection c, long requestId) throws SQLException {
        ServiceRequest r = Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE r.request_id = ?",
                RequestService::map, requestId);
        if (r == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Yêu cầu dịch vụ không tồn tại.");
        }
        return r;
    }

    public long create(long patientId, int serviceTypeId, LocalDate start, LocalDate end,
                       BigDecimal hoursPerDay, BigDecimal rate, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Validate.dateRange(start, end);
        Validate.notNull(hoursPerDay, "số giờ mỗi ngày");
        Validate.range(hoursPerDay, new BigDecimal("0.5"), new BigDecimal("24"),
                "số giờ mỗi ngày");
        Validate.positive(rate, "đơn giá");
        Validate.maxLength(note, 500, "ghi chú");

        if (start.isBefore(LocalDate.now().minusMonths(1))) {
            throw Validate.error("Ngày bắt đầu quá xa trong quá khứ. "
                    + "Vui lòng kiểm tra lại.");
        }
        if (end.isAfter(start.plusYears(2))) {
            throw Validate.error("Khoảng thời gian dịch vụ dài bất thường. "
                    + "Vui lòng kiểm tra lại ngày kết thúc.");
        }

        return Tx.write(c -> {
            String code = LookupDao.nextCode(c, "service_requests", "request_code", "YC", 6);
            long id = Sql.insert(c,
                    "INSERT INTO service_requests (request_code, patient_id, service_type_id, "
                  + "requested_by, start_date, end_date, hours_per_day, agreed_hourly_rate, "
                  + "status, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?)",
                    code, patientId, serviceTypeId, actor, start, end, hoursPerDay, rate, note);

            logStatus(c, id, null, RequestStatus.PENDING, actor, "Tiếp nhận yêu cầu");
            auditDao.log(c, actor, AuditDao.CREATE, "SERVICE_REQUEST", id, "Tạo yêu cầu " + code);
            return id;
        });
    }

    public void updatePricing(long requestId, BigDecimal hoursPerDay, BigDecimal rate) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.positive(rate, "đơn giá");

        Tx.writeVoid(c -> {
            ServiceRequest r = byIdInternal(c, requestId);
            if (!r.status.canEditPricing()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Yêu cầu đã ở trạng thái " + r.status.label()
                      + " nên không sửa được đơn giá. Đơn giá đã chốt với gia đình "
                      + "người bệnh và được dùng để tính chi phí các ca đã thực hiện.");
            }
            Sql.update(c,
                    "UPDATE service_requests SET hours_per_day = ?, agreed_hourly_rate = ?, "
                  + "updated_at = SYSDATETIME() WHERE request_id = ?",
                    hoursPerDay, rate, requestId);
            auditDao.log(c, actor, AuditDao.UPDATE, "SERVICE_REQUEST", requestId,
                    "Sửa đơn giá thành " + rate);
        });
    }

    public void changeStatus(long requestId, RequestStatus to, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.notNull(to, "trạng thái mới");

        Tx.writeVoid(c -> {
            ServiceRequest r = byIdInternal(c, requestId);
            if (!r.status.canMoveTo(to)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Không chuyển được yêu cầu từ " + r.status.label()
                      + " sang " + to.label() + ".");
            }

            String reason = note;
            if (to == RequestStatus.REJECTED || to == RequestStatus.CANCELLED) {
                reason = Validate.requiredMax(note, 255, "lý do");
                Sql.update(c,
                        "UPDATE service_requests SET status = ?, reject_reason = ?, "
                      + "updated_at = SYSDATETIME() WHERE request_id = ?",
                        to.name(), reason, requestId);
            } else if (to == RequestStatus.APPROVED) {
                Sql.update(c,
                        "UPDATE service_requests SET status = ?, approved_by = ?, "
                      + "approved_at = SYSDATETIME(), updated_at = SYSDATETIME() "
                      + "WHERE request_id = ?", to.name(), actor, requestId);
            } else {
                Sql.update(c,
                        "UPDATE service_requests SET status = ?, updated_at = SYSDATETIME() "
                      + "WHERE request_id = ?", to.name(), requestId);
            }

            logStatus(c, requestId, r.status, to, actor, reason);

            if (to == RequestStatus.APPROVED) {
                notifDao.pushToFamily(c, r.patientId, "Yêu cầu dịch vụ đã được duyệt",
                        r.serviceName + " từ " + Dates.fmtDate(r.startDate)
                                + " đến " + Dates.fmtDate(r.endDate),
                        NotificationDao.T_REQUEST_APPROVED, "REQUEST", requestId);
            } else if (to == RequestStatus.REJECTED) {
                notifDao.pushToFamily(c, r.patientId, "Yêu cầu dịch vụ bị từ chối",
                        "Lý do: " + reason,
                        NotificationDao.T_REQUEST_REJECTED, "REQUEST", requestId);
            }

            auditDao.log(c, actor,
                    to == RequestStatus.APPROVED ? AuditDao.APPROVE
                            : to == RequestStatus.REJECTED ? AuditDao.REJECT : AuditDao.UPDATE,
                    "SERVICE_REQUEST", requestId, "Chuyển sang " + to.name());
        });
    }

    private void logStatus(Connection c, long requestId, RequestStatus from, RequestStatus to,
                           long by, String note) throws SQLException {
        Sql.update(c,
                "INSERT INTO service_request_status_history (request_id, from_status, to_status, "
              + "changed_by, note) VALUES (?, ?, ?, ?, ?)",
                requestId, from == null ? null : from.name(), to.name(), by, note);
    }

    public long createCarePlan(long requestId, LocalDate from, LocalDate to, String goal,
                               List<PlanTask> tasks) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.dateRange(from, to);
        Validate.maxLength(goal, 1000, "mục tiêu chăm sóc");

        if (tasks == null || tasks.isEmpty()) {
            throw Validate.business("Kế hoạch phải có ít nhất một công việc. "
                    + "Không có công việc thì người chăm sóc không biết phải làm gì.");
        }

        return Tx.write(c -> {
            ServiceRequest r = byIdInternal(c, requestId);
            if (r.status != RequestStatus.APPROVED && r.status != RequestStatus.SCHEDULED) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Chỉ lập kế hoạch cho yêu cầu đã được duyệt. "
                      + "Trạng thái hiện tại: " + r.status.label() + ".");
            }
            if (from.isBefore(r.startDate) || to.isAfter(r.endDate)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Thời hạn kế hoạch phải nằm trong thời hạn của yêu cầu ("
                      + Dates.fmtDate(r.startDate) + " – " + Dates.fmtDate(r.endDate) + ").");
            }

            long version = Sql.queryLong(c,
                    "SELECT ISNULL(MAX(version_no), 0) + 1 FROM care_plans WHERE request_id = ?",
                    requestId);
            Sql.update(c,
                    "UPDATE care_plans SET status = 'SUPERSEDED' "
                  + "WHERE request_id = ? AND status = 'ACTIVE'", requestId);

            long planId = Sql.insert(c,
                    "INSERT INTO care_plans (request_id, patient_id, version_no, effective_from, "
                  + "effective_to, goal, status, created_by) "
                  + "VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE', ?)",
                    requestId, r.patientId, (int) version, from, to, goal, actor);

            int order = 1;
            for (PlanTask t : tasks) {
                String name = Validate.requiredMax(t.taskName, 150, "tên công việc");
                Sql.update(c,
                        "INSERT INTO care_plan_tasks (care_plan_id, task_name, description, "
                      + "is_mandatory, display_order) VALUES (?, ?, ?, ?, ?)",
                        planId, name, t.description, t.mandatory, order++);
            }

            if (r.status == RequestStatus.APPROVED) {
                Sql.update(c, "UPDATE service_requests SET status = 'SCHEDULED' "
                            + "WHERE request_id = ?", requestId);
                logStatus(c, requestId, RequestStatus.APPROVED, RequestStatus.SCHEDULED,
                        actor, "Đã lập kế hoạch chăm sóc");
            }

            auditDao.log(c, actor, AuditDao.CREATE, "CARE_PLAN", planId,
                    "Tạo kế hoạch phiên bản " + version);
            return planId;
        });
    }

    public List<CarePlan> activePlans() {
        Session.requireCoordinator();
        return Tx.read(c -> Sql.query(c,
                "SELECT cp.care_plan_id, cp.request_id, cp.patient_id, p.full_name, "
              + "cp.version_no, cp.effective_from, cp.effective_to, cp.goal, cp.status, "
              + "sr.service_type_id, st.service_name "
              + "FROM care_plans cp "
              + "JOIN patients p ON p.patient_id = cp.patient_id "
              + "JOIN service_requests sr ON sr.request_id = cp.request_id "
              + "JOIN service_types st ON st.service_type_id = sr.service_type_id "
              + "WHERE cp.status = 'ACTIVE' ORDER BY p.full_name",
                rs -> {
                    CarePlan p = new CarePlan();
                    p.carePlanId = rs.getLong("care_plan_id");
                    p.requestId = rs.getLong("request_id");
                    p.patientId = rs.getLong("patient_id");
                    p.patientName = rs.getString("full_name");
                    p.versionNo = rs.getInt("version_no");
                    p.effectiveFrom = Dates.toDate(rs.getDate("effective_from"));
                    p.effectiveTo = Dates.toDate(rs.getDate("effective_to"));
                    p.goal = rs.getString("goal");
                    p.status = rs.getString("status");
                    p.serviceTypeId = rs.getInt("service_type_id");
                    p.serviceName = rs.getString("service_name");
                    return p;
                }));
    }

    public List<PlanTask> planTasks(long carePlanId) {
        return Tx.read(c -> Sql.query(c,
                "SELECT plan_task_id, care_plan_id, task_name, description, is_mandatory, "
              + "display_order FROM care_plan_tasks WHERE care_plan_id = ? "
              + "ORDER BY display_order",
                rs -> {
                    PlanTask t = new PlanTask();
                    t.planTaskId = rs.getLong("plan_task_id");
                    t.carePlanId = rs.getLong("care_plan_id");
                    t.taskName = rs.getString("task_name");
                    t.description = rs.getString("description");
                    t.mandatory = rs.getInt("is_mandatory") == 1;
                    t.displayOrder = rs.getInt("display_order");
                    return t;
                }, carePlanId));
    }

    public int countPending() {
        long n = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM service_requests WHERE status IN ('PENDING', 'ASSESSING')"));
        return (int) n;
    }

    static ServiceRequest map(ResultSet rs) throws SQLException {
        ServiceRequest r = new ServiceRequest();
        r.requestId = rs.getLong("request_id");
        r.requestCode = rs.getString("request_code");
        r.patientId = rs.getLong("patient_id");
        r.patientName = rs.getString("patient_name");
        r.serviceTypeId = rs.getInt("service_type_id");
        r.serviceName = rs.getString("service_name");
        r.requestedBy = rs.getLong("requested_by");
        r.startDate = Dates.toDate(rs.getDate("start_date"));
        r.endDate = Dates.toDate(rs.getDate("end_date"));
        r.hoursPerDay = rs.getBigDecimal("hours_per_day");
        r.agreedHourlyRate = rs.getBigDecimal("agreed_hourly_rate");
        r.status = RequestStatus.from(rs.getString("status"));
        long ab = rs.getLong("approved_by");
        r.approvedBy = rs.wasNull() ? null : ab;
        r.approvedAt = Dates.toDateTime(rs.getTimestamp("approved_at"));
        r.rejectReason = rs.getString("reject_reason");
        r.note = rs.getString("note");
        r.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        return r;
    }

    @SuppressWarnings("unused")
    private static List<String> keepImport() {
        return new ArrayList<>();
    }
}
