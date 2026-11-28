package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.dao.LookupDao;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.SessionUser;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.ProfileService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class ProfileAndEditFlowTest {

    private final ProfileService profile = new ProfileService();
    private final PatientService patients = new PatientService();
    private final CaregiverService caregivers = new CaregiverService();
    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftDao shiftDao = new ShiftDao();
    private final LookupDao lookup = new LookupDao();

    @BeforeClass
    public static void kiemTraKetNoi() {
        TestDb.init();
        assumeTrue("Bỏ qua: không kết nối được cơ sở dữ liệu", TestDb.isAvailable());
    }

    @Before
    public void dangNhap() {
        TestFixture.loginCoordinator();
    }

    @Test
    public void cn04_docDuocThongTinCaNhanCuaChinhMinh() {
        ProfileService.MyProfile m = profile.myProfile();
        assertNotNull("Phải đọc được hồ sơ của người đang đăng nhập", m);
        assertEquals(Session.userId(), m.userId);
        assertNotNull("Tên đăng nhập không được rỗng", m.username);
        assertNotNull("Họ tên không được rỗng", m.fullName);
        assertNotNull("Phải trả về danh sách vai trò để màn hình hiện đúng", m.roles);
    }

    @Test
    public void cn04_suaHoTenVaSoDienThoaiRoiDocLaiDungGiaTriMoi() {
        ProfileService.MyProfile truoc = profile.myProfile();
        String tenMoi = truoc.fullName + " (đã sửa)";
        String sdtMoi = "0912345678";
        try {
            profile.updateMyProfile(tenMoi, sdtMoi, truoc.avatarUrl,
                    truoc.addressLine, truoc.districtId);
            ProfileService.MyProfile sau = profile.myProfile();
            assertEquals(tenMoi, sau.fullName);
            assertEquals(sdtMoi, sau.phone);
        } finally {
            profile.updateMyProfile(truoc.fullName, truoc.phone, truoc.avatarUrl,
                    truoc.addressLine, truoc.districtId);
        }
    }

    @Test
    public void cn04_khongSuaDuocTenDangNhapVaEmailQuaDuongNay() {

        ProfileService.MyProfile truoc = profile.myProfile();
        try {
            profile.updateMyProfile(truoc.fullName, "0900000000", null, null, null);
            ProfileService.MyProfile sau = profile.myProfile();
            assertEquals("Tên đăng nhập phải giữ nguyên", truoc.username, sau.username);
            assertEquals("Email phải giữ nguyên", truoc.email, sau.email);
        } finally {
            profile.updateMyProfile(truoc.fullName, truoc.phone, truoc.avatarUrl,
                    truoc.addressLine, truoc.districtId);
        }
    }

    @Test
    public void cn04_soDienThoaiSaiDinhDangThiBiTuChoi() {
        ProfileService.MyProfile truoc = profile.myProfile();
        try {
            profile.updateMyProfile(truoc.fullName, "12345", null, null, null);
            fail("Phải từ chối số điện thoại sai định dạng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
        assertEquals("Hồ sơ phải còn nguyên sau khi bị từ chối",
                truoc.phone, profile.myProfile().phone);
    }

    @Test
    public void cn04_boTrongHoTenThiBiTuChoi() {
        ProfileService.MyProfile truoc = profile.myProfile();
        try {
            profile.updateMyProfile("   ", truoc.phone, null, null, null);
            fail("Phải từ chối họ tên rỗng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
        assertEquals(truoc.fullName, profile.myProfile().fullName);
    }

    @Test
    public void cn04_quanHuyenKhongCoTrongDanhMucThiBiTuChoi() {
        ProfileService.MyProfile truoc = profile.myProfile();
        try {
            profile.updateMyProfile(truoc.fullName, truoc.phone, null, "Số 1 đường A", 999999);
            fail("Phải từ chối quận huyện không có trong danh mục");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void cn04_datDuocDiaChiTheoDanhMucRoiDocLaiKemTenQuanVaTinh() {
        List<LookupDao.Item> tinh = lookup.provinces();
        assumeTrue("Cần dữ liệu danh mục tỉnh", !tinh.isEmpty());
        List<LookupDao.Item> quan = lookup.districts((int) tinh.get(0).id);
        assumeTrue("Cần dữ liệu danh mục quận huyện", !quan.isEmpty());

        ProfileService.MyProfile truoc = profile.myProfile();
        try {
            profile.updateMyProfile(truoc.fullName, truoc.phone, null,
                    "Số 10 đường Thử Nghiệm", (int) quan.get(0).id);
            ProfileService.MyProfile sau = profile.myProfile();
            assertEquals("Số 10 đường Thử Nghiệm", sau.addressLine);
            assertEquals(Integer.valueOf((int) quan.get(0).id), sau.districtId);
            assertNotNull("Phải tra sẵn tên quận cho màn hình", sau.districtName);
            assertNotNull("Phải tra sẵn tên tỉnh cho màn hình", sau.provinceName);
        } finally {
            profile.updateMyProfile(truoc.fullName, truoc.phone, truoc.avatarUrl,
                    truoc.addressLine, truoc.districtId);
        }
    }

    @Test
    public void cn04_goDuocDiaChiVeTrangThaiDeTrong() {
        ProfileService.MyProfile truoc = profile.myProfile();
        try {
            profile.updateMyProfile(truoc.fullName, truoc.phone, null, null, null);
            ProfileService.MyProfile sau = profile.myProfile();
            assertNull("Địa chỉ để trống là trạng thái hợp lệ", sau.addressLine);
            assertNull(sau.districtId);
        } finally {
            profile.updateMyProfile(truoc.fullName, truoc.phone, truoc.avatarUrl,
                    truoc.addressLine, truoc.districtId);
        }
    }

    @Test
    public void cn04_suaXongThiPhienDangMoCungCapNhatTheo() {

        ProfileService.MyProfile truoc = profile.myProfile();
        String tenMoi = "Tên Hiện Trên Thanh Tiêu Đề";
        try {
            profile.updateMyProfile(tenMoi, truoc.phone, null,
                    truoc.addressLine, truoc.districtId);
            SessionUser u = Session.user();
            assertEquals(tenMoi, u.fullName);
        } finally {
            profile.updateMyProfile(truoc.fullName, truoc.phone, truoc.avatarUrl,
                    truoc.addressLine, truoc.districtId);
        }
    }

    @Test
    public void cn04_moiNguoiChiSuaDuocHoSoCuaChinhMinh() {

        ProfileService.MyProfile cuaDieuPhoi = profile.myProfile();
        TestFixture.loginCaregiverAn();
        ProfileService.MyProfile cuaNguoiChamSoc = profile.myProfile();
        assertFalse("Hai người phải ra hai hồ sơ khác nhau",
                cuaDieuPhoi.userId == cuaNguoiChamSoc.userId);

        String tenMoi = cuaNguoiChamSoc.fullName + " X";
        try {
            profile.updateMyProfile(tenMoi, cuaNguoiChamSoc.phone, null,
                    cuaNguoiChamSoc.addressLine, cuaNguoiChamSoc.districtId);
            TestFixture.loginCoordinator();
            assertEquals("Hồ sơ của người khác phải KHÔNG bị ảnh hưởng",
                    cuaDieuPhoi.fullName, profile.myProfile().fullName);
        } finally {
            TestFixture.loginCaregiverAn();
            profile.updateMyProfile(cuaNguoiChamSoc.fullName, cuaNguoiChamSoc.phone,
                    cuaNguoiChamSoc.avatarUrl, cuaNguoiChamSoc.addressLine,
                    cuaNguoiChamSoc.districtId);
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn04_suaThongTinCaNhanDuocGhiNhatKyThaoTac() {
        ProfileService.MyProfile truoc = profile.myProfile();
        long soDongTruoc = demNhatKy("USER", truoc.userId);
        try {
            profile.updateMyProfile(truoc.fullName, truoc.phone, null,
                    truoc.addressLine, truoc.districtId);
            assertTrue("Đổi dữ liệu định danh phải để lại dấu vết",
                    demNhatKy("USER", truoc.userId) > soDongTruoc);
        } finally {
            profile.updateMyProfile(truoc.fullName, truoc.phone, truoc.avatarUrl,
                    truoc.addressLine, truoc.districtId);
        }
    }

    @Test
    public void cn09_suaHoSoNguoiBenhRoiDocLaiDungGiaTriMoi() {
        long id = TestFixture.ensurePatient();
        Patient p = patients.detail(id);
        String cu = p.fullName;
        try {
            p.fullName = cu + " (sửa)";
            p.phone = "0987654321";
            patients.update(p);
            Patient sau = patients.detail(id);
            assertEquals(cu + " (sửa)", sau.fullName);
            assertEquals("0987654321", sau.phone);
        } finally {
            p.fullName = cu;
            patients.update(p);
        }
    }

    @Test
    public void cn09_maHoSoKhongDoiDuocKhiSua() {
        long id = TestFixture.ensurePatient();
        Patient p = patients.detail(id);
        String maGoc = p.patientCode;
        p.patientCode = "BNSUATAY";
        patients.update(p);
        assertEquals("Mã hồ sơ là thứ bản ghi khác tham chiếu tới, không được đổi",
                maGoc, patients.detail(id).patientCode);
    }

    @Test
    public void cn09_suaHoSoNguoiBenhSaiDinhDangThiBiTuChoiVaKhongGhiGi() {
        long id = TestFixture.ensurePatient();
        Patient p = patients.detail(id);
        String tenGoc = p.fullName;
        p.phone = "abc";
        try {
            patients.update(p);
            fail("Phải từ chối số điện thoại sai định dạng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
        assertEquals("Bị từ chối thì hồ sơ phải còn nguyên",
                tenGoc, patients.detail(id).fullName);
    }

    @Test
    public void cn09_nguoiChamSocKhongSuaDuocHoSoNguoiBenh() {
        long id = TestFixture.ensurePatient();
        Patient p = patients.detail(id);
        TestFixture.loginCaregiverAn();
        try {
            patients.update(p);
            fail("Người chăm sóc không có quyền sửa hồ sơ người bệnh");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn09_suaHoSoNguoiBenhDuocGhiNhatKy() {
        long id = TestFixture.ensurePatient();
        Patient p = patients.detail(id);
        long truoc = demNhatKy("PATIENT", id);
        patients.update(p);
        assertTrue("Mọi lần sửa hồ sơ người bệnh đều phải vào nhật ký",
                demNhatKy("PATIENT", id) > truoc);
    }

    @Test
    public void cn21_suaHoSoNguoiChamSocRoiDocLaiDungGiaTriMoi() {
        TestFixture.loginAs("admin");
        long cgId = TestFixture.caregiverIdOf("cg_an");
        Caregiver g = caregivers.detail(cgId);
        BigDecimal donGiaGoc = g.hourlyRate;
        String gtGoc = g.bio;
        try {
            g.hourlyRate = new BigDecimal("77000");
            g.bio = "Ghi chú thử nghiệm";
            caregivers.update(g);
            Caregiver sau = caregivers.detail(cgId);
            assertEquals(0, new BigDecimal("77000").compareTo(sau.hourlyRate));
            assertEquals("Ghi chú thử nghiệm", sau.bio);
        } finally {
            g.hourlyRate = donGiaGoc;
            g.bio = gtGoc;
            caregivers.update(g);
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn21_doiDonGiaKhongLamDoiTienCuaCaDaPhanCong() {

        TestFixture.loginCoordinator();
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long shiftId = TestFixture.newShiftOn(ngay, 8, 3);
        scheduling.assign(shiftId, cgId);

        BigDecimal daChot = Tx.read(c -> Sql.queryOne(c,
                "SELECT agreed_rate FROM shift_assignments "
              + "WHERE shift_id = ? AND is_active = 1",
                rs -> rs.getBigDecimal(1), shiftId));
        assertNotNull("Ca đã phân công phải có đơn giá chốt riêng", daChot);

        TestFixture.loginAs("admin");
        Caregiver g = caregivers.detail(cgId);
        BigDecimal donGiaGoc = g.hourlyRate;
        try {
            g.hourlyRate = donGiaGoc.add(new BigDecimal("50000"));
            caregivers.update(g);
            BigDecimal sauKhiTang = Tx.read(c -> Sql.queryOne(c,
                    "SELECT agreed_rate FROM shift_assignments "
                  + "WHERE shift_id = ? AND is_active = 1",
                    rs -> rs.getBigDecimal(1), shiftId));
            assertEquals("Đơn giá của ca đã phân công phải KHÔNG đổi",
                    0, daChot.compareTo(sauKhiTang));
        } finally {
            g.hourlyRate = donGiaGoc;
            caregivers.update(g);
            TestFixture.loginCoordinator();
            huyNeuCon(shiftId);
        }
    }

    @Test
    public void cn21_chiQuanTriMoiSuaDuocHoSoNguoiChamSoc() {
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.loginAs("admin");
        Caregiver g = caregivers.detail(cgId);
        TestFixture.loginCoordinator();
        try {
            caregivers.update(g);
            fail("Điều phối viên không được sửa hồ sơ nhân sự");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
        TestFixture.loginCaregiverAn();
        try {
            caregivers.update(g);
            fail("Người chăm sóc không được tự sửa hồ sơ nghề nghiệp của mình");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn21_donGiaAmHoacQuaCaoThiBiTuChoi() {
        TestFixture.loginAs("admin");
        long cgId = TestFixture.caregiverIdOf("cg_an");
        Caregiver g = caregivers.detail(cgId);
        BigDecimal goc = g.hourlyRate;
        try {
            g.hourlyRate = new BigDecimal("-1000");
            try {
                caregivers.update(g);
                fail("Đơn giá âm phải bị từ chối");
            } catch (AppException e) {
                assertEquals(ErrorCode.VALIDATION, e.code());
            }
            assertEquals("Bị từ chối thì đơn giá phải còn nguyên",
                    0, goc.compareTo(caregivers.detail(cgId).hourlyRate));
        } finally {
            g.hourlyRate = goc;
            caregivers.update(g);
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn21_suaHoSoNguoiChamSocDuocGhiNhatKy() {
        TestFixture.loginAs("admin");
        long cgId = TestFixture.caregiverIdOf("cg_an");
        Caregiver g = caregivers.detail(cgId);
        long truoc = demNhatKy("CAREGIVER", cgId);
        try {
            caregivers.update(g);
            assertTrue("Sửa hồ sơ nhân sự phải để lại dấu vết",
                    demNhatKy("CAREGIVER", cgId) > truoc);
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn28_xemLichTheoNgayTraVeDungCaCuaNgayDo() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long shiftId = TestFixture.newShiftOn(ngay, 9, 2);
        try {
            List<Shift> trongNgay = Tx.read(c -> shiftDao.byDay(c, ngay, false, 500));
            boolean thay = false;
            for (Shift s : trongNgay) {
                assertEquals("Lịch theo ngày không được lẫn ca của ngày khác",
                        ngay, s.startAt.toLocalDate());
                if (s.shiftId == shiftId) {
                    thay = true;
                }
            }
            assertTrue("Ca vừa tạo phải xuất hiện trong lịch của ngày đó", thay);
        } finally {
            huyNeuCon(shiftId);
        }
    }

    @Test
    public void cn28_locChiHienCaChuaCoNguoiThiKhongLayCaDaPhanCong() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long chuaAi = TestFixture.newShiftOn(ngay, 8, 2);
        long daGiao = TestFixture.newShiftOn(ngay, 14, 2);
        try {
            scheduling.assign(daGiao, cgId);
            List<Shift> chuaPhanCong = Tx.read(c -> shiftDao.byDay(c, ngay, true, 500));
            boolean thayChuaAi = false;
            for (Shift s : chuaPhanCong) {
                assertFalse("Bộ lọc chưa phân công không được trả về ca đã có người",
                        s.shiftId == daGiao);
                if (s.shiftId == chuaAi) {
                    thayChuaAi = true;
                }
            }
            assertTrue("Ca chưa có ai phải hiện khi bật bộ lọc", thayChuaAi);
        } finally {
            huyNeuCon(chuaAi);
            huyNeuCon(daGiao);
        }
    }

    @Test
    public void cn28_ngayKhongCoCaNaoThiTraVeDanhSachRongChuKhongLoi() {
        LocalDate xaTit = LocalDate.of(2098, 1, 15);
        List<Shift> r = Tx.read(c -> shiftDao.byDay(c, xaTit, false, 500));
        assertNotNull("Phải trả về danh sách rỗng, không được trả null", r);
        assertTrue("Ngày không có ca nào thì danh sách phải rỗng", r.isEmpty());
    }

    @Test
    public void cn28_caDaHuyKhongConHienTrenLich() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long shiftId = TestFixture.newShiftOn(ngay, 10, 2);
        scheduling.cancelShift(shiftId, "Thử xem ca huỷ có còn trên lịch");

        for (Shift s : Tx.read(c -> shiftDao.byDay(c, ngay, false, 500))) {
            assertFalse("Ca đã huỷ không được hiện trên lịch điều phối",
                    s.shiftId == shiftId);
        }
    }

    @Test
    public void cn28_lichTheoNgayKemTenNguoiBenhVaNguoiChamSocDeManHinhKhongPhaiTruyVanLai() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long shiftId = TestFixture.newShiftOn(ngay, 8, 2);
        try {
            scheduling.assign(shiftId, cgId);
            Shift tim = null;
            for (Shift s : Tx.read(c -> shiftDao.byDay(c, ngay, false, 500))) {
                if (s.shiftId == shiftId) {
                    tim = s;
                }
            }
            assertNotNull(tim);
            assertNotNull("Thiếu tên người bệnh thì màn hình phải gọi thêm một truy vấn "
                    + "cho mỗi dòng", tim.patientName);
            assertNotNull("Thiếu tên người chăm sóc cũng vậy", tim.caregiverName);
        } finally {
            huyNeuCon(shiftId);
        }
    }

    @Test
    public void cn28_demDuocSoCaChuaCoNguoiTuMotNgayTroDi() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        int truoc = Tx.read(c -> shiftDao.countUnassignedFrom(c, ngay));
        long shiftId = TestFixture.newShiftOn(ngay, 8, 2);
        try {
            int sau = Tx.read(c -> shiftDao.countUnassignedFrom(c, ngay));
            assertEquals("Thêm một ca chưa có ai thì số đếm phải tăng đúng một",
                    truoc + 1, sau);
        } finally {
            huyNeuCon(shiftId);
        }
    }

    private void huyNeuCon(long shiftId) {
        try {
            TestFixture.loginCoordinator();
            scheduling.cancelShift(shiftId, "Dọn dữ liệu kiểm thử");
        } catch (RuntimeException bo_qua) {

        }
    }

    private long demNhatKy(String entity, long id) {
        return Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM audit_logs WHERE entity_type = ? AND entity_id = ?",
                entity, id));
    }
}
