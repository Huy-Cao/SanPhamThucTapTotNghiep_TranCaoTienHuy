package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.dao.VitalDao;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.model.VitalSource;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

public class VitalService {

    private final VitalDao dao = new VitalDao();
    private final ShiftDao shiftDao = new ShiftDao();
    private final NotificationDao notifDao = new NotificationDao();
    private final AuditDao auditDao = new AuditDao();

    public long record(long shiftId, VitalMeasurement m) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();

        Validate.notNull(m, "chỉ số đo");
        if (m.isEmpty()) {
            throw Validate.error("Phải nhập ít nhất một chỉ số. "
                    + "Bản ghi rỗng chỉ làm nhiễu lịch sử của người bệnh.");
        }
        validatePhysiology(m);
        m.note = Validate.maxLength(Validate.clean(m.note), 500, "ghi chú lần đo");
        m.deviceModel = Validate.maxLength(Validate.clean(m.deviceModel), 100, "tên máy đo");
        m.deviceId = Validate.maxLength(Validate.clean(m.deviceId), 100, "mã máy đo");

        if (m.source == null) {
            m.source = VitalSource.MANUAL;
        }
        if (m.source == VitalSource.DEVICE
                && (m.deviceModel == null || m.deviceModel.trim().isEmpty())) {
            throw Validate.error("Số đo từ thiết bị phải kèm tên máy. "
                    + "Nếu về sau máy này bị phát hiện đo sai, tên máy là thứ duy nhất "
                    + "cho phép tìm lại đúng những lần đo bị ảnh hưởng.");
        }

        return Tx.write(c -> {
            Shift s = requireOwnRunningShift(c, shiftId, cg);

            LocalDateTime now = ServerClock.now(c);
            if (m.measuredAt == null) {
                m.measuredAt = now;
            }
            if (m.measuredAt.isAfter(now.plusSeconds(Rules.CLOCK_TOLERANCE_SECONDS))) {
                throw new AppException(ErrorCode.VALIDATION,
                        "Thời điểm đo không được ở tương lai.");
            }
            long ageMinutes = Duration.between(m.measuredAt, now).toMinutes();
            if (m.source == VitalSource.DEVICE
                    && ageMinutes > Rules.DEVICE_READING_MAX_AGE_MINUTES) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Số đo này của " + Dates.fmtDateTime(m.measuredAt)
                      + ", cách đây " + (ageMinutes / 60) + " giờ. Máy đo thường giữ lại "
                      + "vài lần đo cũ trong bộ nhớ; hãy chọn đúng lần đo vừa thực hiện "
                      + "thay vì kéo toàn bộ về.");
            }

