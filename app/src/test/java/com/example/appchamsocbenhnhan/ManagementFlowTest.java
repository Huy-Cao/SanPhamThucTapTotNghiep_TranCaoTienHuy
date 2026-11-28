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
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.data.model.PlanTask;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.Gender;
import com.example.appchamsocbenhnhan.domain.model.Relationship;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;
import com.example.appchamsocbenhnhan.domain.service.AuthService;
import com.example.appchamsocbenhnhan.data.model.SessionUser;
import com.example.appchamsocbenhnhan.domain.model.UserStatus;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class ManagementFlowTest {

    private final PatientService patients = new PatientService();
    private final RequestService requests = new RequestService();
    private final CaregiverService caregivers = new CaregiverService();
    private final AdminService admin = new AdminService();
    private final FamilyService family = new FamilyService();
    private final SchedulingService scheduling = new SchedulingService();

    @BeforeClass
    public static void setUpClass() {
        TestDb.init();
    }

    @Before
    public void setUp() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        TestFixture.loginCoordinator();
    }

    @Test
    public void nhapTrungHoSoThiCanhBaoTruocKhiLuu() {

        Patient p = new Patient();
        p.fullName = "Người bệnh kiểm thử";
        p.dateOfBirth = LocalDate.of(1945, 1, 1);
        p.gender = Gender.MALE;
        p.phone = "0900000999";

        List<Patient> dups = patients.checkDuplicates(p);
        assertFalse("Phải phát hiện hồ sơ trùng đã có sẵn", dups.isEmpty());
    }

    @Test
    public void soDienThoaiSaiDinhDangThiKhongLuuDuocHoSo() {
        Patient p = newPatient("Nguyễn Văn Test SĐT");
        p.phone = "12345";
        try {
            patients.create(p);
            fail("Phải chặn số điện thoại sai định dạng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void ngungHoSoKhiConCaChuaHoanThanhThiBiChan() {

        long patientId = TestFixture.ensurePatient();
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, TestFixture.caregiverIdOf("cg_an"));

        try {
            patients.deactivate(patientId);
            fail("Phải chặn khi còn ca chưa hoàn thành trong tương lai");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải nêu số ca còn lại: " + e.getMessage(),
                    e.getMessage().contains("chưa hoàn thành"));
        }
    }

    @Test
    public void nguoiLienHeChinhChiCoMotNguoiChoMoiNguoiBenh() {
        long patientId = TestFixture.ensurePatient();

        PatientContact a = newContact(patientId, "Người liên hệ A", true);
        long idA = patients.saveContact(a);

        PatientContact b = newContact(patientId, "Người liên hệ B", true);
        patients.saveContact(b);

        long n = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM patient_contacts WHERE patient_id = ? AND is_primary = 1",
                patientId));
        assertEquals("Chỉ được một người liên hệ chính", 1, n);

        String primary = Tx.read(c -> Sql.queryOne(c,
                "SELECT full_name FROM patient_contacts WHERE patient_id = ? AND is_primary = 1",
                rs -> rs.getString(1), patientId));
        assertEquals("Người liên hệ B", primary);
    }

    @Test
    public void donGiaBiKhoaSauKhiDuyetYeuCau() {

        long requestId = newApprovedRequest();
        try {
            requests.updatePricing(requestId, new BigDecimal("4"), new BigDecimal("999000"));
            fail("Phải chặn sửa đơn giá sau khi yêu cầu đã duyệt");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải giải thích vì sao: " + e.getMessage(),
                    e.getMessage().contains("đơn giá"));
        }
    }

    @Test
    public void yeuCauChuaDuyetThiVanSuaDuocDonGia() {
        long requestId = newPendingRequest();
        requests.updatePricing(requestId, new BigDecimal("5"), new BigDecimal("120000"));

        ServiceRequest r = requests.byId(requestId);
        assertEquals(0, new BigDecimal("120000").compareTo(r.agreedHourlyRate));
    }

    @Test
    public void keHoachNamNgoaiThoiHanYeuCauThiBiChan() {
        long requestId = newApprovedRequest();
        ServiceRequest r = requests.byId(requestId);

        List<PlanTask> tasks = new ArrayList<>();
        tasks.add(task("Hỗ trợ ăn uống", true));

        try {
            requests.createCarePlan(requestId, r.startDate.minusMonths(2),
                    r.endDate, "Ngoài thời hạn", tasks);
            fail("Thời hạn kế hoạch phải nằm trong thời hạn yêu cầu");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void keHoachKhongCoCongViecNaoThiBiChan() {

        long requestId = newApprovedRequest();
        ServiceRequest r = requests.byId(requestId);
        try {
            requests.createCarePlan(requestId, r.startDate, r.endDate,
                    "Không có việc", new ArrayList<>());
            fail("Kế hoạch phải có ít nhất một công việc");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void yeuCauChuaDuyetThiChuaLapKeHoachDuoc() {

        long requestId = newPendingRequest();
        ServiceRequest r = requests.byId(requestId);
        List<PlanTask> tasks = new ArrayList<>();
        tasks.add(task("Hỗ trợ ăn uống", true));
        try {
            requests.createCarePlan(requestId, r.startDate, r.endDate, "Sớm quá", tasks);
            fail("Chỉ lập kế hoạch cho yêu cầu đã duyệt");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void thoiHanDichVuDaiBatThuongThiBiChan() {
        try {
            requests.create(TestFixture.ensurePatient(), serviceTypeId("BASIC_CARE"),
                    LocalDate.now(), LocalDate.now().plusYears(5),
                    new BigDecimal("4"), new BigDecimal("100000"), null);
            fail("Phải chặn khoảng thời gian dài bất thường");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void taiKhoanKhongCoVaiTroDieuDuongThiKhongTaoDuocHoSoNhanSu() {

        TestFixture.loginAs("admin");
        long coordinatorUserId = TestDb.userIdOf("dieuphoi1");

        Caregiver g = new Caregiver();
        g.userId = coordinatorUserId;
        g.hourlyRate = new BigDecimal("100000");
        g.yearsOfExp = 3;

        try {
            caregivers.create(g);
            fail("Phải chặn khi tài khoản chưa có vai trò điều dưỡng");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue(e.getMessage().contains("Điều dưỡng"));
        }
    }

    @Test
    public void chuyenSangNghiPhepKhiConCaDaNhanThiBiChan() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        long cgAn = TestFixture.caregiverIdOf("cg_an");
        scheduling.assign(shiftId, cgAn);

        try {
            caregivers.changeStatus(cgAn, CaregiverStatus.ON_LEAVE, "Xin nghỉ");
            fail("Phải chặn khi còn ca đã nhận trong tương lai");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu số ca còn lại: " + e.getMessage(),
                    e.getMessage().contains("ca đã nhận"));
        }
    }

    @Test
    public void chiQuanTriMoiChuyenDuocSangNgungHoatDong() {
        long cgAn = TestFixture.caregiverIdOf("cg_an");
        TestFixture.loginCoordinator();
        try {
            caregivers.changeStatus(cgAn, CaregiverStatus.INACTIVE, "Thử");
            fail("Điều phối viên không được cho nhân sự ngừng hoạt động");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void boKyNangDangCanChoCaSapToiThiBiChan() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        long cgAn = TestFixture.caregiverIdOf("cg_an");
        scheduling.assign(shiftId, cgAn);

        TestFixture.loginAs("admin");
        int elderlySkill = skillId("ELDERLY_CARE");
        try {
            caregivers.setSkill(cgAn, elderlySkill, false, null);
            fail("Phải chặn khi kỹ năng đang cần cho ca sắp tới");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu số ca bị ảnh hưởng: " + e.getMessage(),
                    e.getMessage().contains("ca sắp tới"));
        }
    }

    @Test
    public void khongTuKhoaDuocTaiKhoanCuaChinhMinh() {

        TestFixture.loginAs("admin");
        long me = Session.userId();
        try {
            admin.setUserStatus(me, UserStatus.LOCKED);
            fail("Không được tự khoá chính mình");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void khongTuGoDuocVaiTroQuanTriCuaChinhMinh() {
        TestFixture.loginAs("admin");
        long me = Session.userId();
        try {
            admin.setRoles(me, EnumSet.of(RoleCode.COORDINATOR));
            fail("Không được tự gỡ vai trò quản trị");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void tenDangNhapTrungThiBiTuChoi() {
        TestFixture.loginAs("admin");
        try {
            admin.createUser("Người trùng tên", "cg_an", "trung@homecare.vn",
                    "0912345678", "MatKhau123", EnumSet.of(RoleCode.CAREGIVER));
            fail("Tên đăng nhập phải là duy nhất");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void emailTrungThiBiTuChoi() {
        TestFixture.loginAs("admin");
        try {
            admin.createUser("Người trùng email", "nguoi_moi_" + System.currentTimeMillis() % 10000,
                    "an.cg@homecare.vn", "0912345678", "MatKhau123",
                    EnumSet.of(RoleCode.CAREGIVER));
            fail("Email phải là duy nhất");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void taiKhoanPhaiCoItNhatMotVaiTro() {
        TestFixture.loginAs("admin");
        try {
            admin.createUser("Không vai trò", "khong_vai_tro", "kvt@homecare.vn",
                    "0912345678", "MatKhau123", EnumSet.noneOf(RoleCode.class));
            fail("Tài khoản không vai trò thì đăng nhập vào cũng không làm gì được");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void dieuPhoiVienKhongTaoDuocTaiKhoan() {
        TestFixture.loginCoordinator();
        try {
            admin.createUser("Thử", "thu_tao_tk", "thu@homecare.vn",
                    "0912345678", "MatKhau123", EnumSet.of(RoleCode.CAREGIVER));
            fail("Chỉ quản trị viên mới tạo được tài khoản");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void doiVaiTroThiQuyenDoiTheoOLuotDangNhapSau() {
        TestFixture.loginAs("admin");
        String ten = "cn05_" + (System.currentTimeMillis() % 1000000);
        long id = admin.createUser("Kiểm thử đổi vai trò", ten, ten + "@homecare.vn",
                "0912345678", "MatKhau123", EnumSet.of(RoleCode.CAREGIVER));

        AuthService auth = new AuthService();

        SessionUser u = auth.login(ten, "MatKhau123");
        assertTrue("Mới tạo phải có vai trò điều dưỡng viên",
                u.hasRole(RoleCode.CAREGIVER));
        assertFalse("Chưa cấp thì không được có quyền điều phối",
                u.hasRole(RoleCode.COORDINATOR));

        TestFixture.loginAs("admin");
        admin.setRoles(id, EnumSet.of(RoleCode.CAREGIVER, RoleCode.COORDINATOR));
        u = auth.login(ten, "MatKhau123");
        assertTrue("Thêm xong phải có quyền điều phối", u.hasRole(RoleCode.COORDINATOR));
        assertTrue("Vai trò cũ phải còn nguyên", u.hasRole(RoleCode.CAREGIVER));

        TestFixture.loginAs("admin");
        admin.setRoles(id, EnumSet.of(RoleCode.CAREGIVER));
        u = auth.login(ten, "MatKhau123");
        assertFalse("Gỡ rồi thì không được còn quyền điều phối",
                u.hasRole(RoleCode.COORDINATOR));
        assertTrue("Nhưng vẫn phải là điều dưỡng viên", u.hasRole(RoleCode.CAREGIVER));
    }

    @Test
    public void khongDeTaiKhoanTrangVaiTro() {
        TestFixture.loginAs("admin");
        String ten = "cn05b_" + (System.currentTimeMillis() % 1000000);
        long id = admin.createUser("Thử bỏ trống vai trò", ten, ten + "@homecare.vn",
                "0912345679", "MatKhau123", EnumSet.of(RoleCode.CAREGIVER));
        try {
            admin.setRoles(id, EnumSet.noneOf(RoleCode.class));
            fail("Phải chặn khi bỏ trống toàn bộ vai trò");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void nguoiNhaKhongXemDuocNguoiBenhKhongThuocVeMinh() {

        long otherPatient = TestFixture.ensureSecondPatient();
        TestFixture.loginAs("nn_hoa");
        try {
            family.upcomingShifts(otherPatient, 10);
            fail("Không được xem người bệnh không có liên kết");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiNhaKhongThayDonGiaCuaNguoiChamSoc() {
        TestFixture.loginAs("nn_hoa");
        List<Patient> mine = family.myPatients();
        assumeTrue("Tài khoản mẫu phải có liên kết người thân", !mine.isEmpty());

        Caregiver g = family.currentCaregiver(mine.get(0).patientId);
        if (g != null) {
            assertEquals("Đơn giá phải được che khỏi người nhà", null, g.hourlyRate);
        }
    }

    @Test
    public void nguoiChamSocKhongDungDuocChucNangCuaNguoiNha() {
        TestFixture.loginCaregiverAn();
        try {
            family.myPatients();
            fail("Người chăm sóc không có quyền của người nhà");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    private Patient newPatient(String name) {
        Patient p = new Patient();
        p.fullName = name;
        p.gender = Gender.MALE;
        p.dateOfBirth = LocalDate.of(1950, 5, 5);
        p.status = EntityStatus.ACTIVE;
        return p;
    }

    private PatientContact newContact(long patientId, String name, boolean primary) {
        PatientContact k = new PatientContact();
        k.patientId = patientId;
        k.fullName = name;
        k.relationship = Relationship.SON;
        k.phone = "0912345678";
        k.isPrimary = primary;
        k.canViewCare = true;
        return k;
    }

    private PlanTask task(String name, boolean mandatory) {
        PlanTask t = new PlanTask();
        t.taskName = name;
        t.mandatory = mandatory;
        return t;
    }

    private long newPendingRequest() {
        return requests.create(TestFixture.ensurePatient(), serviceTypeId("BASIC_CARE"),
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(30),
                new BigDecimal("4"), new BigDecimal("100000"), "Yêu cầu kiểm thử");
    }

    private long newApprovedRequest() {
        long id = newPendingRequest();
        requests.changeStatus(id, RequestStatus.APPROVED, "Duyệt để kiểm thử");
        return id;
    }

    private int serviceTypeId(String code) {
        long id = Tx.read(c -> Sql.queryLong(c,
                "SELECT service_type_id FROM service_types WHERE service_code = ?", code));
        return (int) id;
    }

    private int skillId(String code) {
        long id = Tx.read(c -> Sql.queryLong(c,
                "SELECT skill_id FROM skills WHERE skill_code = ?", code));
        return (int) id;
    }
}
