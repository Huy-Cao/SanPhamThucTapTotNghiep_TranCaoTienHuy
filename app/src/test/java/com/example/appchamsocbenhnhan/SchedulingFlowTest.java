package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.AssignmentStatus;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;

public class SchedulingFlowTest {

    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftExecutionService execution = new ShiftExecutionService();

    private static long cgAn;
    private static long cgBinh;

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
        TestFixture.ensureCarePlan();
    }

    @Test
    public void danhSachUngVienNeuRoLyDoTungNguoi() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        List<CaregiverCandidate> list = scheduling.candidatesFor(shiftId);

        assertFalse("Phải có ứng viên để xét", list.isEmpty());

        CaregiverCandidate an = find(list, cgAn);
        assertNotNull(an);
        assertTrue("Lê Văn An có đủ kỹ năng cho dịch vụ người cao tuổi", an.hasAllSkills);
        assertTrue(an.isAssignable());

        CaregiverCandidate binh = find(list, cgBinh);
        assertNotNull(binh);
        assertFalse("Trần Thị Bình thiếu kỹ năng chăm sóc người cao tuổi", binh.hasAllSkills);
        assertFalse(binh.isAssignable());
        assertFalse("Phải nêu rõ thiếu kỹ năng nào", binh.missingSkills.isEmpty());
    }

    @Test
    public void nguoiKhongDuKyNangVanHienTrongDanhSachChuKhongBiGiauDi() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        List<CaregiverCandidate> list = scheduling.candidatesFor(shiftId);
        assertNotNull("Người thiếu kỹ năng vẫn phải xuất hiện", find(list, cgBinh));
    }

    @Test
    public void ungVienPhanCongDuocXepLenTruoc() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        List<CaregiverCandidate> list = scheduling.candidatesFor(shiftId);

        boolean seenBlocked = false;
        for (CaregiverCandidate k : list) {
            if (!k.isAssignable()) {
                seenBlocked = true;
            } else if (seenBlocked) {
                fail("Người phân công được phải xếp trước người không phân công được");
            }
        }
    }

    @Test
    public void phanCongNguoiDuDieuKienThiThanhCong() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        Shift s = scheduling.shiftDetail(shiftId);
        assertEquals(ShiftStatus.ASSIGNED, s.status);
        assertEquals(Long.valueOf(cgAn), s.caregiverId);
        assertEquals(AssignmentStatus.PENDING, s.assignmentStatus);
        assertNotNull("Đơn giá phải được chốt ngay lúc phân công", s.agreedRate);
    }

    @Test
    public void phanCongNguoiThieuKyNangThiBiChan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        try {
            scheduling.assign(shiftId, cgBinh);
            fail("Phải chặn người thiếu kỹ năng bắt buộc");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải nói về kỹ năng: " + e.getMessage(),
                    e.getMessage().toLowerCase().contains("kỹ năng"));
        }
    }

    @Test
    public void phanCongNguoiDaCoCaTrungGioThiBiChan() {
        LocalDate day = TestFixture.nextFreeDate();
        long ca1 = TestFixture.newShiftOn(day, 8, 4);
        long ca2 = TestFixture.newShiftOn(day, 10, 4);

        scheduling.assign(ca1, cgAn);
        try {
            scheduling.assign(ca2, cgAn);
            fail("Phải chặn vì hai ca chồng khung giờ");
        } catch (AppException e) {
            assertTrue("Thông báo phải nói về trùng giờ: " + e.getMessage(),
                    e.getMessage().toLowerCase().contains("trùng"));
        }
    }

    @Test
    public void caLienNhauKhongChongGioThiVanPhanCongDuoc() {

        LocalDate day = TestFixture.nextFreeDate();
        long ca1 = TestFixture.newShiftOn(day, 8, 4);
        long ca2 = TestFixture.newShiftOn(day, 12, 4);

        scheduling.assign(ca1, cgAn);
        scheduling.assign(ca2, cgAn);

        assertEquals(Long.valueOf(cgAn), scheduling.shiftDetail(ca2).caregiverId);
    }

    @Test
    public void doiNguoiThiBanGhiCuChuyenSangDaThayNguoi() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        grantSkillsFor(cgBinh);
        try {
            scheduling.assign(shiftId, cgBinh);

            Shift s = scheduling.shiftDetail(shiftId);
            assertEquals("Người mới phải là người đang giữ ca",
                    Long.valueOf(cgBinh), s.caregiverId);

            long replaced = com.example.appchamsocbenhnhan.core.db.Tx.read(c ->
                    com.example.appchamsocbenhnhan.core.db.Sql.queryLong(c,
                            "SELECT COUNT(*) FROM shift_assignments WHERE shift_id = ? "
                          + "AND caregiver_id = ? AND status = 'REPLACED' AND is_active = 0",
                            shiftId, cgAn));
            assertEquals("Bản ghi cũ phải còn nguyên với trạng thái đã thay người",
                    1, replaced);
        } finally {
            revokeSkillsFor(cgBinh);
        }
    }

    @Test
    public void phanCongLaiChinhNguoiDangGiuCaThiBaoLoi() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        try {
            scheduling.assign(shiftId, cgAn);
            fail("Phân công lại chính người đang giữ ca là thao tác vô nghĩa");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void khongPhanCongDuocChoCaDaKetThucTheoLich() {

        LocalDateTime start = LocalDateTime.now().minusDays(3).withHour(8).withMinute(0)
                .withSecond(0).withNano(0);
        long shiftId = TestFixture.newShift(start, start.plusHours(4));
        try {
            scheduling.assign(shiftId, cgAn);
            fail("Phải chặn phân công cho ca đã qua");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void huyCaBatBuocCoLyDo() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        try {
            scheduling.cancelShift(shiftId, "   ");
            fail("Huỷ ca phải kèm lý do");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void huyCaThiLuotPhanCongCungBiHuyTheo() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        scheduling.cancelShift(shiftId, "Gia đình báo hoãn");

        Shift s = scheduling.shiftDetail(shiftId);
        assertEquals(ShiftStatus.CANCELLED, s.status);
        assertNull("Không còn lượt phân công nào hiệu lực", s.assignmentId);
    }

    @Test
    public void doiGioSangKhungGioNguoiDangGiuCaBanThiBiChan() {
        LocalDate day = TestFixture.nextFreeDate();
        long ca1 = TestFixture.newShiftOn(day, 8, 4);
        long ca2 = TestFixture.newShiftOn(day.plusDays(1), 8, 4);

        scheduling.assign(ca1, cgAn);
        scheduling.assign(ca2, cgAn);

        LocalDateTime start = day.atTime(9, 0);
        try {
            scheduling.reschedule(ca2, start, start.plusHours(2));
            fail("Phải chặn vì người đang giữ ca bận ở khung giờ mới");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void caQuaDaiThiBiChanNgayTuKhiTao() {

        LocalDateTime start = TestFixture.nextFreeDate().atTime(6, 0);
        try {
            scheduling.createSingleShift(TestFixture.ensureCarePlan(), start, start.plusHours(20),
                    null);
            fail("Phải chặn ca dài bất thường");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void sinhCaHangLoatKhongVuotNguongAnToan() {

        try {
            scheduling.generateShifts(TestFixture.ensureCarePlan(),
                    LocalDate.of(TestFixture.TEST_YEAR, 1, 1),
                    LocalDate.of(TestFixture.TEST_YEAR + 4, 12, 31),
                    EnumSet.allOf(DayOfWeek.class),
                    LocalTime.of(8, 0), LocalTime.of(12, 0), null);
            fail("Phải chặn khi số ca vượt ngưỡng an toàn");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue(e.getMessage().contains("an toàn"));
        }
    }

    @Test
    public void sinhCaBoQuaNgayDaCoCaTrungGioVaBaoLai() {
        LocalDate d = TestFixture.nextFreeDate();
        TestFixture.newShiftOn(d, 8, 4);

        SchedulingService.BulkResult r = scheduling.generateShifts(
                TestFixture.ensureCarePlan(), d, d,
                EnumSet.of(d.getDayOfWeek()),
                LocalTime.of(8, 0), LocalTime.of(12, 0), null);

        assertEquals("Không tạo thêm ca trùng giờ", 0, r.created);
        assertTrue("Phải báo lại ngày bị bỏ qua", r.hasSkipped());
    }

    @Test
    public void sinhCaTrongNgayHopLeThiTaoDuSoLuong() {
        LocalDate d = TestFixture.nextFreeDate();

        SchedulingService.BulkResult r = scheduling.generateShifts(
                TestFixture.ensureCarePlan(), d, d.plusDays(2),
                EnumSet.allOf(DayOfWeek.class),
                LocalTime.of(14, 0), LocalTime.of(18, 0), "Ca chiều");

        assertEquals("Ba ngày liên tiếp phải tạo đủ ba ca", 3, r.created);
        assertFalse(r.hasSkipped());
    }

    @Test
    public void sinhCaNgoaiThoiHanKeHoachThiBoQua() {

        LocalDate d = TestFixture.PLAN_FAR_END.plusDays(1);
        SchedulingService.BulkResult r = scheduling.generateShifts(
                TestFixture.ensureCarePlan(), d, d,
                EnumSet.of(d.getDayOfWeek()),
                LocalTime.of(8, 0), LocalTime.of(12, 0), null);

        assertEquals(0, r.created);
        assertTrue(r.hasSkipped());
        assertTrue(r.skipped.get(0).contains("ngoài thời hạn"));
    }

    @Test
    public void nguoiChamSocKhongPhanCongDuocCa() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        TestFixture.loginCaregiverAn();
        try {
            scheduling.assign(shiftId, cgAn);
            fail("Người chăm sóc không được tự phân công");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void hetPhienThiMoiThaoTacGhiDeuBiChan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        Session.clear();
        try {
            scheduling.assign(shiftId, cgAn);
            fail("Chưa đăng nhập thì không thao tác được");
        } catch (AppException e) {
            assertEquals(ErrorCode.AUTH, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void nguoiChamSocKhongXemDuocCaCuaNguoiKhac() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        TestFixture.loginCaregiverBinh();
        try {
            execution.myShiftDetail(shiftId);
            fail("Không được xem ca của người khác: lộ địa chỉ và hồ sơ người bệnh");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    private CaregiverCandidate find(List<CaregiverCandidate> list, long caregiverId) {
        for (CaregiverCandidate k : list) {
            if (k.caregiver.caregiverId == caregiverId) {
                return k;
            }
        }
        return null;
    }

    private void grantSkillsFor(long caregiverId) {
        com.example.appchamsocbenhnhan.core.db.Tx.writeVoid(c ->
                com.example.appchamsocbenhnhan.core.db.Sql.update(c,
                        "INSERT INTO caregiver_skills (caregiver_id, skill_id, proficiency) "
                      + "SELECT ?, rs.skill_id, 'BASIC' "
                      + "FROM service_type_required_skills rs "
                      + "JOIN service_types st ON st.service_type_id = rs.service_type_id "
                      + "WHERE st.service_code = 'ELDERLY_CARE' "
                      + "AND NOT EXISTS (SELECT 1 FROM caregiver_skills cs "
                      + "  WHERE cs.caregiver_id = ? AND cs.skill_id = rs.skill_id)",
                        caregiverId, caregiverId));
    }

    private void revokeSkillsFor(long caregiverId) {

        com.example.appchamsocbenhnhan.core.db.Tx.writeVoid(c ->
                com.example.appchamsocbenhnhan.core.db.Sql.update(c,
                        "DELETE FROM caregiver_skills WHERE caregiver_id = ? AND skill_id IN ("
                      + "  SELECT rs.skill_id FROM service_type_required_skills rs "
                      + "  JOIN service_types st ON st.service_type_id = rs.service_type_id "
                      + "  WHERE st.service_code = 'ELDERLY_CARE') "
                      + "AND skill_id NOT IN (3, 4)",
                        caregiverId));
    }
}
