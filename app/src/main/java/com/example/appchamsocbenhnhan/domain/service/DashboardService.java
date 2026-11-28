package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.dao.CaregiverDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import java.time.LocalDate;
import java.util.List;

public class DashboardService {

    public static final int XEM_TRUOC_HOM_NAY = 20;

    private final ShiftDao shiftDao = new ShiftDao();
    private final CaregiverDao caregiverDao = new CaregiverDao();

    public static class Summary {
        public int unassignedShifts;
        public int pendingRequests;
        public int openIncidents;
        public int criticalIncidents;
        public int rejectedShifts;
        public int expiringCertificates;
        public int availableCaregivers;
        public int shiftsToday;
        public int stuckInProgress;

        public boolean hasUrgent() {
            return criticalIncidents > 0 || unassignedShifts > 0 || stuckInProgress > 0;
        }
    }

    public Summary summary() {
        Session.requireCoordinator();
        LocalDate today = LocalDate.now();

        return Tx.read(c -> Sql.queryOne(c,
                "SELECT "
              + "  (SELECT COUNT(*) FROM shifts s "
              + "    WHERE s.status = 'CREATED' AND s.start_datetime >= ? "
              + "      AND NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "                       WHERE a.shift_id = s.shift_id AND a.is_active = 1)), "
              + "  (SELECT COUNT(*) FROM service_requests "
              + "    WHERE status IN ('PENDING', 'ASSESSING')), "
              + "  (SELECT COUNT(*) FROM incidents "
              + "    WHERE status IN ('OPEN', 'INVESTIGATING')), "
              + "  (SELECT COUNT(*) FROM incidents "
              + "    WHERE status IN ('OPEN', 'INVESTIGATING') AND severity = 'CRITICAL'), "

              + "  (SELECT COUNT(DISTINCT s.shift_id) FROM shifts s "
              + "     JOIN shift_assignments a ON a.shift_id = s.shift_id "
              + "    WHERE a.status = 'REJECTED' AND s.status = 'CREATED' "
              + "      AND s.start_datetime > SYSDATETIME()), "
              + "  (SELECT COUNT(*) FROM caregiver_certificates "
              + "    WHERE expiry_date IS NOT NULL "
              + "      AND expiry_date BETWEEN CAST(SYSDATETIME() AS DATE) "
              + "                          AND DATEADD(DAY, ?, CAST(SYSDATETIME() AS DATE))), "
              + "  (SELECT COUNT(*) FROM caregivers WHERE status = 'AVAILABLE'), "
              + "  (SELECT COUNT(*) FROM shifts WHERE start_datetime >= ? "
              + "      AND start_datetime <= ? AND status <> 'CANCELLED'), "

              + "  (SELECT COUNT(*) FROM shifts s "
              + "     JOIN shift_executions e ON e.shift_id = s.shift_id "
              + "    WHERE s.status = 'IN_PROGRESS' "
              + "      AND DATEDIFF(HOUR, e.check_in_at, SYSDATETIME()) > ?)",
                rs -> {
                    Summary s = new Summary();
                    s.unassignedShifts = rs.getInt(1);
                    s.pendingRequests = rs.getInt(2);
                    s.openIncidents = rs.getInt(3);
                    s.criticalIncidents = rs.getInt(4);
                    s.rejectedShifts = rs.getInt(5);
                    s.expiringCertificates = rs.getInt(6);
                    s.availableCaregivers = rs.getInt(7);
                    s.shiftsToday = rs.getInt(8);
                    s.stuckInProgress = rs.getInt(9);
                    return s;
                },
                Dates.startOfDay(today),
                Rules.CERT_EXPIRY_WARNING_DAYS,
                Dates.startOfDay(today), Dates.endOfDay(today),
                Rules.SHIFT_MAX_REASONABLE_HOURS));
    }

    public List<Shift> todaySchedule() {
        Session.requireCoordinator();

        return Tx.read(c -> shiftDao.byDay(c, LocalDate.now(), false, XEM_TRUOC_HOM_NAY));
    }

    public List<Shift> stuckShifts() {
        Session.requireCoordinator();
        return Tx.read(c -> shiftDao.findStuckInProgress(c, Rules.SHIFT_MAX_REASONABLE_HOURS));
    }
}
