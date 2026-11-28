package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.List;

public class ShiftExecutionTest {

    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftExecutionService execution = new ShiftExecutionService();

    private static long cgAn;

    @BeforeClass
    public static void setUpClass() {
        TestDb.init();
    }

    @Before
    public void setUp() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        TestFixture.loginCoordinator();
        cgAn = TestFixture.caregiverIdOf("cg_an");
        TestFixture.ensureCarePlan();
    }

    private long acceptedShiftStartingIn(int minutesFromNow, int hours) {
        long shiftId = TestFixture.newIsolatedShift(8, hours);
        scheduling.assign(shiftId, cgAn);
        TestFixture.forceAccept(shiftId);
        TestFixture.moveShiftToNow(shiftId, minutesFromNow, hours);
        return shiftId;
    }

    @Test
    public void nhanCaThiTrangThaiChuyenDung() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        TestFixture.loginCaregiverAn();
        execution.acceptShift(shiftId);

        TestFixture.loginCoordinator();
        assertEquals(ShiftStatus.ACCEPTED, scheduling.shiftDetail(shiftId).status);
    }

    @Test
    public void tuChoiCaThiCaQuayVeHangChoPhanCong() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        TestFixture.loginCaregiverAn();
        execution.rejectShift(shiftId, "Bận việc gia đình");

        TestFixture.loginCoordinator();
        Shift s = scheduling.shiftDetail(shiftId);
        assertEquals("Ca phải quay về chờ phân công để tìm người khác",
                ShiftStatus.CREATED, s.status);
        assertEquals("Không còn lượt phân công nào hiệu lực", null, s.assignmentId);
    }

    @Test
    public void tuChoiCaBatBuocCoLyDo() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        TestFixture.loginCaregiverAn();
        try {
            execution.rejectShift(shiftId, null);
            fail("Từ chối phải kèm lý do để điều phối viên biết đường xử lý");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void traLoiHaiLanThiLanSauBiChan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        TestFixture.loginCaregiverAn();
        execution.acceptShift(shiftId);
        try {
            execution.acceptShift(shiftId);
            fail("Đã trả lời rồi thì không trả lời lại");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void nguoiKhacKhongTraLoiHoDuocLuotPhanCong() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);

        TestFixture.loginCaregiverBinh();
        try {
            execution.acceptShift(shiftId);
            fail("Không được nhận ca của người khác");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void bamBatDauQuaSomThiBiChan() {

        long shiftId = acceptedShiftStartingIn(180, 4);

        TestFixture.loginCaregiverAn();
        try {
            execution.checkIn(shiftId);
            fail("Phải chặn bấm bắt đầu quá sớm");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải nói rõ từ mấy giờ mới bấm được: " + e.getMessage(),
                    e.getMessage().contains("Chưa đến giờ"));
        }
    }

    @Test
    public void bamBatDauSomTrongNguongChoPhepThiDuoc() {

        long shiftId = acceptedShiftStartingIn(15, 4);

        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);

        TestFixture.loginCoordinator();
        assertEquals(ShiftStatus.IN_PROGRESS, scheduling.shiftDetail(shiftId).status);
    }

    @Test
    public void bamBatDauQuaMuonThiBiChan() {

        long shiftId = acceptedShiftStartingIn(-200, 4);

        TestFixture.loginCaregiverAn();
        try {
            execution.checkIn(shiftId);
            fail("Phải chặn bấm bắt đầu quá muộn");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void chuaNhanCaThiKhongBatDauDuoc() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        TestFixture.moveShiftToNow(shiftId, 5, 4);

        TestFixture.loginCaregiverAn();
        try {
            execution.checkIn(shiftId);
            fail("Phải bấm nhận ca trước khi bắt đầu");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void bamBatDauHaiLanThiLanSauBiChan() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        try {
            execution.checkIn(shiftId);
            fail("Không được bắt đầu hai lần");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void dangCoCaKhacLamDoThiKhongBatDauCaMoi() {

        long caCu = TestFixture.newIsolatedShift(8, 1);
        scheduling.assign(caCu, cgAn);
        TestFixture.forceAccept(caCu);
        TestFixture.moveShiftToNow(caCu, -100, 1);

        TestFixture.loginCaregiverAn();
        execution.checkIn(caCu);

        TestFixture.loginCoordinator();
        long caMoi = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(caMoi, cgAn);
        TestFixture.forceAccept(caMoi);
        TestFixture.moveShiftToNowKeepOthers(caMoi, -5, 4);

        TestFixture.loginCaregiverAn();
        try {
            execution.checkIn(caMoi);
            fail("Còn ca chưa kết thúc thì không được bắt đầu ca mới");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải chỉ rõ ca nào còn dở: " + e.getMessage(),
                    e.getMessage().contains("chưa kết thúc"));
        } finally {
            finishQuietly(caCu);
        }
    }

    @Test
    public void checklistDuocSinhTuMauCuaKeHoachKhiBatDauCa() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);

        List<TaskRecord> tasks = execution.tasksOf(shiftId);
        assertEquals("Kế hoạch kiểm thử có hai công việc", 2, tasks.size());
        assertFalse("Mới bắt đầu thì chưa việc nào xong", tasks.get(0).done);

        boolean coBatBuoc = false;
        for (TaskRecord t : tasks) {
            if (t.mandatory) {
                coBatBuoc = true;
            }
        }
        assertTrue("Phải có ít nhất một việc bắt buộc", coBatBuoc);
        finishQuietly(shiftId);
    }

    @Test
    public void conViecBatBuocChuaXongThiKhongKetThucCaDuoc() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);

        try {
            execution.completeShift(shiftId, ConditionCode.STABLE,
                    null, null, null, null, "Thử kết thúc sớm");
            fail("Còn việc bắt buộc chưa xong thì không kết thúc được");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue(e.getMessage().contains("bắt buộc"));
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void ketThucCaDayDuThiGhiNhanDungVaChuyenTrangThai() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);

        for (TaskRecord t : execution.tasksOf(shiftId)) {
            if (t.mandatory) {
                execution.setTaskDone(shiftId, t.taskRecordId, true, "Đã hoàn thành");
            }
        }

        execution.completeShift(shiftId, ConditionCode.STABLE,
                120, 80, 78, new BigDecimal("36.8"), "Người bệnh ăn hết suất.");

        TestFixture.loginCoordinator();
        Shift s = scheduling.shiftDetail(shiftId);
        assertEquals(ShiftStatus.COMPLETED, s.status);
        assertNotNull("Phải có giờ vào", s.checkInAt);
        assertNotNull("Phải có giờ ra", s.checkOutAt);

        long coBanGhi = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM care_records WHERE shift_id = ?", shiftId));
        assertEquals("Phải có đúng một bản ghi chăm sóc", 1, coBanGhi);
    }

    @Test
    public void huyetApNhapNguocThiBiChan() {

        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        for (TaskRecord t : execution.tasksOf(shiftId)) {
            if (t.mandatory) {
                execution.setTaskDone(shiftId, t.taskRecordId, true, null);
            }
        }
        try {
            execution.completeShift(shiftId, ConditionCode.STABLE,
                    80, 120, 78, new BigDecimal("36.8"), null);
            fail("Phải chặn khi huyết áp tâm thu nhỏ hơn tâm trương");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
            assertTrue(e.getMessage().contains("ngược"));
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void nhietDoNgoaiKhoangSinhLyThiBiChan() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        for (TaskRecord t : execution.tasksOf(shiftId)) {
            if (t.mandatory) {
                execution.setTaskDone(shiftId, t.taskRecordId, true, null);
            }
        }
        try {
            execution.completeShift(shiftId, ConditionCode.STABLE,
                    120, 80, 78, new BigDecimal("136.8"), null);
            fail("Phải chặn nhiệt độ vô lý");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void khongGhiTinhTrangThiKhongKetThucDuoc() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        try {
            execution.completeShift(shiftId, null, null, null, null, null, null);
            fail("Tình trạng người bệnh là bắt buộc");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void caChuaBatDauThiKhongTichViecDuoc() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        scheduling.assign(shiftId, cgAn);
        TestFixture.forceAccept(shiftId);

        TestFixture.loginCaregiverAn();
        try {
            execution.setTaskDone(shiftId, 1, true, null);
            fail("Chưa bắt đầu ca thì không tích việc được");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void banGiaoHaiLanThiLanSauBiChan() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        execution.createHandover(shiftId, "Người bệnh có than chóng mặt lúc 10 giờ.");
        try {
            execution.createHandover(shiftId, "Ghi thêm lần nữa");
            fail("Mỗi ca chỉ bàn giao một lần");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void banGiaoBatBuocCoNoiDung() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        try {
            execution.createHandover(shiftId, "  ");
            fail("Bàn giao rỗng thì vô nghĩa với người nhận ca sau");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    private void finishQuietly(long shiftId) {
        try {
            TestFixture.loginCaregiverAn();
            for (TaskRecord t : execution.tasksOf(shiftId)) {
                if (t.mandatory && !t.done) {
                    execution.setTaskDone(shiftId, t.taskRecordId, true, null);
                }
            }
            execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null, null);
        } catch (RuntimeException ignored) {

        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void thongKeCaNhanKhongTinhLanSangThangKhac() {
        TestFixture.loginCaregiverAn();
        ShiftExecutionService.MyStats t = execution.myStats();

        java.time.LocalDate dau = java.time.LocalDate.now().withDayOfMonth(1);
        java.time.LocalDate cuoi = dau.withDayOfMonth(dau.lengthOfMonth());
        long cg = Session.caregiverId();

        double gioThamChieu = Tx.read(c -> Sql.queryOne(c,
                "SELECT ISNULL(SUM(DATEDIFF(MINUTE, e.check_in_at, e.check_out_at)), 0) / 60.0 "
              + "FROM shift_executions e "
              + "JOIN shift_assignments a ON a.assignment_id = e.assignment_id "
              + "JOIN shifts sh ON sh.shift_id = e.shift_id "
              + "WHERE a.caregiver_id = ? AND e.check_out_at IS NOT NULL "
              + "AND sh.start_datetime >= ? AND sh.start_datetime <= ?",
                rs -> rs.getDouble(1), cg, Dates.startOfDay(dau), Dates.endOfDay(cuoi)));

        long caThamChieu = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts sh "
              + "JOIN shift_assignments a ON a.shift_id = sh.shift_id AND a.is_active = 1 "
              + "WHERE a.caregiver_id = ? AND sh.status = 'COMPLETED' "
              + "AND sh.start_datetime >= ? AND sh.start_datetime <= ?",
                cg, Dates.startOfDay(dau), Dates.endOfDay(cuoi)));

        assertEquals("Số giờ trong tháng phải khớp câu tham chiếu có đủ hai cận",
                Math.round(gioThamChieu * 10) / 10.0, t.hoursThisMonth, 0.05);
        assertEquals("Số ca hoàn thành trong tháng phải khớp câu tham chiếu",
                caThamChieu, t.completedThisMonth);
    }
}