            if (s.checkInAt != null && m.measuredAt.isBefore(s.checkInAt.minusMinutes(15))) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Số đo lúc " + Dates.fmtTime(m.measuredAt)
                      + " nằm trước giờ bắt đầu ca nên không thuộc ca này.");
            }

            m.shiftId = shiftId;
            m.patientId = s.patientId;
            m.caregiverId = cg;
            m.abnormal = isAbnormal(m);

            long id = dao.insert(c, m);

            if (m.abnormal) {
                notifDao.pushToCoordinators(c,
                        "Chỉ số bất thường trong ca",
                        s.patientName + " · " + m.describe()
                                + " (" + m.source.label() + ", lúc "
                                + Dates.fmtTime(m.measuredAt) + ").",
                        NotificationDao.T_SHIFT_REPORT, "SHIFT", shiftId);
            }

            auditDao.log(c, actor, AuditDao.CREATE, "VITAL_READING", id,
                    "Ghi chỉ số (" + m.source.label() + "): " + m.describe());
            return id;
        });
    }

    public List<VitalMeasurement> forShift(long shiftId) {
        return Tx.read(c -> {
            if (!Session.user().isCoordinator() && !Session.user().isAdmin()) {
                requireOwnShift(c, shiftId, Session.caregiverId());
            }
            return dao.forShift(c, shiftId);
        });
    }

    public List<VitalMeasurement> recentForPatient(long patientId, int limit) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.recentForPatient(c, patientId, limit));
    }

    public void discard(long shiftId, long readingId, String reason) {
        Session.requireCaregiver();
        long cg = Session.caregiverId();
        long actor = Session.userId();
        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do gỡ");
        if (why.trim().length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do gỡ phải có ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự. Một con số đã đo mà biến mất "
                    + "không lời giải thích là khoảng trống không đối chiếu được.");
        }

        Tx.writeVoid(c -> {
            requireOwnRunningShift(c, shiftId, cg);
            if (dao.deactivate(c, readingId, shiftId) == 0) {
                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Không tìm thấy lần đo này trong ca, hoặc nó đã được gỡ trước đó.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "VITAL_READING", readingId,
                    "Gỡ lần đo khỏi hồ sơ. Lý do: " + why);
        });
    }

    private void validatePhysiology(VitalMeasurement m) {
        if (m.systolic != null && (m.systolic < 50 || m.systolic > 300)) {
            throw Validate.error("Huyết áp tâm thu phải trong khoảng 50 đến 300 mmHg.");
        }
        if (m.diastolic != null && (m.diastolic < 30 || m.diastolic > 200)) {
            throw Validate.error("Huyết áp tâm trương phải trong khoảng 30 đến 200 mmHg.");
        }
        if (m.systolic != null && m.diastolic != null && m.systolic <= m.diastolic) {
            throw Validate.error("Huyết áp tâm thu phải cao hơn tâm trương. "
                    + "Có thể bạn đã nhập ngược hai số.");
        }
        if (m.pulse != null && (m.pulse < 20 || m.pulse > 250)) {
            throw Validate.error("Mạch phải trong khoảng 20 đến 250 lần một phút.");
        }
        if (m.temperature != null
                && (m.temperature.compareTo(new BigDecimal("30.0")) < 0
                 || m.temperature.compareTo(new BigDecimal("45.0")) > 0)) {
            throw Validate.error("Nhiệt độ phải trong khoảng 30 đến 45 độ C.");
        }
        if (m.spo2 != null && (m.spo2 < 50 || m.spo2 > 100)) {
            throw Validate.error("Nồng độ oxy phải trong khoảng 50 đến 100 phần trăm.");
        }
        if (m.weightKg != null
                && (m.weightKg.compareTo(new BigDecimal("2.0")) < 0
                 || m.weightKg.compareTo(new BigDecimal("400.0")) > 0)) {
            throw Validate.error("Cân nặng phải trong khoảng 2 đến 400 kg.");
        }
    }

    public static boolean isAbnormal(VitalMeasurement m) {
        if (m.systolic != null
                && (m.systolic >= Rules.SBP_URGENT_HIGH || m.systolic <= Rules.SBP_URGENT_LOW)) {
            return true;
        }
        if (m.pulse != null
                && (m.pulse >= Rules.PULSE_HIGH || m.pulse <= Rules.PULSE_LOW)) {
            return true;
        }
        if (m.temperature != null
                && m.temperature.doubleValue() >= Rules.TEMP_FEVER) {
            return true;
        }

        return m.spo2 != null && m.spo2 < 92;
    }

    private Shift requireOwnShift(Connection c, long shiftId, long cg) throws SQLException {
        Shift s = shiftDao.byId(c, shiftId);
        if (s == null) {
            throw new AppException(ErrorCode.BUSINESS_RULE, "Ca chăm sóc không tồn tại.");
        }
        if (s.caregiverId == null || s.caregiverId != cg) {
            throw new AppException(ErrorCode.PERMISSION, "Bạn không phụ trách ca này.");
        }
        return s;
    }

    private Shift requireOwnRunningShift(Connection c, long shiftId, long cg)
            throws SQLException {
        Shift s = requireOwnShift(c, shiftId, cg);
        if (s.status != ShiftStatus.IN_PROGRESS) {
            throw new AppException(ErrorCode.BUSINESS_RULE,
                    "Ca đang ở trạng thái “" + s.status.label()
                  + "” nên chưa ghi chỉ số được. Hãy bấm bắt đầu ca trước.");
        }
        return s;
    }
}
