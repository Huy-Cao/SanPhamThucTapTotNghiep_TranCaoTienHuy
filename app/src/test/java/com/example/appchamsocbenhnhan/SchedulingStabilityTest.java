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
import com.example.appchamsocbenhnhan.data.model.Availability;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.data.model.LeaveRequest;
import com.example.appchamsocbenhnhan.data.model.OpenShift;
import com.example.appchamsocbenhnhan.data.model.PatientPreference;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.ShiftClaim;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.ClaimStatus;
import com.example.appchamsocbenhnhan.domain.model.LeaveStatus;
import com.example.appchamsocbenhnhan.domain.model.LeaveType;
import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.AvailabilityService;
import com.example.appchamsocbenhnhan.domain.service.LeaveService;
import com.example.appchamsocbenhnhan.domain.service.PreferenceService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftMarketService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public class SchedulingStabilityTest {

    private final AvailabilityService availability = new AvailabilityService();
    private final LeaveService leaves = new LeaveService();
    private final PreferenceService prefs = new PreferenceService();
    private final ShiftMarketService market = new ShiftMarketService();
    private final SchedulingService scheduling = new SchedulingService();

    private static long cgAn;

    private static long cgBinh;

    private static long cgCuong;

    private static long patientId;

    @BeforeClass
    public static void setUpClass() {
        TestDb.init();
    }

    @Before
    public void setUp() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        TestFixture.loginCoordinator();
        cgAn = TestFixture.caregiverIdOf("cg_an");
        cgBinh = TestFixture.caregiverIdOf("cg_binh");
        cgCuong = TestFixture.caregiverIdOf("cg_cuong");
        patientId = TestFixture.ensurePatient();
        TestFixture.ensureCarePlan();
        TestFixture.ensureElderlyCareSkills(cgCuong);

        TestFixture.clearSchedulingExtras(patientId, cgAn, cgBinh, cgCuong);
    }

    @Test
    public void khaiLichRanhRoiDocLaiDungGio() {

        TestFixture.loginCaregiverAn();
        availability.addWindow(cgAn, DayOfWeek.MONDAY,
                LocalTime.of(7, 30), LocalTime.of(11, 45),
                LocalDate.now().plusDays(1), "Sáng thứ Hai");

        List<Availability> list = availability.myWindows();
        assertEquals("Phải có đúng một khung giờ", 1, list.size());

        Availability a = list.get(0);
        assertEquals(DayOfWeek.MONDAY, a.day());
        assertEquals("Giờ bắt đầu phải nguyên vẹn", LocalTime.of(7, 30), a.startTime);
        assertEquals("Giờ kết thúc phải nguyên vẹn", LocalTime.of(11, 45), a.endTime);
        assertTrue("Khung mới khai phải còn hiệu lực", a.isOpen());
    }

    @Test
    public void khungGioChongLenNhauThiBiChan() {

        TestFixture.loginCaregiverAn();
        availability.addWindow(cgAn, DayOfWeek.TUESDAY, LocalTime.of(8, 0),
                LocalTime.of(12, 0), LocalDate.now().plusDays(1), null);
        try {
            availability.addWindow(cgAn, DayOfWeek.TUESDAY, LocalTime.of(11, 0),
                    LocalTime.of(15, 0), LocalDate.now().plusDays(1), null);
            fail("Phải chặn khung giờ chồng lên khung đã khai");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải nói rõ chồng lên khung nào: " + e.getMessage(),
                    e.getMessage().contains("chồng lên"));
        }
    }

    @Test
    public void haiKhungLienKeChamDauDuoiThiVanKhaiDuoc() {

        TestFixture.loginCaregiverAn();
        availability.addWindow(cgAn, DayOfWeek.WEDNESDAY, LocalTime.of(8, 0),
                LocalTime.of(12, 0), LocalDate.now().plusDays(1), null);
        availability.addWindow(cgAn, DayOfWeek.WEDNESDAY, LocalTime.of(12, 0),
                LocalTime.of(16, 0), LocalDate.now().plusDays(1), null);

        assertEquals("Phải khai được cả hai khung liền kề", 2,
                availability.myWindows().size());
    }

    @Test
    public void gioKetThucKhongSauGioBatDauThiBiChan() {
        TestFixture.loginCaregiverAn();
        try {
            availability.addWindow(cgAn, DayOfWeek.THURSDAY, LocalTime.of(22, 0),
                    LocalTime.of(6, 0), LocalDate.now().plusDays(1), null);
            fail("Phải chặn khung giờ qua đêm");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void khaiLichRanhLuiVeQuaKhuThiBiChan() {

        TestFixture.loginCaregiverAn();
        try {
            availability.addWindow(cgAn, DayOfWeek.FRIDAY, LocalTime.of(8, 0),
                    LocalTime.of(12, 0), LocalDate.now().minusDays(10), null);
            fail("Phải chặn khai lịch rảnh cho ngày đã qua");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void khongKhaiLichRanhHoNguoiKhacDuoc() {
        TestFixture.loginCaregiverAn();
        try {
            availability.addWindow(cgBinh, DayOfWeek.MONDAY, LocalTime.of(8, 0),
                    LocalTime.of(12, 0), LocalDate.now().plusDays(1), null);
            fail("Không được khai lịch rảnh hộ người khác");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void dongKhungGioThiKhongXoaMaChuyenSangHetHieuLuc() {
        TestFixture.loginCaregiverAn();
        long id = availability.addWindow(cgAn, DayOfWeek.SATURDAY, LocalTime.of(9, 0),
                LocalTime.of(13, 0), LocalDate.now().plusDays(1), null);

        availability.closeWindow(id, LocalDate.now().plusDays(30));

        assertTrue("Không còn trong danh sách đang hiệu lực",
                availability.myWindows().isEmpty());
        assertFalse("Nhưng phải còn nguyên trong lịch sử",
                availability.historyOf(cgAn).isEmpty());
    }

    @Test
    public void dongKhungGioLuiVeQuaKhuThiBiChan() {

        TestFixture.loginCaregiverAn();
        long id = availability.addWindow(cgAn, DayOfWeek.SUNDAY, LocalTime.of(9, 0),
                LocalTime.of(13, 0), LocalDate.now().plusDays(1), null);
        try {
            availability.closeWindow(id, LocalDate.now().minusDays(5));
            fail("Phải chặn đóng lùi về quá khứ");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void dongKhungGioHaiLanThiLanSauBiChan() {
        TestFixture.loginCaregiverAn();
        long id = availability.addWindow(cgAn, DayOfWeek.MONDAY, LocalTime.of(14, 0),
                LocalTime.of(18, 0), LocalDate.now().plusDays(1), null);
        availability.closeWindow(id, LocalDate.now().plusDays(10));
        try {
            availability.closeWindow(id, LocalDate.now().plusDays(20));
            fail("Không đóng được khung đã đóng");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void xinNghiRoiDieuPhoiVienThayTrongHangCho() {
        TestFixture.loginCaregiverAn();
        long id = leaves.request(LocalDate.now().plusDays(20), LocalDate.now().plusDays(22),
                LeaveType.ANNUAL, "Về quê giỗ tổ");

        TestFixture.loginCoordinator();
        LeaveRequest l = leaves.byId(id);
        assertEquals(LeaveStatus.PENDING, l.status);
        assertEquals("Ba ngày tính cả hai đầu", 3, l.totalDays());

        boolean thayTrongHangCho = false;
        for (LeaveRequest k : leaves.pending(50)) {
            if (k.leaveId == id) {
                thayTrongHangCho = true;
                break;
            }
        }
        assertTrue("Đơn mới phải nằm trong hàng chờ duyệt", thayTrongHangCho);
    }

    @Test
    public void nghiPhepNamKhongKhaiLuiChoNgayDaQua() {

        TestFixture.loginCaregiverAn();
        try {
            leaves.request(LocalDate.now().minusDays(2), LocalDate.now().minusDays(1),
                    LeaveType.ANNUAL, "Khai bù nghỉ phép năm");
            fail("Nghỉ phép năm phải xin trước");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải gợi ý chọn đúng loại: " + e.getMessage(),
                    e.getMessage().contains("xin trước"));
        }
    }

    @Test
    public void nghiOmDuocKhaiBuTrongNguongChoPhep() {

        TestFixture.loginCaregiverAn();
        long id = leaves.request(LocalDate.now().minusDays(2), LocalDate.now().minusDays(1),
                LeaveType.SICK, "Sốt cao phải nằm viện hai ngày");

        TestFixture.loginCoordinator();
        assertEquals(LeaveType.SICK, leaves.byId(id).type);
    }

    @Test
    public void khaiBuQuaXaThiBiChan() {
        TestFixture.loginCaregiverAn();
        try {
            leaves.request(LocalDate.now().minusDays(Rules.LEAVE_MAX_BACKDATE_DAYS + 20),
                    LocalDate.now().minusDays(Rules.LEAVE_MAX_BACKDATE_DAYS + 18),
                    LeaveType.SICK, "Khai bù rất muộn");
            fail("Phải chặn khai bù quá xa");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void donTrungKhoangNgayThiBiChan() {

        TestFixture.loginCaregiverAn();
        leaves.request(LocalDate.now().plusDays(40), LocalDate.now().plusDays(45),
                LeaveType.ANNUAL, "Đơn thứ nhất");
        try {
            leaves.request(LocalDate.now().plusDays(43), LocalDate.now().plusDays(48),
                    LeaveType.PERSONAL, "Đơn thứ hai chồng lên đơn đầu");
            fail("Phải chặn đơn trùng khoảng ngày");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void donDaiQuaMucChoPhepThiBiChan() {

        TestFixture.loginCaregiverAn();
        try {
            leaves.request(LocalDate.now().plusDays(10),
                    LocalDate.now().plusDays(10 + Rules.LEAVE_MAX_DAYS + 5),
                    LeaveType.PERSONAL, "Nghỉ dài bất thường");
            fail("Phải chặn đơn dài quá mức");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void duyetNghiKhiConCaDaNhanThiBiChanVaNeuRoSoCa() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        LocalDate shiftDay = scheduling.shiftDetail(shiftId).startAt.toLocalDate();

        TestFixture.loginCaregiverAn();
        long leaveId = leaves.request(shiftDay, shiftDay, LeaveType.ANNUAL,
                "Xin nghỉ đúng ngày đang có ca");

        TestFixture.loginCoordinator();
        try {
            leaves.decide(leaveId, LeaveStatus.APPROVED, "Đồng ý");
            fail("Phải chặn duyệt khi còn ca chưa kết thúc trong khoảng nghỉ");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu số ca còn lại: " + e.getMessage(),
                    e.getMessage().contains("còn 1 ca"));
            assertTrue("Phải nói rõ hậu quả nếu bỏ qua: " + e.getMessage(),
                    e.getMessage().contains("không có ai tới nhà người bệnh"));
        }
    }

    @Test
    public void phanCongLaiCaRoiThiDuyetNghiDuoc() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        LocalDate shiftDay = scheduling.shiftDetail(shiftId).startAt.toLocalDate();

        TestFixture.loginCaregiverAn();
        long leaveId = leaves.request(shiftDay, shiftDay, LeaveType.ANNUAL, "Xin nghỉ ngày này");

        TestFixture.loginCoordinator();
        scheduling.assign(shiftId, cgCuong);
        leaves.decide(leaveId, LeaveStatus.APPROVED, "Đã chuyển ca cho người khác");

        assertEquals(LeaveStatus.APPROVED, leaves.byId(leaveId).status);
    }

    @Test
    public void tuChoiDonMaKhongNeuLyDoThiBiChan() {
        TestFixture.loginCaregiverAn();
        long id = leaves.request(LocalDate.now().plusDays(60), LocalDate.now().plusDays(61),
                LeaveType.ANNUAL, "Việc gia đình");

        TestFixture.loginCoordinator();
        try {
            leaves.decide(id, LeaveStatus.REJECTED, "ok");
            fail("Từ chối phải nêu lý do rõ ràng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void xuLyDonHaiLanThiLanSauBiChan() {
        TestFixture.loginCaregiverAn();
        long id = leaves.request(LocalDate.now().plusDays(65), LocalDate.now().plusDays(66),
                LeaveType.ANNUAL, "Việc gia đình");

        TestFixture.loginCoordinator();
        leaves.decide(id, LeaveStatus.APPROVED, "Đồng ý");
        try {
            leaves.decide(id, LeaveStatus.REJECTED, "Đổi ý sau khi đã duyệt");
            fail("Đơn đã xử lý thì không xử lý lại");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void rutDonDaDuyetKhiChuaToiNgayThiDuoc() {

        TestFixture.loginCaregiverAn();
        long id = leaves.request(LocalDate.now().plusDays(70), LocalDate.now().plusDays(72),
                LeaveType.ANNUAL, "Dự định đi chơi");

        TestFixture.loginCoordinator();
        leaves.decide(id, LeaveStatus.APPROVED, "Đồng ý");

        TestFixture.loginCaregiverAn();
        leaves.cancel(id, "Đổi ý, muốn đi làm");

        TestFixture.loginCoordinator();
        assertEquals(LeaveStatus.CANCELLED, leaves.byId(id).status);
    }

    @Test
    public void rutKyNghiDangDienRaThiBiChan() {

        TestFixture.goCaCuaNguoiTrongKhoang(cgAn, LocalDate.now().minusDays(2), LocalDate.now());

        TestFixture.loginCaregiverAn();
        long id = leaves.request(LocalDate.now().minusDays(2), LocalDate.now(),
                LeaveType.SICK, "Ốm mấy hôm nay");

        TestFixture.loginCoordinator();
        leaves.decide(id, LeaveStatus.APPROVED, "Đồng ý cho nghỉ ốm");

        TestFixture.loginCaregiverAn();
        try {
            leaves.cancel(id, "Muốn xoá kỳ nghỉ này đi");
            fail("Không rút được kỳ nghỉ đã bắt đầu");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void khongRutDuocDonCuaNguoiKhac() {
        TestFixture.loginCaregiverAn();
        long id = leaves.request(LocalDate.now().plusDays(80), LocalDate.now().plusDays(81),
                LeaveType.ANNUAL, "Việc riêng");

        TestFixture.loginCaregiverBinh();
        try {
            leaves.cancel(id, "Rút hộ đơn của người khác");
            fail("Không rút được đơn của người khác");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void daDuyetNghiThiKhongPhanCongVaoNgayDoDuoc() {

        TestFixture.loginCaregiverAn();
        LocalDate day = TestFixture.nextFreeDate();
        long leaveId = leaves.request(day, day, LeaveType.ANNUAL, "Nghỉ trọn ngày này");

        TestFixture.loginCoordinator();
        leaves.decide(leaveId, LeaveStatus.APPROVED, "Đồng ý");

        long shiftId = TestFixture.newShiftOn(day, 8, 4);
        try {
            scheduling.assign(shiftId, cgAn);
            fail("Phải chặn phân công vào kỳ nghỉ đã duyệt");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu rõ kỳ nghỉ: " + e.getMessage(),
                    e.getMessage().contains("kỳ nghỉ đã duyệt"));
        }
    }

    @Test
    public void ungVienDangNghiPhepHienRoLyDoKhongChonDuoc() {

        TestFixture.loginCaregiverAn();
        LocalDate day = TestFixture.nextFreeDate();
        long leaveId = leaves.request(day, day, LeaveType.ANNUAL, "Nghỉ trọn ngày này");

        TestFixture.loginCoordinator();
        leaves.decide(leaveId, LeaveStatus.APPROVED, "Đồng ý");

        long shiftId = TestFixture.newShiftOn(day, 8, 4);
        CaregiverCandidate an = findCandidate(scheduling.candidatesFor(shiftId), cgAn);

        assertNotNull(an);
        assertTrue("Phải đánh dấu đang nghỉ phép", an.onApprovedLeave);
        assertFalse("Đang nghỉ phép thì không phân công được", an.isAssignable());
        assertNotNull("Phải mô tả kỳ nghỉ cho điều phối viên biết", an.leaveDetail);
    }

    @Test
    public void danhDauChanThiKhongPhanCongDuocNua() {
        prefs.set(patientId, cgAn, PreferenceKind.BLOCKED,
                "Gia đình phản ánh thái độ không phù hợp, đề nghị đổi người.");

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        try {
            scheduling.assign(shiftId, cgAn);
            fail("Phải chặn phân công người đã bị đánh dấu");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải chỉ đường xử lý: " + e.getMessage(),
                    e.getMessage().contains("gỡ đánh dấu"));
        }
    }

    @Test
    public void chanNguoiConDangGiuCaThiBiTuChoiVaNeuSoCa() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        try {
            prefs.set(patientId, cgAn, PreferenceKind.BLOCKED,
                    "Gia đình đề nghị đổi người chăm sóc khác.");
            fail("Phải chặn khi người đó còn giữ ca của chính người bệnh này");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu số ca còn giữ: " + e.getMessage(),
                    e.getMessage().contains("còn 1 ca"));
        }
    }

    @Test
    public void lyDoQuaNganThiKhongDatDuocDanhDau() {

        try {
            prefs.set(patientId, cgBinh, PreferenceKind.BLOCKED, "x");
            fail("Phải chặn lý do quá ngắn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void datLaiCungMotLoaiDanhDauThiBiChan() {
        prefs.set(patientId, cgBinh, PreferenceKind.PREFERRED,
                "Người bệnh quen và tin tưởng người này.");
        try {
            prefs.set(patientId, cgBinh, PreferenceKind.PREFERRED,
                    "Người bệnh quen và tin tưởng người này.");
            fail("Đặt lại cùng loại thì phải báo đã có rồi");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void doiTuUuTienSangChanThiChiConMotBanHieuLuc() {
        prefs.set(patientId, cgBinh, PreferenceKind.PREFERRED,
                "Ban đầu gia đình rất hài lòng với người này.");
        prefs.set(patientId, cgBinh, PreferenceKind.BLOCKED,
                "Sau đó xảy ra mâu thuẫn, gia đình đề nghị đổi người.");

        List<PatientPreference> active = prefs.forPatient(patientId);
        int demCap = 0;
        for (PatientPreference f : active) {
            if (f.caregiverId == cgBinh) {
                demCap++;
                assertEquals(PreferenceKind.BLOCKED, f.kind);
            }
        }
        assertEquals("Một cặp chỉ được một đánh dấu đang hiệu lực", 1, demCap);

        long soBanDaGo = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM patient_caregiver_preference "
              + "WHERE patient_id = ? AND caregiver_id = ? AND is_active = 0 "
              + "AND kind = 'PREFERRED' AND revoked_by IS NOT NULL "
              + "AND revoked_at IS NOT NULL AND revoke_reason IS NOT NULL",
                patientId, cgBinh));
        assertTrue("Bản ưu tiên cũ phải được giữ lại kèm dấu vết ai gỡ", soBanDaGo >= 1);
    }

    @Test
    public void goDanhDauThiPhanCongDuocTroLai() {
        long prefId = prefs.set(patientId, cgAn, PreferenceKind.BLOCKED,
                "Tạm thời không phân công người này cho hồ sơ trên.");
        prefs.revoke(prefId, "Hai bên đã trao đổi và giải quyết xong hiểu lầm.");

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        assertEquals(ShiftStatus.ASSIGNED, scheduling.shiftDetail(shiftId).status);
    }

    @Test
    public void goDanhDauMaKhongNeuLyDoThiBiChan() {
        long prefId = prefs.set(patientId, cgBinh, PreferenceKind.BLOCKED,
                "Gia đình đề nghị không phân công người này nữa.");
        try {
            prefs.revoke(prefId, "ok");
            fail("Gỡ đánh dấu cũng phải nêu lý do");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void nguoiDuocUuTienDuocXepLenTruoc() {
        prefs.set(patientId, cgCuong, PreferenceKind.PREFERRED,
                "Người bệnh quen mặt và hợp tác tốt với người này.");

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        List<CaregiverCandidate> list = scheduling.candidatesFor(shiftId);

        CaregiverCandidate cuong = findCandidate(list, cgCuong);
        assertNotNull(cuong);
        assertTrue("Phải đánh dấu là người được ưu tiên", cuong.preferredByPatient);

        int viTriBinh = -1;
        int viTriKhac = -1;
        boolean cuongCoCanhBao = cuong.hasWarning();
        for (int i = 0; i < list.size(); i++) {
            CaregiverCandidate k = list.get(i);
            if (!k.isAssignable() || k.hasWarning() != cuongCoCanhBao) {
                continue;
            }
            if (k.caregiver.caregiverId == cgCuong) {
                viTriBinh = i;
            } else if (viTriKhac < 0 && !k.preferredByPatient && !k.isFamiliar()) {
                viTriKhac = i;
            }
        }
        assertTrue("Phải tìm được người được ưu tiên trong danh sách", viTriBinh >= 0);
        if (viTriKhac >= 0) {
            assertTrue("Người được ưu tiên phải đứng trước người không có dấu hiệu gì",
                    viTriBinh < viTriKhac);
        }
    }

    @Test
    public void nguoiChamSocThuongKhongDatDuocDanhDau() {
        TestFixture.loginCaregiverAn();
        try {
            prefs.set(patientId, cgBinh, PreferenceKind.BLOCKED,
                    "Tự ý chặn một đồng nghiệp để giành ca.");
            fail("Người chăm sóc không được đặt đánh dấu");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void caTrongHienTrongDanhSachConCaDaPhanCongThiKhong() {
        long trong = TestFixture.newIsolatedShift(8, 4);
        long daGiao = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(daGiao, cgCuong);

        TestFixture.loginCaregiverAn();
        List<OpenShift> list = market.openShiftsForMe(1000);

        assertTrue("Ca chưa có ai phải hiện trong chợ ca", containsShift(list, trong));
        assertFalse("Ca đã phân công thì không còn trống", containsShift(list, daGiao));
    }

    @Test
    public void nopDonRoiDieuPhoiVienThayTrongHangCho() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);

        TestFixture.loginCaregiverAn();
        long claimId = market.claim(shiftId, "Tôi ở gần nhà người bệnh");

        TestFixture.loginCoordinator();
        boolean thay = false;
        for (ShiftClaim k : market.claimsForShift(shiftId)) {
            if (k.claimId == claimId) {
                thay = true;
                assertEquals(ClaimStatus.PENDING, k.status);
                assertNotNull("Phải biết ai nộp", k.caregiverName);
                break;
            }
        }
        assertTrue("Đơn phải hiện trong hàng chờ của điều phối viên", thay);
    }

    @Test
    public void nopDonHaiLanChoCungMotCaThiBaoThanThien() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);

        TestFixture.loginCaregiverAn();
        market.claim(shiftId, null);
        try {
            market.claim(shiftId, null);
            fail("Phải chặn nộp đơn hai lần cho cùng một ca");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
            assertTrue("Thông báo phải dễ hiểu: " + e.getMessage(),
                    e.getMessage().contains("đã nộp đơn"));
        }
    }

    @Test
    public void giuChoHangLoatBiChanBoiGioiHanSoDonCho() {

        TestFixture.loginCaregiverAn();
        for (int i = 0; i < Rules.MAX_PENDING_CLAIMS; i++) {
            TestFixture.loginCoordinator();
            long s = TestFixture.newIsolatedShift(8, 2);
            TestFixture.loginCaregiverAn();
            market.claim(s, null);
        }

        TestFixture.loginCoordinator();
        long themMot = TestFixture.newIsolatedShift(8, 2);
        TestFixture.loginCaregiverAn();
        try {
            market.claim(themMot, null);
            fail("Phải chặn khi đã đạt mức tối đa số đơn chờ");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải chỉ cách xử lý: " + e.getMessage(),
                    e.getMessage().contains("rút bớt đơn cũ"));
        }
    }

    @Test
    public void caTrungGioVoiCaDangGiuThiKhongHienVaKhongXinDuoc() {
        long daGiu = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(daGiu, cgAn);

        LocalDate day = scheduling.shiftDetail(daGiu).startAt.toLocalDate();
        long trungGio = TestFixture.newShiftForOtherPatientOn(day, 8, 4);

        TestFixture.loginCaregiverAn();
        assertFalse("Ca trùng giờ không được hiện trong chợ ca",
                containsShift(market.openShiftsForMe(1000), trungGio));
        try {
            market.claim(trungGio, null);
            fail("Phải chặn xin ca trùng giờ");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nói rõ trùng với ca nào: " + e.getMessage(),
                    e.getMessage().contains("Trùng giờ"));
        }
    }

    @Test
    public void caCuaNguoiBenhDaChanThiKhongHien() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        prefs.set(patientId, cgAn, PreferenceKind.BLOCKED,
                "Gia đình đề nghị không phân công người này nữa.");

        TestFixture.loginCaregiverAn();
        assertFalse("Ca của người bệnh đã chặn thì không hiện",
                containsShift(market.openShiftsForMe(1000), shiftId));
        try {
            market.claim(shiftId, null);
            fail("Phải chặn xin ca của người bệnh đã đánh dấu chặn");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void caTrongKyNghiDaDuyetThiKhongHien() {
        TestFixture.loginCaregiverAn();
        LocalDate day = TestFixture.nextFreeDate();
        long leaveId = leaves.request(day, day, LeaveType.ANNUAL, "Nghỉ trọn ngày này");

        TestFixture.loginCoordinator();
        leaves.decide(leaveId, LeaveStatus.APPROVED, "Đồng ý");
        long shiftId = TestFixture.newShiftOn(day, 8, 4);

        TestFixture.loginCaregiverAn();
        assertFalse("Ca rơi vào kỳ nghỉ đã duyệt thì không hiện",
                containsShift(market.openShiftsForMe(1000), shiftId));
    }

    @Test
    public void duyetDonThiCaDuocGiaoVaCacDonKhacDuocDongLai() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);

        TestFixture.loginCaregiverAn();
        long donAn = market.claim(shiftId, "Tôi nhận được");
        TestFixture.loginAs("cg_cuong");
        long donCuong = market.claim(shiftId, "Tôi cũng nhận được");

        TestFixture.loginCoordinator();
        market.approve(donAn, "An ở gần hơn");

        Shift s = scheduling.shiftDetail(shiftId);
        assertEquals("Ca phải chuyển sang đã phân công", ShiftStatus.ASSIGNED, s.status);
        assertEquals("Phải giao đúng người được duyệt", Long.valueOf(cgAn), s.caregiverId);
        assertNotNull("Đơn giá phải được chốt ngay lúc giao ca", s.agreedRate);

        assertEquals(ClaimStatus.APPROVED, claimStatus(donAn));
        assertEquals("Đơn của người kia phải được đóng lại",
                ClaimStatus.LOST, claimStatus(donCuong));
    }

    @Test
    public void duyetDonChoCaDaCoNguoiThiBiChan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);

        TestFixture.loginCaregiverAn();
        long donAn = market.claim(shiftId, null);

        TestFixture.loginCoordinator();
        scheduling.assign(shiftId, cgCuong);

        try {
            market.approve(donAn, "Duyệt muộn");
            fail("Phải chặn duyệt đơn cho ca đã có người");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
            assertTrue("Phải nói rõ ca đã có người: " + e.getMessage(),
                    e.getMessage().contains("đã có người"));
        }
    }

    @Test
    public void tuChoiDonXinCaMaKhongNeuLyDoThiBiChan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        TestFixture.loginCaregiverAn();
        long donAn = market.claim(shiftId, null);

        TestFixture.loginCoordinator();
        try {
            market.reject(donAn, "khong");
            fail("Từ chối phải nêu lý do rõ ràng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void rutDonCuaNguoiKhacThiBiChan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        TestFixture.loginCaregiverAn();
        long donAn = market.claim(shiftId, null);

        TestFixture.loginCaregiverBinh();
        try {
            market.withdraw(donAn);
            fail("Không rút được đơn của người khác");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void duyetDonDaRutThiBiChan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        TestFixture.loginCaregiverAn();
        long donAn = market.claim(shiftId, null);
        market.withdraw(donAn);

        TestFixture.loginCoordinator();
        try {
            market.approve(donAn, "Duyệt đơn đã rút");
            fail("Không duyệt được đơn đã rút");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void xinCaDaToiGioBatDauThiBiChan() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        TestFixture.moveShiftToNow(shiftId, -10, 4);

        TestFixture.loginCaregiverAn();
        try {
            market.claim(shiftId, null);
            fail("Phải chặn xin ca đã tới giờ bắt đầu");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void rutDonRoiThiXinLaiDuoc() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        TestFixture.loginCaregiverAn();
        long lanDau = market.claim(shiftId, null);
        market.withdraw(lanDau);

        long lanHai = market.claim(shiftId, "Xin lại sau khi đã rút");
        assertTrue(lanHai > 0 && lanHai != lanDau);
        assertEquals(ClaimStatus.WITHDRAWN, claimStatusAs(lanDau, true));
    }

    private static CaregiverCandidate findCandidate(List<CaregiverCandidate> list, long cgId) {
        for (CaregiverCandidate k : list) {
            if (k.caregiver.caregiverId == cgId) {
                return k;
            }
        }
        return null;
    }

    private static boolean containsShift(List<OpenShift> list, long shiftId) {
        for (OpenShift o : list) {
            if (o.shiftId == shiftId) {
                return true;
            }
        }
        return false;
    }

    private ClaimStatus claimStatus(long claimId) {
        return claimStatusAs(claimId, false);
    }

    private ClaimStatus claimStatusAs(long claimId, boolean asCaregiver) {
        String v = Tx.read(c -> Sql.queryOne(c,
                "SELECT status FROM shift_claims WHERE claim_id = ?",
                rs -> rs.getString(1), claimId));
        assertNotNull("Đơn phải tồn tại", v);
        return ClaimStatus.from(v);
    }
}
