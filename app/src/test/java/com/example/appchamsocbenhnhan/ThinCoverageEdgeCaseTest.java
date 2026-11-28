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
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.AuditLog;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.data.model.Incident;
import com.example.appchamsocbenhnhan.data.model.IncidentUpdate;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.IncidentType;
import com.example.appchamsocbenhnhan.domain.model.Relationship;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.model.UserStatus;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class ThinCoverageEdgeCaseTest {

    private final IncidentService incidents = new IncidentService();
    private final CaregiverService caregivers = new CaregiverService();
    private final PatientService patients = new PatientService();
    private final SchedulingService scheduling = new SchedulingService();
    private final AdminService admin = new AdminService();
    private final FamilyService family = new FamilyService();
    private final ShiftDao shiftDao = new ShiftDao();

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
    public void cn41_thoiDiemXayRaOTuongLaiThiBiChan() {
        long patientId = TestFixture.ensurePatient();
        TestFixture.loginCaregiverAn();
        try {
            incidents.report(patientId, null, IncidentType.FALL, Severity.LOW,
                    ServerClock.now().plusDays(1), "Thử báo sự cố ở tương lai");
            fail("Sự cố chưa xảy ra thì không được báo");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn41_moTaDienBienDeTrongThiBiChan() {
        long patientId = TestFixture.ensurePatient();
        TestFixture.loginCaregiverAn();
        try {
            incidents.report(patientId, null, IncidentType.FEVER, Severity.LOW,
                    ServerClock.now().minusMinutes(10), "   ");
            fail("Sự cố không có mô tả thì người xử lý không biết đã xảy ra chuyện gì");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn41_thieuLoaiHoacThieuMucDoThiBiChan() {
        long patientId = TestFixture.ensurePatient();
        TestFixture.loginCaregiverAn();
        try {
            try {
                incidents.report(patientId, null, null, Severity.LOW,
                        ServerClock.now().minusMinutes(5), "Không chọn loại sự cố");
                fail("Thiếu loại sự cố phải bị chặn");
            } catch (AppException e) {
                assertEquals(ErrorCode.VALIDATION, e.code());
            }
            try {
                incidents.report(patientId, null, IncidentType.OTHER, null,
                        ServerClock.now().minusMinutes(5), "Không chọn mức độ");
                fail("Thiếu mức độ nghiêm trọng phải bị chặn");
            } catch (AppException e) {
                assertEquals(ErrorCode.VALIDATION, e.code());
            }
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn41_baoSuCoRoiDocLaiDayDuThongTinDaGhi() {
        long patientId = TestFixture.ensurePatient();
        TestFixture.loginCaregiverAn();
        LocalDateTime luc = ServerClock.now().minusMinutes(30);
        long id;
        try {
            id = incidents.report(patientId, null, IncidentType.DIZZINESS, Severity.MEDIUM,
                    luc, "Người bệnh choáng khi đứng lên, đã cho ngồi nghỉ");
        } finally {
            TestFixture.loginCoordinator();
        }
        Incident i = incidents.byId(id);
        assertNotNull(i);
        assertEquals(IncidentType.DIZZINESS, i.type);
        assertEquals(Severity.MEDIUM, i.severity);
        assertEquals("Sự cố mới phải ở trạng thái mở", IncidentStatus.OPEN, i.status);
        assertNotNull("Phải ghi lại người báo để biết hỏi ai", i.reporterName);
    }

    @Test
    public void cn42_mucNghiemTrongThiDieuPhoiVienDuocBaoNgayConMucThapThiKhong() {
        long patientId = TestFixture.ensurePatient();
        long dieuPhoi = TestDb.userIdOf("dieuphoi1");

        TestFixture.loginCaregiverAn();
        long truocKhiBaoNhe = demThongBao(dieuPhoi);
        incidents.report(patientId, null, IncidentType.OTHER, Severity.LOW,
                ServerClock.now().minusMinutes(5), "Chuyện nhỏ, ghi lại cho đủ");
        long sauKhiBaoNhe = demThongBao(dieuPhoi);

        incidents.report(patientId, null, IncidentType.FALL, Severity.CRITICAL,
                ServerClock.now().minusMinutes(2), "Người bệnh té, có vết thương ở đầu");
        long sauKhiBaoNang = demThongBao(dieuPhoi);
        TestFixture.loginCoordinator();

        assertEquals("Mức thấp không nên làm điều phối viên bị nhiễu thông báo",
                truocKhiBaoNhe, sauKhiBaoNhe);
        assertTrue("Mức nghiêm trọng PHẢI báo ngay", sauKhiBaoNang > sauKhiBaoNhe);
    }

    @Test
    public void cn43_dienBienGhiDuNguoiThucHienVaThoiDiemOTungMoc() {
        long id = taoSuCo(Severity.MEDIUM, "Sự cố để kiểm tra diễn biến");

        incidents.takeOwnership(id);
        assertEquals("Nhận xử lý phải tự chuyển trạng thái",
                IncidentStatus.INVESTIGATING, incidents.byId(id).status);
        incidents.changeStatus(id, IncidentStatus.RESOLVED, "Đã xử lý, người bệnh ổn định");

        List<IncidentUpdate> mocs = incidents.timeline(id);
        assertTrue("Diễn biến phải có ít nhất hai mốc", mocs.size() >= 2);
        for (IncidentUpdate u : mocs) {
            assertNotNull("Mỗi mốc phải biết ai làm", u.updatedByName);
            assertNotNull("Mỗi mốc phải biết làm việc gì", u.toStatus);
        }
    }

    @Test
    public void cn43_chuyenNguoiXuLyDuocNhungMoiLanDeuPhaiDeLaiMotMocDienBien() {

        long id = taoSuCo(Severity.LOW, "Sự cố để kiểm tra chuyển người xử lý");
        incidents.takeOwnership(id);
        int mocSauLanDau = incidents.timeline(id).size();
        incidents.takeOwnership(id);
        assertTrue("Mỗi lần nhận xử lý phải để lại một mốc diễn biến",
                incidents.timeline(id).size() > mocSauLanDau);
        assertEquals("Sự cố đã đóng thì mới không nhận lại được",
                IncidentStatus.INVESTIGATING, incidents.byId(id).status);
    }

    @Test
    public void cn43_suCoDaDongThiKhongNhanXuLyLaiDuoc() {
        long id = taoSuCo(Severity.LOW, "Sự cố để kiểm tra nhận lại sau khi đóng");
        incidents.takeOwnership(id);
        incidents.changeStatus(id, IncidentStatus.RESOLVED, "Đã xử lý");
        incidents.changeStatus(id, IncidentStatus.CLOSED, "Đóng lại");
        try {
            incidents.takeOwnership(id);
            fail("Sự cố đã đóng thì không nhận xử lý lại được");
        } catch (AppException e) {
            assertTrue(e.code() == ErrorCode.BUSINESS_RULE || e.code() == ErrorCode.CONFLICT);
        }
    }

    @Test
    public void cn43_nguoiChamSocKhongDoiDuocTrangThaiSuCo() {
        long id = taoSuCo(Severity.LOW, "Sự cố để kiểm tra quyền");
        TestFixture.loginCaregiverAn();
        try {
            incidents.changeStatus(id, IncidentStatus.RESOLVED, "Tự kết luận");
            fail("Kết luận sự cố là việc của điều phối viên");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn45_locTheoMucDoChiTraVeSuCoTuMucDoDoTroLen() {
        taoSuCo(Severity.LOW, "Nhẹ");
        taoSuCo(Severity.HIGH, "Nặng");
        List<Incident> tuCaoTroLen = incidents.list(null, Severity.HIGH, 200);
        assertFalse("Phải có sự cố mức cao", tuCaoTroLen.isEmpty());
        for (Incident i : tuCaoTroLen) {
            assertTrue("Bộ lọc mức độ không được trả về sự cố nhẹ hơn mức đã chọn",
                    i.severity == Severity.HIGH || i.severity == Severity.CRITICAL);
        }
    }

    @Test
    public void cn45_locTheoTrangThaiChiTraVeSuCoDungTrangThaiDo() {
        long id = taoSuCo(Severity.MEDIUM, "Sự cố để lọc theo trạng thái");
        incidents.takeOwnership(id);
        for (Incident i : incidents.list(IncidentStatus.INVESTIGATING, null, 200)) {
            assertEquals(IncidentStatus.INVESTIGATING, i.status);
        }
    }

    @Test
    public void cn50_demSuCoConMoKhongTinhSuCoDaDong() {
        long id = taoSuCo(Severity.LOW, "Sự cố để kiểm tra số đếm");
        int khiConMo = incidents.countOpen();
        incidents.takeOwnership(id);
        incidents.changeStatus(id, IncidentStatus.RESOLVED, "Đã xử lý xong");
        incidents.changeStatus(id, IncidentStatus.CLOSED, "Đóng lại");
        int sauKhiDong = incidents.countOpen();
        assertTrue("Đóng một sự cố thì số đang mở phải giảm", sauKhiDong < khiConMo);
    }

    @Test
    public void cn23_ngayHetHanTruocNgayCapThiBiChan() {
        TestFixture.loginAs("admin");
        long cgId = TestFixture.caregiverIdOf("cg_an");
        Certificate t = new Certificate();
        t.caregiverId = cgId;
        t.certificateName = "Chứng chỉ thử nghiệm ngày sai";
        t.issuedBy = "Trung tâm thử nghiệm";
        t.issueDate = LocalDate.of(2026, 6, 1);
        t.expiryDate = LocalDate.of(2026, 1, 1);
        try {
            caregivers.addCertificate(t);
            fail("Ngày hết hạn trước ngày cấp là vô lý, phải bị chặn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn23_chungChiKhongCoHanDungVanLuuDuoc() {

        TestFixture.loginAs("admin");
        long cgId = TestFixture.caregiverIdOf("cg_an");
        Certificate t = new Certificate();
        t.caregiverId = cgId;
        t.certificateName = "Chứng chỉ không ghi hạn";
        t.issuedBy = "Trung tâm thử nghiệm";
        t.issueDate = LocalDate.of(2025, 1, 1);
        t.expiryDate = null;
        try {
            long id = caregivers.addCertificate(t);
            assertTrue(id > 0);
            boolean thay = false;
            for (Certificate c : caregivers.certificatesOf(cgId)) {
                if (c.certificateId == id) {
                    thay = true;
                    assertFalse("Không có hạn thì không được coi là đã hết hạn", c.isExpired());
                }
            }
            assertTrue("Chứng chỉ vừa thêm phải đọc lại được", thay);
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn23_tenChungChiDeTrongThiBiChan() {
        TestFixture.loginAs("admin");
        Certificate t = new Certificate();
        t.caregiverId = TestFixture.caregiverIdOf("cg_an");
        t.certificateName = null;
        t.issueDate = LocalDate.of(2025, 1, 1);
        try {
            caregivers.addCertificate(t);
            fail("Chứng chỉ không có tên thì không tra cứu được, phải bị chặn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn24_nguoiChamSocKhongTuChuyenMinhSangNgungHoatDong() {
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.loginCaregiverAn();
        try {
            caregivers.changeStatus(cgId, CaregiverStatus.INACTIVE, "Tự cho mình nghỉ việc");
            fail("Ngừng hoạt động là quyết định nhân sự, không tự làm được");
        } catch (AppException e) {
            assertTrue(e.code() == ErrorCode.PERMISSION || e.code() == ErrorCode.BUSINESS_RULE);
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn24_doiTrangThaiDuocGhiVaoLichSuKemLyDo() {
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.loginCaregiverAn();
        try {
            caregivers.changeStatus(cgId, CaregiverStatus.BUSY, "Đang có việc riêng");
            caregivers.changeStatus(cgId, CaregiverStatus.AVAILABLE, "Đã xong việc");
            long soDong = Tx.read(c -> Sql.queryLong(c,
                    "SELECT COUNT(*) FROM caregiver_status_history WHERE caregiver_id = ?",
                    cgId));
            assertTrue("Mọi lần đổi trạng thái đều phải có dòng lịch sử", soDong >= 2);
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn34_doiLichSangKhungGioTrungVoiCaKhacCuaNguoiDangGiuThiBiChan() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long caSang = TestFixture.newShiftOn(ngay, 8, 2);
        long caChieu = TestFixture.newShiftOn(ngay, 14, 2);
        try {
            scheduling.assign(caSang, cgId);
            scheduling.assign(caChieu, cgId);
            try {
                scheduling.reschedule(caChieu,
                        ngay.atTime(8, 30), ngay.atTime(10, 30));
                fail("Dời ca chiều vào giờ ca sáng là tạo ra trùng giờ, phải bị chặn");
            } catch (AppException e) {
                assertTrue(e.code() == ErrorCode.BUSINESS_RULE || e.code() == ErrorCode.CONFLICT);
            }
            Shift sau = Tx.read(c -> shiftDao.byId(c, caChieu));
            assertEquals("Bị chặn thì giờ ca phải còn nguyên", 14, sau.startAt.getHour());
        } finally {
            huyNeuCon(caSang);
            huyNeuCon(caChieu);
        }
    }

    @Test
    public void cn34_doiLichVeQuaKhuThiBiChan() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long shiftId = TestFixture.newShiftOn(ngay, 8, 2);
        try {

            LocalDate daQua = ServerClock.today().minusDays(3);
            try {
                scheduling.reschedule(shiftId, daQua.atTime(8, 0), daQua.atTime(10, 0));
                fail("Dời ca tới lúc không còn bấm bắt đầu được thì phải bị chặn");
            } catch (AppException e) {
                assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            }
            Shift vanNguyen = Tx.read(c -> shiftDao.byId(c, shiftId));
            assertEquals("Bị chặn thì ngày của ca phải còn nguyên",
                    ngay, vanNguyen.startAt.toLocalDate());
        } finally {
            huyNeuCon(shiftId);
        }
    }

    @Test
    public void cn34_doiLichHopLeThiGhiNhanGioMoiVaGiuNguyenNguoiDangGiuCa() {
        long patientId = TestFixture.ensurePatient();
        long cgId = TestFixture.caregiverIdOf("cg_an");
        TestFixture.clearSchedulingExtras(patientId, cgId);
        LocalDate ngay = TestFixture.nextFreeDate();
        long shiftId = TestFixture.newShiftOn(ngay, 8, 2);
        try {
            scheduling.assign(shiftId, cgId);
            scheduling.reschedule(shiftId, ngay.atTime(15, 0), ngay.atTime(17, 0));
            Shift sau = Tx.read(c -> shiftDao.byId(c, shiftId));
            assertEquals(15, sau.startAt.getHour());
            assertNotNull("Đổi giờ không được làm mất người đang giữ ca", sau.caregiverId);
            assertEquals(Long.valueOf(cgId), sau.caregiverId);
        } finally {
            huyNeuCon(shiftId);
        }
    }

    @Test
    public void cn06_taiKhoanBiKhoaThiKhongDangNhapDuocVaMoLaiThiVaoDuoc() {
        TestFixture.loginAs("admin");
        long uid = TestDb.userIdOf("cg_cuong");
        try {
            admin.setUserStatus(uid, UserStatus.LOCKED);

            try {
                new com.example.appchamsocbenhnhan.data.dao.AuthDao()
                        .login("cg_cuong", TestDb.SEED_PASSWORD);
                fail("Tài khoản bị khoá phải không đăng nhập được");
            } catch (AppException e) {
                assertEquals(ErrorCode.AUTH, e.code());
            }
            admin.setUserStatus(uid, UserStatus.ACTIVE);
            assertNotNull("Mở khoá rồi phải vào lại được",
                    new com.example.appchamsocbenhnhan.data.dao.AuthDao()
                            .login("cg_cuong", TestDb.SEED_PASSWORD));
        } finally {
            TestFixture.loginAs("admin");
            admin.setUserStatus(uid, UserStatus.ACTIVE);
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn52_nhatKyGhiDuNguoiThaoTacLoaiViecVaThoiDiem() {
        long patientId = TestFixture.ensurePatient();
        Patient p = patients.detail(patientId);
        patients.update(p);

        TestFixture.loginAs("admin");
        try {
            List<AuditLog> gan = admin.auditLog(null, null, 50);
            assertFalse("Nhật ký không được rỗng sau khi vừa có thao tác", gan.isEmpty());
            AuditLog l = gan.get(0);
            assertNotNull("Phải biết ai làm", l.userName);
            assertNotNull("Phải biết làm việc gì", l.action);
            assertNotNull("Phải biết làm lúc nào", l.createdAt);
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn52_nguoiKhongPhaiQuanTriThiKhongDocDuocNhatKy() {
        try {
            admin.auditLog(null, null, 10);
            fail("Nhật ký thao tác chỉ quản trị viên xem được");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void cn10_ngungRoiMoLaiHoSoThiTrangThaiVeDungVaKhongMatDuLieu() {
        long patientId = TestFixture.freshPatient();
        Patient truoc = patients.detail(patientId);
        patients.deactivate(patientId);
        assertEquals(EntityStatus.INACTIVE, patients.detail(patientId).status);
        patients.reactivate(patientId);
        Patient sau = patients.detail(patientId);
        assertEquals(EntityStatus.ACTIVE, sau.status);
        assertEquals("Ngừng rồi mở lại không được làm mất thông tin hồ sơ",
                truoc.fullName, sau.fullName);
        assertEquals(truoc.patientCode, sau.patientCode);
    }

    @Test
    public void cn10_hoSoDaNgungThiKhongNgungLaiLanHai() {
        long patientId = TestFixture.freshPatient();
        patients.deactivate(patientId);
        try {
            patients.deactivate(patientId);
            fail("Hồ sơ đã ngừng thì không ngừng lại được, nếu không nhật ký sẽ có "
                    + "hai dòng ngừng cho một lần ngừng thật");
        } catch (AppException e) {
            assertTrue(e.code() == ErrorCode.BUSINESS_RULE || e.code() == ErrorCode.VALIDATION);
        } finally {
            patients.reactivate(patientId);
        }
    }

    @Test
    public void cn11_datNguoiLienHeChinhMoiThiNguoiCuTuMatVaiTroChinh() {
        long patientId = TestFixture.freshPatient();
        long id1 = themNguoiLienHe(patientId, "Người liên hệ Một", true);
        long id2 = themNguoiLienHe(patientId, "Người liên hệ Hai", true);

        int soChinh = 0;
        for (PatientContact c : patients.contacts(patientId)) {
            if (c.isPrimary) {
                soChinh++;
                assertEquals("Người chính phải là người vừa đặt", id2, c.contactId);
            }
        }
        assertEquals("Mỗi người bệnh chỉ được có đúng một người liên hệ chính",
                1, soChinh);
        assertTrue(id1 != id2);
    }

    @Test
    public void cn11_soDienThoaiNguoiLienHeSaiDinhDangThiBiChan() {
        long patientId = TestFixture.freshPatient();
        PatientContact c = new PatientContact();
        c.patientId = patientId;
        c.fullName = "Người liên hệ sai số";
        c.relationship = Relationship.SON;
        c.phone = "12";
        try {
            patients.saveContact(c);
            fail("Số điện thoại người liên hệ sai định dạng thì gọi không được, phải chặn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void cn12_lichSuChamSocCuaNguoiBenhSapTheoThoiGianGanNhatTruoc() {
        long patientId = TestFixture.ensurePatient();
        List<Shift> ls = Tx.read(c -> shiftDao.forPatient(c, patientId, 20));
        assertNotNull(ls);
        for (int i = 1; i < ls.size(); i++) {
            assertFalse("Lịch sử phải xếp ca gần nhất lên trước",
                    ls.get(i).startAt.isAfter(ls.get(i - 1).startAt));
        }
    }

    @Test
    public void cn47_nguoiNhaChiXemDuocLichCuaNguoiThanMinh() {
        long patientId = TestFixture.ensurePatient();
        TestFixture.ensureFamilyLink(patientId);
        long khongLienKet = TestFixture.ensureSecondPatient();

        TestFixture.loginAs("nn_hoa");
        try {
            assertNotNull("Phải xem được lịch của người thân",
                    family.upcomingShifts(patientId, 10));
            try {
                family.upcomingShifts(khongLienKet, 10);
                fail("Không được xem lịch của người bệnh không liên kết với mình");
            } catch (AppException e) {
                assertEquals(ErrorCode.PERMISSION, e.code());
            }
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void cn48_nguoiNhaXemNguoiDangChamSocNhungKhongThayDonGia() {
        long patientId = TestFixture.ensurePatient();
        TestFixture.ensureFamilyLink(patientId);
        TestFixture.loginAs("nn_hoa");
        try {
            Caregiver g = family.currentCaregiver(patientId);
            if (g != null) {
                assertTrue("Người nhà không được thấy đơn giá theo giờ",
                        g.hourlyRate == null
                                || g.hourlyRate.compareTo(java.math.BigDecimal.ZERO) == 0);
            }
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    private long taoSuCo(Severity muc, String moTa) {
        long patientId = TestFixture.ensurePatient();
        TestFixture.loginCaregiverAn();
        try {
            return incidents.report(patientId, null, IncidentType.OTHER, muc,
                    ServerClock.now().minusMinutes(15), moTa);
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    private long themNguoiLienHe(long patientId, String ten, boolean chinh) {
        PatientContact c = new PatientContact();
        c.patientId = patientId;
        c.fullName = ten;
        c.relationship = Relationship.SON;
        c.phone = "0901234567";
        c.isPrimary = chinh;
        c.canViewCare = true;
        return patients.saveContact(c);
    }

    private long demThongBao(long userId) {
        return Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM notifications WHERE user_id = ?", userId));
    }

    private void huyNeuCon(long shiftId) {
        try {
            TestFixture.loginCoordinator();
            scheduling.cancelShift(shiftId, "Dọn dữ liệu kiểm thử");
        } catch (RuntimeException bo_qua) {

        }
    }
}
