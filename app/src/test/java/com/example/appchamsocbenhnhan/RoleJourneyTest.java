package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.Assessment;
import com.example.appchamsocbenhnhan.data.model.AuditLog;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.data.model.Notification;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.data.model.PlanTask;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.model.AdlLevel;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.Gender;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.IncidentType;
import com.example.appchamsocbenhnhan.domain.model.Proficiency;
import com.example.appchamsocbenhnhan.domain.model.Relationship;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.domain.service.AssessmentService;
import com.example.appchamsocbenhnhan.domain.service.AuthService;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.DashboardService;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ServiceTypeService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;

import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class RoleJourneyTest {

    private final AuthService auth = new AuthService();
    private final AdminService admin = new AdminService();
    private final PatientService patients = new PatientService();
    private final AssessmentService assessments = new AssessmentService();
    private final RequestService requests = new RequestService();
    private final ServiceTypeService serviceTypes = new ServiceTypeService();
    private final CaregiverService caregivers = new CaregiverService();
    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftExecutionService execution = new ShiftExecutionService();
    private final IncidentService incidents = new IncidentService();
    private final FamilyService family = new FamilyService();
    private final DashboardService dashboard = new DashboardService();
    private final NotificationDao notifications = new NotificationDao();

    private static final String RUN =
            String.format(java.util.Locale.ROOT, "%06d", System.currentTimeMillis() % 1000000);

    private static long newUserId;
    private static long newCaregiverId;
    private static long patientId;
    private static long requestId;
    private static long carePlanId;
    private static long shiftId;
    private static long incidentId;

    @BeforeClass
    public static void setUpClass() {
        TestDb.init();
    }

    private void requireDb() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
    }

    @Test
    public void a01_quanTriDangNhapVaThayDuocDanhSachTaiKhoan() {
        requireDb();
        TestFixture.loginAs("admin");

        assertTrue("Tài khoản admin phải có vai trò quản trị", Session.user().isAdmin());
        List<AdminService.UserRow> users = admin.listUsers(null, null);
        assertFalse("Phải thấy được danh sách tài khoản", users.isEmpty());
    }

    @Test
    public void a02_quanTriTaoTaiKhoanChoNhanVienMoi() {
        requireDb();
        TestFixture.loginAs("admin");

        String username = "cg_test_" + RUN;

        newUserId = admin.createUser(
                "Điều dưỡng Kiểm Thử " + RUN,
                username,
                "cgtest" + RUN + "@homecare.vn",
                "0912345678",
                TestDb.SEED_PASSWORD,
                EnumSet.of(RoleCode.CAREGIVER));

        assertTrue("Phải tạo được tài khoản", newUserId > 0);

        assertNotNull(auth.login(username, TestDb.SEED_PASSWORD));

        try {
            auth.login(username, "MatKhauSai123");
            fail("Phải từ chối mật khẩu sai");
        } catch (AppException e) {
            assertEquals(ErrorCode.AUTH, e.code());
        }

        TestDb.resetLoginState(username);

        TestFixture.loginAs("admin");
    }

    @Test
    public void a03_quanTriLapHoSoNhanSuChoTaiKhoanVuaTao() {
        requireDb();
        TestFixture.loginAs("admin");

        Caregiver g = new Caregiver();
        g.userId = newUserId;
        g.hourlyRate = new BigDecimal("95000");
        g.yearsOfExp = 2;
        g.hireDate = LocalDate.now().minusMonths(1);
        g.bio = "Hồ sơ tạo trong kiểm thử hành trình";

        newCaregiverId = caregivers.create(g);
        assertTrue(newCaregiverId > 0);

        Caregiver saved = caregivers.detail(newCaregiverId);
        assertNotNull("Phải đọc lại được hồ sơ vừa tạo", saved);
        assertEquals(CaregiverStatus.AVAILABLE, saved.status);
        assertNotNull("Mã nhân sự phải được sinh tự động", saved.caregiverCode);
    }

    @Test
    public void a04_quanTriGanDuKyNangChoNhanSuMoi() {
        requireDb();
        TestFixture.loginAs("admin");

        ServiceType elderly = findService("ELDERLY_CARE");
        for (Skill s : elderly.requiredSkills) {
            caregivers.setSkill(newCaregiverId, s.skillId, true, Proficiency.INTERMEDIATE);
        }

        List<Skill> owned = caregivers.skillsOf(newCaregiverId);
        assertTrue("Phải có ít nhất bằng số kỹ năng dịch vụ đòi hỏi",
                owned.size() >= elderly.requiredSkills.size());
    }

    @Test
    public void a05_quanTriGhiChungChiHanhNghe() {
        requireDb();
        TestFixture.loginAs("admin");

        Certificate t = new Certificate();
        t.caregiverId = newCaregiverId;
        t.certificateName = "Chứng chỉ điều dưỡng " + RUN;
        t.issuedBy = "Trường CĐ Y tế";
        t.issueDate = LocalDate.now().minusYears(1);
        t.expiryDate = LocalDate.now().plusYears(2);

        long certId = caregivers.addCertificate(t);
        assertTrue(certId > 0);

        List<Certificate> list = caregivers.certificatesOf(newCaregiverId);
        assertFalse("Phải đọc lại được chứng chỉ", list.isEmpty());
        assertFalse("Chứng chỉ còn hai năm nữa mới hết hạn",
                list.get(0).isExpiringSoon());
    }

    @Test
    public void a06_quanTriXemDuocNhatKyGhiLaiCacViecVuaLam() {
        requireDb();
        TestFixture.loginAs("admin");

        List<AuditLog> logs = admin.auditLog(null, null, 100);
        assertFalse("Nhật ký không được rỗng sau khi vừa tạo nhiều thứ", logs.isEmpty());

        boolean thayViecTaoTaiKhoan = false;
        for (AuditLog a : logs) {
            if ("USER".equals(a.entityType) && a.entityId != null && a.entityId == newUserId) {
                thayViecTaoTaiKhoan = true;
                break;
            }
        }
        assertTrue("Nhật ký phải ghi lại việc tạo tài khoản vừa rồi", thayViecTaoTaiKhoan);
    }

    @Test
    public void b01_dieuPhoiTiepNhanNguoiBenhMoi() {
        requireDb();
        TestFixture.loginCoordinator();

        Patient p = new Patient();
        p.fullName = "Người bệnh hành trình " + RUN;
        p.dateOfBirth = LocalDate.now().minusYears(78);
        p.gender = Gender.FEMALE;
        p.phone = "0911" + RUN.substring(Math.max(0, RUN.length() - 6));
        p.addressLine = "12 Đường Kiểm Thử";
        p.status = EntityStatus.ACTIVE;

        patientId = patients.create(p);
        assertTrue(patientId > 0);

        Patient saved = patients.detail(patientId);
        assertEquals("Tuổi phải tính đúng từ ngày sinh", 78, saved.age());
        assertNotNull("Mã hồ sơ phải được sinh tự động", saved.patientCode);
        assertTrue("Mã phải đúng định dạng BN + 6 số",
                saved.patientCode.matches("BN\\d{6}"));
    }

    @Test
    public void b02_dieuPhoiThemNguoiLienHeVaLienKetTaiKhoanNguoiNha() {
        requireDb();
        TestFixture.loginCoordinator();

        PatientContact k = new PatientContact();
        k.patientId = patientId;
        k.fullName = "Con gái người bệnh";
        k.relationship = Relationship.DAUGHTER;
        k.phone = "0900000021";
        k.isPrimary = true;
        k.canViewCare = true;

        k.userId = TestDb.userIdOf("nn_hoa");

        long contactId = patients.saveContact(k);
        assertTrue(contactId > 0);

        List<PatientContact> list = patients.contacts(patientId);
        assertEquals("Phải có đúng một người liên hệ", 1, list.size());
        assertTrue("Người đầu tiên phải là liên hệ chính", list.get(0).isPrimary);
    }

    @Test
    public void b03_dieuPhoiDanhGiaNhuCauChamSoc() {
        requireDb();
        TestFixture.loginCoordinator();

        List<AdlDomain> sheet = assessments.blankSheet();
        assertFalse("Bảng đánh giá phải có lĩnh vực", sheet.isEmpty());

        for (AdlDomain d : sheet) {
            d.level = AdlLevel.NEEDS_ASSISTANCE;
        }
        sheet.get(0).level = AdlLevel.DEPENDENT;
        sheet.get(0).note = "Không tự đi lại được, cần người dìu";

        long id = assessments.save(patientId, sheet, "Người bệnh yếu, cần hỗ trợ nhiều mặt");
        assertTrue(id > 0);

        Assessment saved = assessments.current(patientId);
        assertNotNull("Phải đọc lại được bản đánh giá đang hiệu lực", saved);
        assertEquals("Bản đầu tiên là phiên bản 1", 1, saved.versionNo);
        assertEquals("Mọi lĩnh vực đều không tự làm được",
                sheet.size(), AssessmentService.dependencyScore(saved));
        assertEquals("Phụ thuộc nhiều", AssessmentService.dependencyLabel(saved));
        assertFalse("Bản vừa đánh giá không thể coi là quá hạn",
                AssessmentService.isStale(saved));
    }

    @Test
    public void b04_dieuPhoiTaoYeuCauDichVuVaUocTinhChiPhiDung() {
        requireDb();
        TestFixture.loginCoordinator();

        ServiceType elderly = findService("ELDERLY_CARE");
        LocalDate from = LocalDate.now().plusDays(1);
        LocalDate to = from.plusDays(29);

        requestId = requests.create(patientId, elderly.serviceTypeId, from, to,
                new BigDecimal("4"), new BigDecimal("100000"), "Yêu cầu hành trình");

        ServiceRequest r = requests.byId(requestId);
        assertEquals(RequestStatus.PENDING, r.status);
        assertEquals("Phải tính đúng 30 ngày", 30, r.totalDays());
        assertEquals("4 giờ x 100.000đ x 30 ngày = 12 triệu",
                0, new BigDecimal("12000000").compareTo(r.estimatedCost()));
        assertTrue("Yêu cầu chưa duyệt thì còn sửa được giá",
                r.status.canEditPricing());
    }

    @Test
    public void b05_dieuPhoiDuyetYeuCauVaGiaBiKhoaLai() {
        requireDb();
        TestFixture.loginCoordinator();

        requests.changeStatus(requestId, RequestStatus.APPROVED, "Hồ sơ đầy đủ, gia đình đồng ý");

        ServiceRequest r = requests.byId(requestId);
        assertEquals(RequestStatus.APPROVED, r.status);
        assertNotNull("Phải ghi lại ai duyệt", r.approvedBy);
        assertNotNull("Phải ghi lại thời điểm duyệt", r.approvedAt);
        assertFalse("Đã duyệt thì khoá giá", r.status.canEditPricing());
    }

    @Test
    public void b06_dieuPhoiLapKeHoachChamSocVaYeuCauChuyenSangDaLenLich() {
        requireDb();
        TestFixture.loginCoordinator();

        ServiceRequest r = requests.byId(requestId);
        List<PlanTask> tasks = new ArrayList<>();
        tasks.add(planTask("Hỗ trợ ăn uống", true));
        tasks.add(planTask("Hỗ trợ vệ sinh cá nhân", true));
        tasks.add(planTask("Đo huyết áp", true));
        tasks.add(planTask("Bài tập vận động nhẹ", false));

        carePlanId = requests.createCarePlan(requestId, r.startDate, r.endDate,
                "Duy trì vận động, hỗ trợ sinh hoạt hằng ngày", tasks);
        assertTrue(carePlanId > 0);

        assertEquals("Lập kế hoạch xong thì yêu cầu chuyển sang đã lên lịch",
                RequestStatus.SCHEDULED, requests.byId(requestId).status);

        List<PlanTask> saved = requests.planTasks(carePlanId);
        assertEquals("Phải lưu đủ bốn công việc", 4, saved.size());

        int batBuoc = 0;
        for (PlanTask t : saved) {
            if (t.mandatory) {
                batBuoc++;
            }
        }
        assertEquals("Ba việc bắt buộc, một việc tuỳ chọn", 3, batBuoc);
    }

    @Test
    public void b07_dieuPhoiSinhCaTheoKeHoach() {
        requireDb();
        TestFixture.loginCoordinator();

        LocalDate day = requests.byId(requestId).startDate;
        SchedulingService.BulkResult result = scheduling.generateShifts(
                carePlanId, day, day.plusDays(2),
                EnumSet.allOf(java.time.DayOfWeek.class),
                java.time.LocalTime.of(8, 0), java.time.LocalTime.of(12, 0),
                "Ca sáng theo kế hoạch");

        assertEquals("Ba ngày liên tiếp phải sinh ba ca", 3, result.created);
        assertFalse("Không có ngày nào bị bỏ qua", result.hasSkipped());

        List<Shift> list = scheduling.scheduleForDay(day, false);
        assertFalse("Lịch ngày đó phải có ca vừa sinh", list.isEmpty());

        for (Shift s : list) {
            if (s.patientId == patientId) {
                shiftId = s.shiftId;
                assertEquals(ShiftStatus.CREATED, s.status);
                assertEquals("Ca sáng 4 tiếng", 4.0, s.scheduledHours(), 0.01);
                break;
            }
        }
        assertTrue("Phải tìm được ca của người bệnh vừa tạo", shiftId > 0);
    }

    @Test
    public void b08_dieuPhoiXemUngVienVaThayNhanSuMoiDuDieuKien() {
        requireDb();
        TestFixture.loginCoordinator();

        List<CaregiverCandidate> list = scheduling.candidatesFor(shiftId);
        assertFalse(list.isEmpty());

        CaregiverCandidate moi = null;
        for (CaregiverCandidate k : list) {
            if (k.caregiver.caregiverId == newCaregiverId) {
                moi = k;
                break;
            }
        }
        assertNotNull("Nhân sự vừa tạo phải xuất hiện trong danh sách ứng viên", moi);
        assertTrue("Đã gán đủ kỹ năng nên phải phân công được", moi.hasAllSkills);
        assertFalse("Người mới chưa có ca nào nên không trùng giờ", moi.hasConflict);
        assertTrue(moi.isAssignable());
        assertTrue("Vừa thêm chứng chỉ còn hạn", moi.certificateValid);
    }

    @Test
    public void b09_dieuPhoiPhanCongVaNguoiChamSocNhanDuocThongBao() {
        requireDb();
        TestFixture.loginCoordinator();

        scheduling.assign(shiftId, newCaregiverId);

        Shift s = scheduling.shiftDetail(shiftId);
        assertEquals(ShiftStatus.ASSIGNED, s.status);
        assertEquals(Long.valueOf(newCaregiverId), s.caregiverId);
        assertNotNull("Đơn giá phải được chốt ngay lúc phân công", s.agreedRate);
        assertEquals("Đơn giá chốt phải bằng đơn giá hiện tại của người đó",
                0, new BigDecimal("95000").compareTo(s.agreedRate));

        List<Notification> notifs = notifications.forUser(newUserId, 20);
        boolean coThongBaoCa = false;
        for (Notification n : notifs) {
            if (NotificationDao.T_SHIFT_ASSIGNED.equals(n.type)) {
                coThongBaoCa = true;
                break;
            }
        }
        assertTrue("Người chăm sóc phải nhận được thông báo có ca mới", coThongBaoCa);
    }

    @Test
    public void b10_bangDieuKhienPhanAnhDungTinhHinh() {
        requireDb();
        TestFixture.loginCoordinator();

        DashboardService.Summary s = dashboard.summary();
        assertTrue("Số ca chưa phân công không được âm", s.unassignedShifts >= 0);
        assertTrue("Phải có người chăm sóc đang rảnh", s.availableCaregivers > 0);
        assertTrue("Vừa sinh ca nên tổng ca hôm nay hoặc sau đó phải hợp lệ",
                s.shiftsToday >= 0);
    }

    @Test
    public void c01_nguoiChamSocThayCaDuocGiaoVaChiTietDayDu() {
        requireDb();
        TestFixture.loginAs("cg_test_" + RUN);

        List<Shift> pending = execution.myPendingInvitations();
        assertFalse("Phải thấy ca đang chờ mình xác nhận", pending.isEmpty());

        Shift s = execution.myShiftDetail(shiftId);
        assertNotNull(s);
        assertNotNull("Phải biết tên người bệnh để chuẩn bị", s.patientName);
        assertNotNull("Phải biết địa chỉ để tới nơi", s.patientAddress);
        assertNotNull("Phải biết dịch vụ để chuẩn bị đúng việc", s.serviceName);
    }

    @Test
    public void c02_nguoiChamSocNhanCa() {
        requireDb();
        TestFixture.loginAs("cg_test_" + RUN);

        execution.acceptShift(shiftId);

        Shift s = execution.myShiftDetail(shiftId);
        assertEquals(ShiftStatus.ACCEPTED, s.status);
    }

    @Test
    public void c03_nguoiChamSocBatDauCaVaChecklistSinhTuKeHoach() {
        requireDb();

        TestFixture.loginCoordinator();
        TestFixture.moveShiftToNow(shiftId, 5, 4);

        TestFixture.loginAs("cg_test_" + RUN);
        execution.checkIn(shiftId);

        Shift s = execution.myShiftDetail(shiftId);
        assertEquals(ShiftStatus.IN_PROGRESS, s.status);
        assertNotNull("Phải ghi lại giờ vào", s.checkInAt);

        List<TaskRecord> tasks = execution.tasksOf(shiftId);
        assertEquals("Checklist phải sinh đủ bốn việc từ mẫu kế hoạch", 4, tasks.size());
        for (TaskRecord t : tasks) {
            assertFalse("Mới bắt đầu thì chưa việc nào xong", t.done);
        }
    }

    @Test
    public void c04_nguoiChamSocBaoSuCoTrongCa() {
        requireDb();
        TestFixture.loginAs("cg_test_" + RUN);

        incidentId = incidents.report(patientId, shiftId,
                IncidentType.DIZZINESS, Severity.MEDIUM,
                java.time.LocalDateTime.now().minusMinutes(20),
                "Người bệnh than chóng mặt khi đứng dậy, đã cho ngồi nghỉ và theo dõi.");

        assertTrue(incidentId > 0);
    }

    @Test
    public void c05_nguoiChamSocTichViecVaTienDoCapNhat() {
        requireDb();
        TestFixture.loginAs("cg_test_" + RUN);

        List<TaskRecord> tasks = execution.tasksOf(shiftId);
        for (TaskRecord t : tasks) {
            if (t.mandatory) {
                execution.setTaskDone(shiftId, t.taskRecordId, true, null);
            }
        }

        List<TaskRecord> after = execution.tasksOf(shiftId);
        int done = 0;
        for (TaskRecord t : after) {
            if (t.done) {
                done++;
                assertNotNull("Việc đã xong phải có thời điểm hoàn thành", t.doneAt);
            }
        }
        assertEquals("Ba việc bắt buộc đã xong", 3, done);
    }

    @Test
    public void c06_nguoiChamSocBanGiaoCa() {
        requireDb();
        TestFixture.loginAs("cg_test_" + RUN);

        execution.createHandover(shiftId,
                "Người bệnh có than chóng mặt lúc giữa ca. Ca sau chú ý đo huyết áp sớm.");

        assertNotNull("Ca sau phải đọc được bàn giao này khi tới lượt",
                Tx.read(c -> Sql.queryOne(c,
                        "SELECT handover_note FROM shift_handovers WHERE from_shift_id = ?",
                        rs -> rs.getString(1), shiftId)));
    }

    @Test
    public void c07_nguoiChamSocKetThucCaVaGioCongDuocChot() {
        requireDb();

        TestFixture.rewindCheckIn(shiftId, 195);

        TestFixture.loginAs("cg_test_" + RUN);

        execution.completeShift(shiftId, ConditionCode.STABLE,
                125, 82, 76, new BigDecimal("36.7"),
                "Người bệnh ăn hết suất, có đi lại quanh nhà. Chóng mặt đã hết sau khi nghỉ.");

        Shift s = execution.myShiftDetail(shiftId);
        assertEquals(ShiftStatus.COMPLETED, s.status);
        assertNotNull("Phải ghi lại giờ ra", s.checkOutAt);
        assertTrue("Giờ ra phải sau giờ vào", s.checkOutAt.isAfter(s.checkInAt));
        assertEquals("Ca kéo dài 3 giờ 15 phút thì giờ công phải khớp",
                3.25, s.actualHours(), 0.05);

        long banGhi = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM care_records WHERE shift_id = ?", shiftId));
        assertEquals("Phải có đúng một bản ghi chăm sóc", 1, banGhi);
    }

    @Test
    public void c08_nguoiChamSocXemDuocThongKeCuaChinhMinh() {
        requireDb();
        TestFixture.loginAs("cg_test_" + RUN);

        ShiftExecutionService.MyStats stats = execution.myStats();
        assertTrue("Vừa hoàn thành một ca trong tháng này",
                stats.completedThisMonth >= 1);
        assertTrue("Số giờ đã làm phải lớn hơn 0", stats.hoursThisMonth > 0);
    }

    @Test
    public void d01_nguoiNhaThayDuocNguoiThanCuaMinh() {
        requireDb();
        TestFixture.loginAs("nn_hoa");

        List<Patient> mine = family.myPatients();
        assertFalse("Phải thấy người thân đã được liên kết", mine.isEmpty());

        boolean thayNguoiBenhMoi = false;
        for (Patient p : mine) {
            if (p.patientId == patientId) {
                thayNguoiBenhMoi = true;
                break;
            }
        }
        assertTrue("Phải thấy người bệnh vừa được liên kết ở chặng b02",
                thayNguoiBenhMoi);
    }

    @Test
    public void d02_nguoiNhaXemDuocLichChamSoc() {
        requireDb();
        TestFixture.loginAs("nn_hoa");

        List<Shift> list = family.recentShifts(patientId, 20);
        assertFalse("Phải thấy các ca của người thân", list.isEmpty());
    }

    @Test
    public void d03_nguoiNhaXemDuocNguoiDangChamSocNhungKhongThayDonGia() {
        requireDb();
        TestFixture.loginAs("nn_hoa");

        Caregiver g = family.currentCaregiver(patientId);
        assertNotNull("Phải biết ai đang chăm sóc người thân", g);
        assertNotNull("Phải biết tên người đó", g.fullName);
        assertEquals("Đơn giá là thông tin nội bộ, không hiển thị cho người nhà",
                null, g.hourlyRate);
    }

    @Test
    public void d04_nguoiNhaDocDuocBaoCaoSauCa() {
        requireDb();
        TestFixture.loginAs("nn_hoa");

        FamilyService.ShiftReport r = family.shiftReport(shiftId);
        assertNotNull(r);
        assertNotNull("Ca đã kết thúc nên phải có bản ghi chăm sóc", r.record);
        assertEquals(ConditionCode.STABLE, r.record.condition);
        assertNotNull("Phải đọc được lời nhắn của người chăm sóc", r.record.note);
        assertTrue("Phải thấy chỉ số sinh tồn đã đo", r.record.hasVitals());
        assertEquals("Phải thấy đủ danh sách công việc", 4, r.tasks.size());
    }

    @Test
    public void d05_nguoiNhaTheoDoiDuocSuCoCuaNguoiThan() {
        requireDb();
        TestFixture.loginAs("nn_hoa");

        List<com.example.appchamsocbenhnhan.data.model.Incident> list =
                family.incidents(patientId, 20);
        assertFalse("Phải thấy sự cố đã báo trong ca", list.isEmpty());
        assertEquals("Sự cố mới báo thì đang mở",
                IncidentStatus.OPEN, list.get(0).status);
    }

    @Test
    public void d06_nguoiNhaNhanDuocThongBaoSauKhiCaKetThuc() {
        requireDb();
        long famUserId = TestDb.userIdOf("nn_hoa");
        TestFixture.loginAs("nn_hoa");

        List<Notification> notifs = notifications.forUser(famUserId, 30);
        boolean coBaoCao = false;
        for (Notification n : notifs) {
            if (NotificationDao.T_SHIFT_REPORT.equals(n.type)) {
                coBaoCao = true;
                break;
            }
        }
        assertTrue("Người nhà phải được báo khi có báo cáo ca mới", coBaoCao);
    }

    @Test
    public void e01_dieuPhoiThaySuCoDoNguoiChamSocBao() {
        requireDb();
        TestFixture.loginCoordinator();

        List<com.example.appchamsocbenhnhan.data.model.Incident> list =
                incidents.forPatient(patientId, 50);

        boolean thay = false;
        for (com.example.appchamsocbenhnhan.data.model.Incident i : list) {
            if (i.incidentId == incidentId) {
                thay = true;
                assertEquals(IncidentType.DIZZINESS, i.type);
                assertEquals(Severity.MEDIUM, i.severity);
                assertNotNull("Phải biết ai báo", i.reporterName);
                break;
            }
        }
        assertTrue("Điều phối viên phải thấy sự cố người chăm sóc vừa báo", thay);
    }

    @Test
    public void e02_dieuPhoiNhanXuLyRoiKetLuanSuCo() {
        requireDb();
        TestFixture.loginCoordinator();

        incidents.takeOwnership(incidentId);
        assertEquals(IncidentStatus.INVESTIGATING, incidents.byId(incidentId).status);

        incidents.changeStatus(incidentId, IncidentStatus.RESOLVED,
                "Đã liên hệ gia đình, hẹn khám lại. Nhắc người chăm sóc theo dõi huyết áp mỗi ca.");

        com.example.appchamsocbenhnhan.data.model.Incident i = incidents.byId(incidentId);
        assertEquals(IncidentStatus.RESOLVED, i.status);
        assertNotNull("Phải lưu kết quả xử lý", i.resolution);
        assertNotNull("Phải ghi thời điểm xử lý xong", i.resolvedAt);
    }

    @Test
    public void e03_dienBienSuCoGhiLaiDuMoiBuoc() {
        requireDb();
        TestFixture.loginCoordinator();

        List<com.example.appchamsocbenhnhan.data.model.IncidentUpdate> timeline =
                incidents.timeline(incidentId);

        assertTrue("Phải có ít nhất ba mốc: tiếp nhận, nhận xử lý, đã xử lý",
                timeline.size() >= 3);
        assertEquals("Mốc đầu là lúc tiếp nhận báo cáo",
                IncidentStatus.OPEN, timeline.get(0).toStatus);
        assertEquals("Mốc cuối là đã xử lý",
                IncidentStatus.RESOLVED, timeline.get(timeline.size() - 1).toStatus);

        for (com.example.appchamsocbenhnhan.data.model.IncidentUpdate u : timeline) {
            assertNotNull("Mỗi mốc phải biết ai làm", u.updatedByName);
            assertNotNull("Mỗi mốc phải có thời điểm", u.updatedAt);
        }
    }

    @Test
    public void e04_nhatKyGhiLaiTronVenChuoiThaoTacCuaHanhTrinh() {
        requireDb();
        TestFixture.loginAs("admin");

        List<AuditLog> logs = admin.auditLog(null, null, 300);

        boolean coTaoNguoiBenh = false;
        boolean coPhanCong = false;
        boolean coKetThucCa = false;
        for (AuditLog a : logs) {
            if ("PATIENT".equals(a.entityType) && a.entityId != null && a.entityId == patientId) {
                coTaoNguoiBenh = true;
            }
            if ("SHIFT".equals(a.entityType) && a.entityId != null && a.entityId == shiftId) {
                if (a.detail != null && a.detail.contains("Phân công")) {
                    coPhanCong = true;
                }
                if (a.detail != null && a.detail.contains("Kết thúc ca")) {
                    coKetThucCa = true;
                }
            }
        }
        assertTrue("Nhật ký phải ghi việc tạo hồ sơ người bệnh", coTaoNguoiBenh);
        assertTrue("Nhật ký phải ghi việc phân công", coPhanCong);
        assertTrue("Nhật ký phải ghi việc kết thúc ca", coKetThucCa);
    }

    @Test
    public void e05_caDaHoanThanhThiKhongConSuaDuocNua() {
        requireDb();
        TestFixture.loginCoordinator();

        Shift s = scheduling.shiftDetail(shiftId);
        assertTrue("Ca đã hoàn thành là trạng thái cuối", s.status.isFinal());
        assertFalse("Không phân công lại được", s.status.canAssign());
        assertFalse("Không huỷ được", s.status.canCancel());
        assertFalse("Không đổi giờ được", s.status.canReschedule());
    }

    private ServiceType findService(String code) {
        for (ServiceType t : serviceTypes.list(true)) {
            if (code.equals(t.serviceCode)) {
                return t;
            }
        }
        throw new IllegalStateException("Không tìm thấy dịch vụ " + code);
    }

    private PlanTask planTask(String name, boolean mandatory) {
        PlanTask t = new PlanTask();
        t.taskName = name;
        t.mandatory = mandatory;
        return t;
    }
}
