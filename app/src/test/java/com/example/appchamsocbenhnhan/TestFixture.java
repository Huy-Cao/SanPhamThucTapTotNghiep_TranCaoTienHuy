package com.example.appchamsocbenhnhan;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.dao.AuthDao;
import com.example.appchamsocbenhnhan.data.model.SessionUser;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class TestFixture {

    public static final String PATIENT_CODE = "BNTEST01";

    public static final String PATIENT_CODE_2 = "BNTEST02";

    public static final int TEST_YEAR = 2027;

    public static final LocalDate PLAN_FAR_END = LocalDate.of(2099, 12, 31);

    private TestFixture() {
    }

    public static SessionUser loginAs(String username) {
        TestDb.resetLoginState(username);
        SessionUser u = new AuthDao().login(username, TestDb.SEED_PASSWORD);
        Session.set(u);
        return u;
    }

    public static void loginCoordinator() {
        loginAs("dieuphoi1");
    }

    public static void loginCaregiverAn() {
        loginAs("cg_an");
    }

    public static void loginCaregiverBinh() {
        loginAs("cg_binh");
    }

    public static void rewindCheckIn(long shiftId, int minutes) {
        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE shift_executions SET check_in_at = DATEADD(MINUTE, ?, check_in_at) "
              + "WHERE shift_id = ?", -minutes, shiftId));
    }

    public static void clearSchedulingExtras(long patientId, long... caregiverIds) {
        Tx.writeVoid(c -> {
            long actor = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");

            for (long cg : caregiverIds) {
                Sql.update(c,
                        "UPDATE leave_requests SET status = 'CANCELLED', decided_by = ?, "
                      + "decided_at = SYSDATETIME(), decision_note = N'Dọn dữ liệu kiểm thử' "
                      + "WHERE caregiver_id = ? AND status IN ('PENDING','APPROVED')",
                        actor, cg);

                Sql.update(c,
                        "UPDATE shift_claims SET status = 'WITHDRAWN' "
                      + "WHERE caregiver_id = ? AND status = 'PENDING'", cg);

                Sql.update(c,
                        "UPDATE caregiver_availability SET effective_to = "
                      + "CASE WHEN effective_from > CAST(SYSDATETIME() AS DATE) "
                      + "     THEN effective_from ELSE CAST(SYSDATETIME() AS DATE) END, "
                      + "closed_by = ?, closed_at = SYSDATETIME() "
                      + "WHERE caregiver_id = ? AND effective_to IS NULL", actor, cg);

                Sql.update(c,
                        "UPDATE shift_assignments SET is_active = 0, status = 'CANCELLED' "
                      + "WHERE caregiver_id = ? AND is_active = 1 "
                      + "AND status IN ('PENDING','ACCEPTED') "
                      + "AND shift_id IN (SELECT shift_id FROM shifts "
                      + "     WHERE patient_id = ? AND status IN ('ASSIGNED','ACCEPTED','IN_PROGRESS'))",
                        cg, patientId);
            }

            Sql.update(c,
                    "UPDATE patient_caregiver_preference SET is_active = 0, revoked_by = ?, "
                  + "revoked_at = SYSDATETIME(), revoke_reason = N'Dọn dữ liệu kiểm thử' "
                  + "WHERE patient_id = ? AND is_active = 1", actor, patientId);

            Sql.update(c,
                    "UPDATE shifts SET status = 'CANCELLED', "
                  + "cancel_reason = N'Dọn dữ liệu kiểm thử' "
                  + "WHERE patient_id = ? AND status IN ('ASSIGNED','ACCEPTED','IN_PROGRESS') "
                  + "AND NOT EXISTS (SELECT 1 FROM shift_assignments a "
                  + "     WHERE a.shift_id = shifts.shift_id AND a.is_active = 1)", patientId);
        });
    }

    public static void goCaCuaNguoiTrongKhoang(long caregiverId, LocalDate tu, LocalDate den) {
        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE a SET a.is_active = 0, a.status = 'CANCELLED' "
              + "FROM shift_assignments a "
              + "JOIN shifts s ON s.shift_id = a.shift_id "
              + "WHERE a.caregiver_id = ? AND a.is_active = 1 "
              + "AND a.status IN ('PENDING','ACCEPTED') "
              + "AND CAST(s.start_datetime AS DATE) BETWEEN ? AND ?",
                caregiverId, Dates.toSql(tu), Dates.toSql(den)));
    }

    public static void ensureElderlyCareSkills(long caregiverId) {
        Tx.writeVoid(c -> Sql.update(c,
                "INSERT INTO caregiver_skills (caregiver_id, skill_id, proficiency) "
              + "SELECT ?, r.skill_id, 'INTERMEDIATE' "
              + "FROM service_type_required_skills r "
              + "JOIN service_types t ON t.service_type_id = r.service_type_id "
              + "WHERE t.service_code = 'ELDERLY_CARE' "
              + "AND NOT EXISTS (SELECT 1 FROM caregiver_skills k "
              + "     WHERE k.caregiver_id = ? AND k.skill_id = r.skill_id)",
                caregiverId, caregiverId));
    }

    public static long ensureSecondPatient() {
        return Tx.write(c -> {
            long id = Sql.queryLong(c,
                    "SELECT ISNULL(MAX(patient_id), 0) FROM patients WHERE patient_code = ?",
                    PATIENT_CODE_2);
            if (id > 0) {
                return id;
            }
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            return Sql.insert(c,
                    "INSERT INTO patients (patient_code, full_name, date_of_birth, gender, "
                  + "phone, address_line, status, created_by) "
                  + "VALUES (?, N'Người bệnh kiểm thử hai', '1948-05-05', 'FEMALE', "
                  + "'0900000998', N'Địa chỉ kiểm thử hai', 'ACTIVE', ?)",
                    PATIENT_CODE_2, coordinator);
        });
    }

    public static long ensureSecondCarePlan() {
        long patientId = ensureSecondPatient();
        return Tx.write(c -> {
            Long existing = Sql.queryOne(c,
                    "SELECT TOP 1 care_plan_id FROM care_plans WHERE patient_id = ? "
                  + "AND status = 'ACTIVE' ORDER BY care_plan_id DESC",
                    rs -> rs.getLong(1), patientId);
            if (existing != null) {
                Sql.update(c, "UPDATE care_plans SET effective_to = ? WHERE care_plan_id = ?",
                        PLAN_FAR_END, existing);
                return existing;
            }
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            int serviceTypeId = (int) Sql.queryLong(c,
                    "SELECT service_type_id FROM service_types WHERE service_code = 'ELDERLY_CARE'");

            String code = "YCTEST2" + System.currentTimeMillis() % 100000;
            long requestId = Sql.insert(c,
                    "INSERT INTO service_requests (request_code, patient_id, service_type_id, "
                  + "requested_by, start_date, end_date, hours_per_day, agreed_hourly_rate, "
                  + "status, approved_by, approved_at) "
                  + "VALUES (?, ?, ?, ?, ?, ?, 4.0, 100000, 'SCHEDULED', ?, SYSDATETIME())",
                    code, patientId, serviceTypeId, coordinator,
                    LocalDate.of(TEST_YEAR, 1, 1), PLAN_FAR_END,
                    coordinator);

            return Sql.insert(c,
                    "INSERT INTO care_plans (request_id, patient_id, version_no, effective_from, "
                  + "effective_to, goal, status, created_by) "
                  + "VALUES (?, ?, 1, ?, ?, N'Kế hoạch kiểm thử hai', 'ACTIVE', ?)",
                    requestId, patientId, LocalDate.of(TEST_YEAR, 1, 1),
                    PLAN_FAR_END, coordinator);
        });
    }

    public static long newShiftForOtherPatientOn(LocalDate day, int startHour, int hours) {
        long planId = ensureSecondCarePlan();
        long patientId = ensureSecondPatient();
        LocalDateTime start = day.atTime(startHour, 0);
        LocalDateTime end = start.plusHours(hours);
        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            return Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, end_datetime, "
                  + "status, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?)",
                    planId, patientId, start, end, coordinator);
        });
    }

    public static long completedShift(long caregiverId, LocalDate day, int startHour,
                                      double schedHours, double actualHours,
                                      java.math.BigDecimal agreedRate) {
        long planId = ensureCarePlan();
        long patientId = ensurePatient();
        LocalDateTime start = day.atTime(startHour, 0);
        LocalDateTime end = start.plusMinutes((long) Math.round(schedHours * 60));
        LocalDateTime out = start.plusMinutes((long) Math.round(actualHours * 60));

        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");

            Sql.update(c,
                    "UPDATE shift_assignments SET is_active = 0, status = 'CANCELLED' "
                  + "WHERE caregiver_id = ? AND is_active = 1 "
                  + "AND status IN ('PENDING','ACCEPTED') "
                  + "AND start_datetime < ? AND ? < end_datetime",
                    caregiverId, end, start);
            long shiftId = Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, "
                  + "end_datetime, status, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?)",
                    planId, patientId, start, end, coordinator);
            long assignmentId = Sql.insert(c,
                    "INSERT INTO shift_assignments (shift_id, caregiver_id, assigned_by, "
                  + "agreed_rate, status, responded_at, is_active, start_datetime, "
                  + "end_datetime) VALUES (?, ?, ?, ?, 'ACCEPTED', SYSDATETIME(), 1, ?, ?)",
                    shiftId, caregiverId, coordinator, agreedRate, start, end);
            Sql.update(c,
                    "INSERT INTO shift_executions (shift_id, assignment_id, check_in_at, "
                  + "check_out_at) VALUES (?, ?, ?, ?)",
                    shiftId, assignmentId, start, out);
            Sql.update(c, "UPDATE shifts SET status = 'COMPLETED' WHERE shift_id = ?", shiftId);
            return shiftId;
        });
    }

    public static long completedShiftNoCheckout(long caregiverId, LocalDate day, int startHour,
                                                double schedHours,
                                                java.math.BigDecimal agreedRate) {
        long planId = ensureCarePlan();
        long patientId = ensurePatient();
        LocalDateTime start = day.atTime(startHour, 0);
        LocalDateTime end = start.plusMinutes((long) Math.round(schedHours * 60));

        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");

            Sql.update(c,
                    "UPDATE shift_assignments SET is_active = 0, status = 'CANCELLED' "
                  + "WHERE caregiver_id = ? AND is_active = 1 "
                  + "AND status IN ('PENDING','ACCEPTED') "
                  + "AND start_datetime < ? AND ? < end_datetime",
                    caregiverId, end, start);
            long shiftId = Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, "
                  + "end_datetime, status, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?)",
                    planId, patientId, start, end, coordinator);
            long assignmentId = Sql.insert(c,
                    "INSERT INTO shift_assignments (shift_id, caregiver_id, assigned_by, "
                  + "agreed_rate, status, responded_at, is_active, start_datetime, "
                  + "end_datetime) VALUES (?, ?, ?, ?, 'ACCEPTED', SYSDATETIME(), 1, ?, ?)",
                    shiftId, caregiverId, coordinator, agreedRate, start, end);
            Sql.update(c,
                    "INSERT INTO shift_executions (shift_id, assignment_id, check_in_at) "
                  + "VALUES (?, ?, ?)", shiftId, assignmentId, start);
            Sql.update(c, "UPDATE shifts SET status = 'COMPLETED' WHERE shift_id = ?", shiftId);
            return shiftId;
        });
    }

    public static long inProgressShift(long caregiverId, int minutesAgo, int durationHours) {
        long planId = ensureCarePlan();
        long patientId = ensurePatient();
        LocalDateTime start = LocalDateTime.now().minusMinutes(minutesAgo)
                .withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(durationHours);

        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");

            Sql.update(c,
                    "UPDATE shift_assignments SET is_active = 0, status = 'CANCELLED' "
                  + "WHERE caregiver_id = ? AND is_active = 1 "
                  + "AND status IN ('PENDING','ACCEPTED') "
                  + "AND start_datetime < ? AND ? < end_datetime",
                    caregiverId, end, start);
            long shiftId = Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, "
                  + "end_datetime, status, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?)",
                    planId, patientId, start, end, coordinator);
            long assignmentId = Sql.insert(c,
                    "INSERT INTO shift_assignments (shift_id, caregiver_id, assigned_by, "
                  + "agreed_rate, status, responded_at, is_active, start_datetime, "
                  + "end_datetime) VALUES (?, ?, ?, 100000, 'ACCEPTED', SYSDATETIME(), 1, ?, ?)",
                    shiftId, caregiverId, coordinator, start, end);
            Sql.update(c,
                    "INSERT INTO shift_executions (shift_id, assignment_id, check_in_at) "
                  + "VALUES (?, ?, ?)", shiftId, assignmentId, start);
            Sql.update(c, "UPDATE shifts SET status = 'IN_PROGRESS' WHERE shift_id = ?", shiftId);
            return shiftId;
        });
    }

    public static void clearPayrollAndMeds(long patientId, long... caregiverIds) {
        Tx.writeVoid(c -> {
            long actor = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            for (long cg : caregiverIds) {
                Sql.update(c,
                        "UPDATE timesheet_lines SET is_active = 0 WHERE is_active = 1 "
                      + "AND timesheet_id IN (SELECT timesheet_id FROM timesheets "
                      + "     WHERE caregiver_id = ?)", cg);
            }
            Sql.update(c,
                    "UPDATE invoice_lines SET is_active = 0 WHERE is_active = 1 "
                  + "AND invoice_id IN (SELECT invoice_id FROM invoices WHERE patient_id = ?)",
                    patientId);
            Sql.update(c,
                    "UPDATE invoices SET status = 'CANCELLED', cancelled_by = ?, "
                  + "cancelled_at = SYSDATETIME(), cancel_reason = N'Don du lieu kiem thu' "
                  + "WHERE patient_id = ? AND status IN ('DRAFT','ISSUED')", actor, patientId);
            Sql.update(c,
                    "UPDATE medications SET is_active = 0, stopped_by = ?, "
                  + "stopped_at = SYSDATETIME(), stop_reason = N'Don du lieu kiem thu' "
                  + "WHERE patient_id = ? AND is_active = 1", actor, patientId);
        });
    }

    private static LocalDate payrollWeekCursor;

    public static synchronized LocalDate nextPayrollWeek(int reserveWeeks) {
        long testPatient = ensurePatient();
        if (payrollWeekCursor == null) {
            LocalDate today = LocalDate.now();

            payrollWeekCursor = today.minusDays(today.getDayOfWeek().getValue() - 1L)
                    .minusWeeks(1);
        }
        for (int guard = 0; guard < 500; guard++) {
            payrollWeekCursor = payrollWeekCursor.minusWeeks(reserveWeeks);
            final LocalDate w = payrollWeekCursor;
            final LocalDate wEnd = w.plusWeeks(reserveWeeks);
            boolean used = Tx.read(c -> Sql.exists(c,
                    "SELECT 1 FROM timesheets WHERE period_start >= ? AND period_start < ?",
                    Dates.toSql(w), Dates.toSql(wEnd))
                 || Sql.exists(c,
                    "SELECT 1 FROM shifts WHERE patient_id = ? "
                  + "AND start_datetime >= ? AND start_datetime < ?",
                    testPatient, Dates.toSql(w), Dates.toSql(wEnd)));
            if (!used) {
                return w;
            }
        }
        throw new IllegalStateException(
                "Không còn tuần trống để dựng dữ liệu bảng công. "
              + "Bảng công đã chốt và ca đã hoàn thành KHÔNG xoá được — đó là chủ ý "
              + "của thiết kế, và bộ kiểm thử cũng chạy bằng chính tài khoản bị chặn "
              + "quyền xoá. Vì vậy mỗi lượt chạy chiếm thêm vài tuần vĩnh viễn, và "
              + "sau rất nhiều lượt thì vùng quét bị chiếm hết. "
              + "Cách xử lý: dựng lại HomeCareDB từ đầu bằng 12 tệp trong thư mục DB "
              + "theo đúng thứ tự 01 đến 12. Không nên nới vùng quét xuống trước năm "
              + "1900: ở đó một số ràng buộc ngày tháng không còn đúng như ý định ban đầu.");
    }

    public static void ensureFamilyLink(long patientId) {
        Tx.writeVoid(c -> {
            long famUser = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'nn_hoa'");
            boolean linked = Sql.exists(c,
                    "SELECT 1 FROM patient_contacts WHERE patient_id = ? AND user_id = ?",
                    patientId, famUser);
            if (!linked) {
                Sql.update(c,
                        "INSERT INTO patient_contacts (patient_id, user_id, full_name, "
                      + "relationship, phone, is_primary, can_view_care) "
                      + "VALUES (?, ?, N'Người nhà kiểm thử', 'DAUGHTER', '0900000997', 0, 1)",
                        patientId, famUser);
            } else {
                Sql.update(c,
                        "UPDATE patient_contacts SET can_view_care = 1 "
                      + "WHERE patient_id = ? AND user_id = ?", patientId, famUser);
            }
        });
    }

    public static void clearTemplatesRemindersFeedback(long patientId) {
        Tx.writeVoid(c -> {
            long actor = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            Sql.update(c,
                    "UPDATE note_templates SET is_active = 0, retired_by = ?, "
                  + "retired_at = SYSDATETIME(), retire_reason = N'Don du lieu kiem thu' "
                  + "WHERE is_active = 1 AND title LIKE N'KT %'", actor);

        });
    }

    public static long shiftAtOffset(long caregiverId, int minutesFromNow, int hours) {
        long planId = ensureCarePlan();
        long patientId = ensurePatient();
        LocalDateTime start = LocalDateTime.now().plusMinutes(minutesFromNow)
                .withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(hours);

        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            Sql.update(c,
                    "UPDATE shift_assignments SET is_active = 0, status = 'CANCELLED' "
                  + "WHERE caregiver_id = ? AND is_active = 1 "
                  + "AND status IN ('PENDING','ACCEPTED') "
                  + "AND start_datetime < ? AND ? < end_datetime",
                    caregiverId, end, start);
            return Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, "
                  + "end_datetime, status, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?)",
                    planId, patientId, start, end, coordinator);
        });
    }

    public static long freshPatientWithVitals(int[] systolics, int[] pulses,
                                              double[] temps) {
        int n = Math.max(systolics == null ? 0 : systolics.length,
                Math.max(pulses == null ? 0 : pulses.length,
                        temps == null ? 0 : temps.length));
        final long patientId = freshPatient();
        if (n == 0) {
            return patientId;
        }
        final long planId = freshCarePlanFor(patientId);
        final long cg = caregiverIdOf("cg_an");

        for (int i = 0; i < n; i++) {
            final int idx = i;
            final int daysAgo = n - i;
            Tx.writeVoid(c -> {
                long coordinator = Sql.queryLong(c,
                        "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
                LocalDateTime start = LocalDateTime.now().minusDays(daysAgo)
                        .withHour(8).withMinute(0).withSecond(0).withNano(0);
                long shiftId = Sql.insert(c,
                        "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, "
                      + "end_datetime, status, created_by) "
                      + "VALUES (?, ?, ?, ?, 'COMPLETED', ?)",
                        planId, patientId, start, start.plusHours(4), coordinator);
                Sql.update(c,
                        "INSERT INTO care_records (shift_id, caregiver_id, patient_id, "
                      + "condition_code, systolic_bp, diastolic_bp, pulse, temperature_c, "
                      + "note, recorded_at) VALUES (?, ?, ?, 'STABLE', ?, ?, ?, ?, "
                      + "N'Ban ghi kiem thu', ?)",
                        shiftId, cg, patientId,
                        systolics != null && idx < systolics.length ? systolics[idx] : null,
                        systolics != null && idx < systolics.length ? 80 : null,
                        pulses != null && idx < pulses.length ? pulses[idx] : null,
                        temps != null && idx < temps.length
                                ? java.math.BigDecimal.valueOf(temps[idx]) : null,
                        start.plusHours(1));
            });
        }
        return patientId;
    }

    public static long freshPatientWithFalls(int count) {
        final long patientId = freshPatient();
        for (int i = 0; i < count; i++) {
            final int daysAgo = i + 1;
            Tx.writeVoid(c -> {
                long reporter = Sql.queryLong(c,
                        "SELECT user_id FROM users WHERE username = 'cg_an'");

                String code = com.example.appchamsocbenhnhan.data.dao.LookupDao
                        .nextCode(c, "incidents", "incident_code", "SCKT", 8);
                Sql.update(c,
                        "INSERT INTO incidents (incident_code, patient_id, reported_by, "
                      + "incident_type, severity, occurred_at, description) "
                      + "VALUES (?, ?, ?, 'FALL', 'MEDIUM', DATEADD(DAY, ?, SYSDATETIME()), "
                      + "N'Su co kiem thu')",
                        code, patientId, reporter, -daysAgo);
            });
        }
        return patientId;
    }

    public static long freshPatient() {
        RuntimeException cuoiCung = null;
        for (int lan = 0; lan < 5; lan++) {
            try {
                return insertFreshPatient();
            } catch (RuntimeException e) {
                cuoiCung = e;
            }
        }
        throw cuoiCung;
    }

    private static long insertFreshPatient() {
        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            String code = "BNPT" + Long.toString(
                    Math.abs(java.util.concurrent.ThreadLocalRandom.current().nextLong()),
                    36).toUpperCase(java.util.Locale.ROOT);
            if (code.length() > 20) {
                code = code.substring(0, 20);
            }
            return Sql.insert(c,
                    "INSERT INTO patients (patient_code, full_name, date_of_birth, gender, "
                  + "phone, address_line, status, created_by) "

                  + "VALUES (?, N'Người bệnh phân tích', '1962-06-06', 'FEMALE', "
                  + "'0900000996', N'Địa chỉ kiểm thử phân tích', 'ACTIVE', ?)",
                    code, coordinator);
        });
    }

    public static long freshCarePlanFor(long patientId) {
        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            int serviceTypeId = (int) Sql.queryLong(c,
                    "SELECT service_type_id FROM service_types WHERE service_code = 'ELDERLY_CARE'");

            String code = com.example.appchamsocbenhnhan.data.dao.LookupDao
                    .nextCode(c, "service_requests", "request_code", "YCPT", 6);
            long requestId = Sql.insert(c,
                    "INSERT INTO service_requests (request_code, patient_id, service_type_id, "
                  + "requested_by, start_date, end_date, hours_per_day, agreed_hourly_rate, "
                  + "status, approved_by, approved_at) "
                  + "VALUES (?, ?, ?, ?, ?, ?, 4.0, 100000, 'SCHEDULED', ?, SYSDATETIME())",
                    code, patientId, serviceTypeId, coordinator,
                    LocalDate.now().minusYears(1), PLAN_FAR_END, coordinator);
            return Sql.insert(c,
                    "INSERT INTO care_plans (request_id, patient_id, version_no, "
                  + "effective_from, effective_to, goal, status, created_by) "
                  + "VALUES (?, ?, 1, ?, ?, N'Ke hoach kiem thu phan tich', 'ACTIVE', ?)",
                    requestId, patientId, LocalDate.now().minusYears(1), PLAN_FAR_END,
                    coordinator);
        });
    }

    public static long caregiverIdOf(String username) {
        return Tx.read(c -> Sql.queryLong(c,
                "SELECT c.caregiver_id FROM caregivers c JOIN users u ON u.user_id = c.user_id "
              + "WHERE u.username = ?", username));
    }

    public static long ensurePatient() {
        return Tx.write(c -> {
            long id = Sql.queryLong(c,
                    "SELECT ISNULL(MAX(patient_id), 0) FROM patients WHERE patient_code = ?",
                    PATIENT_CODE);
            if (id > 0) {
                return id;
            }
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            return Sql.insert(c,
                    "INSERT INTO patients (patient_code, full_name, date_of_birth, gender, "
                  + "phone, address_line, status, created_by) "
                  + "VALUES (?, N'Người bệnh kiểm thử', '1945-01-01', 'MALE', "
                  + "'0900000999', N'Địa chỉ kiểm thử', 'ACTIVE', ?)",
                    PATIENT_CODE, coordinator);
        });
    }

    public static long ensureCarePlan() {
        long patientId = ensurePatient();
        return Tx.write(c -> {
            Long existing = Sql.queryOne(c,
                    "SELECT TOP 1 care_plan_id FROM care_plans WHERE patient_id = ? "
                  + "AND status = 'ACTIVE' ORDER BY care_plan_id DESC",
                    rs -> rs.getLong(1), patientId);
            if (existing != null) {

                Sql.update(c, "UPDATE care_plans SET effective_to = ? WHERE care_plan_id = ?",
                        PLAN_FAR_END, existing);
                Sql.update(c, "UPDATE service_requests SET end_date = ? WHERE request_id = "
                            + "(SELECT request_id FROM care_plans WHERE care_plan_id = ?)",
                        PLAN_FAR_END, existing);
                return existing;
            }

            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            int serviceTypeId = (int) Sql.queryLong(c,
                    "SELECT service_type_id FROM service_types WHERE service_code = 'ELDERLY_CARE'");

            String code = "YCTEST" + System.currentTimeMillis() % 100000;
            long requestId = Sql.insert(c,
                    "INSERT INTO service_requests (request_code, patient_id, service_type_id, "
                  + "requested_by, start_date, end_date, hours_per_day, agreed_hourly_rate, "
                  + "status, approved_by, approved_at) "
                  + "VALUES (?, ?, ?, ?, ?, ?, 4.0, 100000, 'SCHEDULED', ?, SYSDATETIME())",
                    code, patientId, serviceTypeId, coordinator,
                    LocalDate.of(TEST_YEAR, 1, 1), PLAN_FAR_END, coordinator);

            long planId = Sql.insert(c,
                    "INSERT INTO care_plans (request_id, patient_id, version_no, effective_from, "
                  + "effective_to, goal, status, created_by) "
                  + "VALUES (?, ?, 1, ?, ?, N'Kế hoạch kiểm thử', 'ACTIVE', ?)",
                    requestId, patientId, LocalDate.of(TEST_YEAR, 1, 1),
                    PLAN_FAR_END, coordinator);

            Sql.update(c,
                    "INSERT INTO care_plan_tasks (care_plan_id, task_name, is_mandatory, "
                  + "display_order) VALUES (?, N'Hỗ trợ ăn uống', 1, 1)", planId);
            Sql.update(c,
                    "INSERT INTO care_plan_tasks (care_plan_id, task_name, is_mandatory, "
                  + "display_order) VALUES (?, N'Bài tập vận động', 0, 2)", planId);
            return planId;
        });
    }

    public static long newShift(LocalDateTime start, LocalDateTime end) {
        long planId = ensureCarePlan();
        long patientId = ensurePatient();
        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            return Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, end_datetime, "
                  + "status, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?)",
                    planId, patientId, start, end, coordinator);
        });
    }

    public static long newFutureShift(int dayOfYear, int startHour, int hours) {
        LocalDateTime start = LocalDate.ofYearDay(TEST_YEAR, dayOfYear).atTime(startHour, 0);
        return newShift(start, start.plusHours(hours));
    }

    public static void forceAccept(long shiftId) {
        Tx.writeVoid(c -> {
            Sql.update(c, "UPDATE shift_assignments SET status = 'ACCEPTED', "
                        + "responded_at = SYSDATETIME() WHERE shift_id = ? AND is_active = 1",
                    shiftId);
            Sql.update(c, "UPDATE shifts SET status = 'ACCEPTED' WHERE shift_id = ?", shiftId);
        });
    }

    public static void moveShiftToNow(long shiftId, int minutesFromNow, int durationHours) {
        LocalDateTime start = LocalDateTime.now().plusMinutes(minutesFromNow)
                .withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(durationHours);
        Tx.writeVoid(c -> {
            Sql.update(c,
                    "UPDATE a SET a.is_active = 0, a.status = 'CANCELLED' "
                  + "FROM shift_assignments a "
                  + "JOIN shifts s ON s.shift_id = a.shift_id "
                  + "JOIN patients p ON p.patient_id = s.patient_id "
                  + "WHERE p.patient_code = ? AND a.shift_id <> ? AND a.is_active = 1 "
                  + "AND a.start_datetime BETWEEN DATEADD(DAY, -1, SYSDATETIME()) "
                  + "                         AND DATEADD(DAY, 1, SYSDATETIME())",
                    PATIENT_CODE, shiftId);

            Sql.update(c,
                    "UPDATE a SET a.is_active = 0, a.status = 'CANCELLED' "
                  + "FROM shift_assignments a "
                  + "WHERE a.is_active = 1 AND a.shift_id <> ? "
                  + "AND a.caregiver_id IN (SELECT caregiver_id FROM shift_assignments "
                  + "                       WHERE shift_id = ? AND is_active = 1) "
                  + "AND a.start_datetime < ? AND a.end_datetime > ?",
                    shiftId, shiftId, end, start);

            Sql.update(c, "UPDATE shifts SET start_datetime = ?, end_datetime = ? "
                        + "WHERE shift_id = ?", start, end, shiftId);
            Sql.update(c, "UPDATE shift_assignments SET start_datetime = ?, end_datetime = ? "
                        + "WHERE shift_id = ? AND is_active = 1", start, end, shiftId);
        });
    }

    public static void moveShiftToNowKeepOthers(long shiftId, int minutesFromNow,
                                                int durationHours) {
        LocalDateTime start = LocalDateTime.now().plusMinutes(minutesFromNow)
                .withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(durationHours);
        Tx.writeVoid(c -> {
            Sql.update(c, "UPDATE shifts SET start_datetime = ?, end_datetime = ? "
                        + "WHERE shift_id = ?", start, end, shiftId);
            Sql.update(c, "UPDATE shift_assignments SET start_datetime = ?, end_datetime = ? "
                        + "WHERE shift_id = ? AND is_active = 1", start, end, shiftId);
        });
    }

    private static LocalDate nextDate;

    private static boolean staleOpenShiftsCleared;

    private static synchronized void clearStaleOpenShifts() {
        if (staleOpenShiftsCleared) {
            return;
        }
        staleOpenShiftsCleared = true;
        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE s SET s.status = 'CANCELLED', "
              + "  s.cancel_reason = N'Dọn ca trống kiểm thử tồn đọng', "
              + "  s.updated_at = SYSDATETIME() "
              + "FROM shifts s JOIN patients p ON p.patient_id = s.patient_id "
              + "WHERE s.status = 'CREATED' AND p.patient_code IN (?, ?) "
              + "  AND NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "                  WHERE a.shift_id = s.shift_id AND a.is_active = 1)",
                PATIENT_CODE, PATIENT_CODE_2));
    }

    public static synchronized LocalDate nextFreeDate() {
        clearStaleOpenShifts();
        if (nextDate == null) {
            LocalDate base = LocalDate.of(TEST_YEAR, 1, 10);

            LocalDate max = Tx.read(c -> Sql.queryOne(c,
                    "SELECT MAX(d) FROM ("
                  + "  SELECT MAX(CAST(s.start_datetime AS DATE)) AS d FROM shifts s "
                  + "    JOIN patients p ON p.patient_id = s.patient_id "
                  + "   WHERE p.patient_code IN (?, ?) "
                  + "  UNION ALL "
                  + "  SELECT MAX(CAST(a.start_datetime AS DATE)) FROM shift_assignments a "
                  + "    JOIN caregivers g ON g.caregiver_id = a.caregiver_id "
                  + "    JOIN users u ON u.user_id = g.user_id "
                  + "   WHERE a.is_active = 1 AND u.username IN ('cg_an','cg_binh','cg_cuong')"
                  + ") x",
                    rs -> com.example.appchamsocbenhnhan.core.util.Dates.toDate(rs.getDate(1)),
                    PATIENT_CODE, PATIENT_CODE_2));
            nextDate = (max == null || max.isBefore(base)) ? base : max.plusDays(2);
        }
        LocalDate d = nextDate;
        nextDate = nextDate.plusDays(3);
        return d;
    }

    public static long newIsolatedShift(int startHour, int hours) {
        return newShiftOn(nextFreeDate(), startHour, hours);
    }

    public static long newShiftOn(LocalDate day, int startHour, int hours) {
        LocalDateTime start = day.atTime(startHour, 0);
        return newShift(start, start.plusHours(hours));
    }
}
