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
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Incident;
import com.example.appchamsocbenhnhan.data.model.IncidentUpdate;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.IncidentType;
import com.example.appchamsocbenhnhan.domain.model.Severity;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class IncidentService {

    private final ShiftDao shiftDao = new ShiftDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();

    private static final String COLS =
            "i.incident_id, i.incident_code, i.patient_id, p.full_name AS patient_name, "
          + "i.shift_id, i.reported_by, ru.full_name AS reporter_name, i.incident_type, "
          + "i.severity, i.occurred_at, i.description, i.status, i.assigned_to, "
          + "au.full_name AS assignee_name, i.resolution, i.resolved_at, i.closed_at, "
          + "i.created_at, "
          + "(SELECT COUNT(*) FROM incident_attachments ia "
          + " WHERE ia.incident_id = i.incident_id) AS attachment_count";

    private static final String FROM =
            " FROM incidents i "
          + " JOIN patients p ON p.patient_id = i.patient_id "
          + " JOIN users ru ON ru.user_id = i.reported_by "
          + " LEFT JOIN users au ON au.user_id = i.assigned_to ";

    public long report(long patientId, Long shiftId, IncidentType type, Severity severity,
                       LocalDateTime occurredAt, String description) {
        long actor = Session.userId();
        Validate.notNull(type, "loại sự cố");
        Validate.notNull(severity, "mức độ nghiêm trọng");
        Validate.notNull(occurredAt, "thời điểm xảy ra");
        String desc = Validate.requiredMax(description, 1000, "mô tả diễn biến");

        LocalDateTime now = ServerClock.now();
        if (occurredAt.isAfter(now.plusSeconds(Rules.CLOCK_TOLERANCE_SECONDS))) {
            throw Validate.error("Thời điểm xảy ra không thể ở tương lai.");
        }
        if (occurredAt.isBefore(now.minusDays(Rules.INCIDENT_MAX_BACKDATE_DAYS))) {
            throw Validate.error("Chỉ báo được sự cố xảy ra trong vòng "
                    + Rules.INCIDENT_MAX_BACKDATE_DAYS + " ngày gần đây. "
                    + "Sự cố cũ hơn cần điều phối viên nhập trực tiếp.");
        }

        return Tx.write(c -> {

            if (Session.user().isCaregiver() && !Session.user().isCoordinator()
                    && !Session.user().isAdmin()) {
                long cg = Session.caregiverId();
                boolean related = Sql.queryLong(c,
                        "SELECT COUNT(*) FROM shifts s "
                      + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
                      + "WHERE s.patient_id = ? AND a.caregiver_id = ?",
                        patientId, cg) > 0;
                if (!related) {
                    throw new AppException(ErrorCode.PERMISSION,
                            "Bạn chưa từng phụ trách người bệnh này nên không báo cáo được.");
                }
            }

            String code = com.example.appchamsocbenhnhan.data.dao.LookupDao.nextCode(
                    c, "incidents", "incident_code", "SC", 6);

            long id = Sql.insert(c,
                    "INSERT INTO incidents (incident_code, patient_id, shift_id, reported_by, "
                  + "incident_type, severity, occurred_at, description, status) "
                  + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'OPEN')",
                    code, patientId, shiftId, actor, type.name(), severity.name(),
                    occurredAt, desc);

            Sql.update(c,
                    "INSERT INTO incident_updates (incident_id, from_status, to_status, "
                  + "action_note, updated_by) VALUES (?, NULL, 'OPEN', ?, ?)",
                    id, "Tiếp nhận báo cáo sự cố", actor);

            String patientName = Sql.queryOne(c,
                    "SELECT full_name FROM patients WHERE patient_id = ?",
                    rs -> rs.getString(1), patientId);

            if (severity.isUrgent()) {
                notifDao.pushToCoordinators(c,
                        "Sự cố mức " + severity.label() + " cần xử lý ngay",
                        patientName + " · " + type.label() + " lúc "
                                + Dates.fmtDateTime(occurredAt),
                        NotificationDao.T_INCIDENT, "INCIDENT", id);
            }
            notifDao.pushToFamily(c, patientId,
                    "Có sự cố được ghi nhận",
                    type.label() + " lúc " + Dates.fmtDateTime(occurredAt)
                            + ". Mức độ: " + severity.label() + ".",
                    NotificationDao.T_INCIDENT, "INCIDENT", id);

            auditDao.log(c, actor, AuditDao.CREATE, "INCIDENT", id,
                    "Báo sự cố " + code + " mức " + severity.name());
            return id;
        });
    }

    public void takeOwnership(long incidentId) {
        Session.requireCoordinator();
        long actor = Session.userId();

        Tx.writeVoid(c -> {
            Incident i = byIdInternal(c, incidentId);
            if (!i.status.isOpen()) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Sự cố đã ở trạng thái " + i.status.label() + ".");
            }
            Sql.update(c, "UPDATE incidents SET assigned_to = ?, status = 'INVESTIGATING' "
                        + "WHERE incident_id = ?", actor, incidentId);
            addUpdate(c, incidentId, i.status, IncidentStatus.INVESTIGATING,
                    "Tiếp nhận xử lý", actor);
            auditDao.log(c, actor, AuditDao.UPDATE, "INCIDENT", incidentId, "Nhận xử lý sự cố");
        });
    }

    public void changeStatus(long incidentId, IncidentStatus to, String note) {
        Session.requireCoordinator();
        long actor = Session.userId();
        Validate.notNull(to, "trạng thái mới");

        Tx.writeVoid(c -> {
            Incident i = byIdInternal(c, incidentId);

            if (!i.status.canMoveTo(to)) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Không chuyển được từ " + i.status.label() + " sang " + to.label()
                      + ". Sự cố đã đóng thì không mở lại; nếu cần theo dõi tiếp "
                      + "hãy tạo sự cố mới.");
            }

            String text = note;
            if (to.requiresResolution()) {
                text = Validate.requiredMax(note, 1000, "kết quả xử lý");
                Sql.update(c,
                        "UPDATE incidents SET status = ?, resolution = ?, "
                      + "resolved_at = CASE WHEN ? = 'RESOLVED' THEN SYSDATETIME() "
                      + "                   ELSE resolved_at END, "
                      + "closed_at = CASE WHEN ? = 'CLOSED' THEN SYSDATETIME() "
                      + "                 ELSE closed_at END "
                      + "WHERE incident_id = ?",
                        to.name(), text, to.name(), to.name(), incidentId);
            } else {
                text = Validate.requiredMax(note, 1000, "ghi chú diễn tiến");
                Sql.update(c, "UPDATE incidents SET status = ? WHERE incident_id = ?",
                        to.name(), incidentId);
            }

            addUpdate(c, incidentId, i.status, to, text, actor);

            if (to == IncidentStatus.RESOLVED) {
                notifDao.pushToFamily(c, i.patientId, "Sự cố đã được xử lý",
                        i.type.label() + " ngày " + Dates.fmtDate(i.occurredAt.toLocalDate())
                                + " đã xử lý xong.",
                        NotificationDao.T_INCIDENT, "INCIDENT", incidentId);
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "INCIDENT", incidentId,
                    "Chuyển sang " + to.name());
        });
    }

    private void addUpdate(Connection c, long incidentId, IncidentStatus from,
                           IncidentStatus to, String note, long by) throws SQLException {
        Sql.update(c,
                "INSERT INTO incident_updates (incident_id, from_status, to_status, "
              + "action_note, updated_by) VALUES (?, ?, ?, ?, ?)",
                incidentId, from == null ? null : from.name(), to.name(), note, by);
    }

    public List<Incident> list(IncidentStatus status, Severity minSeverity, int limit) {
        return list(status, minSeverity, limit, true);
    }

    public List<Incident> list(IncidentStatus status, Severity minSeverity, int limit,
                               boolean chiDangMo) {
        Session.requireCoordinator();
        return Tx.read(c -> {
            StringBuilder sb = new StringBuilder("SELECT TOP (?) " + COLS + FROM + "WHERE 1 = 1");
            List<Object> args = new ArrayList<>();
            args.add(limit);
            if (status != null) {
                sb.append(" AND i.status = ?");
                args.add(status.name());
            } else if (chiDangMo) {
                sb.append(" AND i.status IN ('OPEN', 'INVESTIGATING')");
            }
            if (minSeverity != null) {
                sb.append(" AND i.severity = ?");
                args.add(minSeverity.name());
            }
            sb.append(" ORDER BY CASE i.severity WHEN 'CRITICAL' THEN 0 WHEN 'HIGH' THEN 1 "
                    + "WHEN 'MEDIUM' THEN 2 ELSE 3 END, i.occurred_at DESC");
            return Sql.query(c, sb.toString(), IncidentService::map, args.toArray());
        });
    }

    public List<Incident> forPatient(long patientId, int limit) {
        return Tx.read(c -> {
            Access.requirePatient(c, patientId);
            return Sql.query(c,
                "SELECT TOP (?) " + COLS + FROM + "WHERE i.patient_id = ? "
              + "ORDER BY i.occurred_at DESC",
                IncidentService::map, limit, patientId);
        });
    }

    public Incident byId(long incidentId) {
        return Tx.read(c -> {
            Incident i = byIdInternal(c, incidentId);
            if (i.reportedBy != Session.userId()) {
                Access.requirePatient(c, i.patientId);
            }
            return i;
        });
    }

    public List<IncidentUpdate> timeline(long incidentId) {
        return Tx.read(c -> {
            Incident i = byIdInternal(c, incidentId);
            if (i.reportedBy != Session.userId()) {
                Access.requirePatient(c, i.patientId);
            }
            return Sql.query(c,
                "SELECT u.update_id, u.incident_id, u.from_status, u.to_status, u.action_note, "
              + "u.updated_by, s.full_name, u.updated_at "
              + "FROM incident_updates u JOIN users s ON s.user_id = u.updated_by "
              + "WHERE u.incident_id = ? ORDER BY u.updated_at",
                rs -> {
                    IncidentUpdate u = new IncidentUpdate();
                    u.updateId = rs.getLong("update_id");
                    u.incidentId = rs.getLong("incident_id");
                    u.fromStatus = IncidentStatus.from(rs.getString("from_status"));
                    u.toStatus = IncidentStatus.from(rs.getString("to_status"));
                    u.actionNote = rs.getString("action_note");
                    u.updatedBy = rs.getLong("updated_by");
                    u.updatedByName = rs.getString("full_name");
                    u.updatedAt = Dates.toDateTime(rs.getTimestamp("updated_at"));
                    return u;
                }, incidentId);
        });
    }

    private Incident byIdInternal(Connection c, long incidentId) throws SQLException {
        Incident i = Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE i.incident_id = ?",
                IncidentService::map, incidentId);
        if (i == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Sự cố không tồn tại.");
        }
        return i;
    }

    public int countOpen() {
        long n = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM incidents WHERE status IN ('OPEN', 'INVESTIGATING')"));
        return (int) n;
    }

    static Incident map(ResultSet rs) throws SQLException {
        Incident i = new Incident();
        i.incidentId = rs.getLong("incident_id");
        i.incidentCode = rs.getString("incident_code");
        i.patientId = rs.getLong("patient_id");
        i.patientName = rs.getString("patient_name");
        long sid = rs.getLong("shift_id");
        i.shiftId = rs.wasNull() ? null : sid;
        i.reportedBy = rs.getLong("reported_by");
        i.reporterName = rs.getString("reporter_name");
        i.type = IncidentType.from(rs.getString("incident_type"));
        i.severity = Severity.from(rs.getString("severity"));
        i.occurredAt = Dates.toDateTime(rs.getTimestamp("occurred_at"));
        i.description = rs.getString("description");
        i.status = IncidentStatus.from(rs.getString("status"));
        long aid = rs.getLong("assigned_to");
        i.assignedTo = rs.wasNull() ? null : aid;
        i.assigneeName = rs.getString("assignee_name");
        i.resolution = rs.getString("resolution");
        i.resolvedAt = Dates.toDateTime(rs.getTimestamp("resolved_at"));
        i.closedAt = Dates.toDateTime(rs.getTimestamp("closed_at"));
        i.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        i.attachmentCount = rs.getInt("attachment_count");
        return i;
    }

    @SuppressWarnings("unused")
    private Shift keepImport() {
        return null;
    }
}
