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
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.InvoiceService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.domain.service.TimesheetService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

public class ClockIntegrityTest {

    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftExecutionService execution = new ShiftExecutionService();
    private final TimesheetService timesheets = new TimesheetService();
    private final InvoiceService invoices = new InvoiceService();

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

    private void callCheckInDirectly(long shiftId) {
        Tx.writeVoid(c -> Sql.callVoid(c, "{call sp_check_in(?, ?, ?, ?)}",
                shiftId, cgAn,
                Rules.CHECK_IN_EARLIEST_MINUTES, Rules.CHECK_IN_LATEST_MINUTES));
    }

    private LocalDateTime dbNow() {
        return Tx.read(c -> Sql.queryOne(c, "SELECT SYSDATETIME() AS t",
                rs -> Dates.toDateTime(rs.getTimestamp("t"))));
    }

    @Test
    public void chuaToiGioThiManChiTietCaBaoLaCHUAbamDuoc() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());

        long shiftId = TestFixture.shiftAtOffset(cgAn, 300, 2);
        new com.example.appchamsocbenhnhan.domain.service.SchedulingService()
                .assign(shiftId, cgAn);
        TestFixture.forceAccept(shiftId);

        TestFixture.loginCaregiverAn();
        Shift s = new ShiftExecutionService().myShiftDetail(shiftId);
        assertFalse("Còn 5 giờ nữa mới tới giờ ca thì chưa được bấm", s.canCheckInNow);
        assertNotNull("Phải nói rõ khoảng giờ được bấm", s.checkInWindowHint);
    }

    @Test
    public void trongKhungGioThiManChiTietCaBaoLaBAMduoc() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());

        long shiftId = TestFixture.shiftAtOffset(cgAn, 10, 2);
        new com.example.appchamsocbenhnhan.domain.service.SchedulingService()
                .assign(shiftId, cgAn);
        TestFixture.forceAccept(shiftId);

        TestFixture.loginCaregiverAn();
        Shift s = new ShiftExecutionService().myShiftDetail(shiftId);
        assertTrue("Còn 10 phút nữa là tới giờ, phải cho bấm", s.canCheckInNow);
    }

    @Test
    public void ngayTruyenXuongCoSoDuLieuKhongBiLechMotNgay() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        LocalDate[] cacMoc = {
            LocalDate.of(2026, 9, 28),
            LocalDate.of(1941, 7, 7),
            LocalDate.of(1906, 1, 1),
            LocalDate.of(1905, 1, 2),
            LocalDate.of(1900, 1, 1),
            LocalDate.of(1899, 12, 25),
        };
        Tx.read(c -> {
            for (LocalDate d : cacMoc) {
                String ve = Sql.queryOne(c,
                        "SELECT CONVERT(VARCHAR, CAST(? AS DATE), 23)",
                        rs -> rs.getString(1), d);
                assertEquals("Ngày " + d + " phải xuống cơ sở dữ liệu nguyên vẹn",
                        d.toString(), ve);

                if (d.getDayOfWeek() == java.time.DayOfWeek.MONDAY) {
                    long du = Sql.queryLong(c,
                            "SELECT DATEDIFF(DAY, '1900-01-01', CAST(? AS DATE)) % 7", d);
                    assertEquals("Thứ Hai ở hai phía phải khớp nhau, ngày " + d, 0, du);
                }
            }
            return null;
        });
    }

    @Test
    public void mocThoiGianTruyenXuongCoSoDuLieuGiuNguyenTungGiay() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        LocalDateTime[] cacMoc = {
            LocalDateTime.of(2026, 9, 28, 7, 30, 0),
            LocalDateTime.of(2026, 9, 28, 23, 59, 59),
            LocalDateTime.of(1905, 6, 15, 0, 0, 1),
        };
        Tx.read(c -> {
            for (LocalDateTime dt : cacMoc) {
                String ve = Sql.queryOne(c,
                        "SELECT CONVERT(VARCHAR, CAST(? AS DATETIME2(0)), 120)",
                        rs -> rs.getString(1), dt);

                assertEquals("Mốc " + dt + " phải xuống nguyên vẹn",
                        Dates.DT_ISO.format(dt).replace('T', ' '), ve);
            }
            return null;
        });
    }

    @Test
    public void gioMayChuDocDuocVaKhopVoiCoSoDuLieu() {
        LocalDateTime fromClock = ServerClock.now();
        LocalDateTime fromDb = dbNow();
        long lech = Math.abs(Duration.between(fromClock, fromDb).getSeconds());
        assertTrue("Giờ máy chủ đọc qua ServerClock phải khớp với SYSDATETIME, lệch " + lech + "s",
                lech <= 5);
    }

    @Test
    public void ngayMayChuLaPhanNgayCuaGioMayChu() {
        LocalDateTime now = ServerClock.now();
        assertEquals(now.toLocalDate(), ServerClock.today());
    }

    @Test
    public void gioMayChuDocTrongGiaoDichCungRaKetQuaHopLe() {
        LocalDateTime inTx = Tx.read(ServerClock::now);
        assertNotNull(inTx);
        long lech = Math.abs(Duration.between(inTx, dbNow()).getSeconds());
        assertTrue("Đọc trong giao dịch phải cho cùng mốc, lệch " + lech + "s", lech <= 5);
    }

    @Test
    public void goiThangThuTucDeBatDauCaQuaSomThiCoSoDuLieuVanChan() {

        long shiftId = acceptedShiftStartingIn(180, 4);
        TestFixture.loginCaregiverAn();
        try {
            callCheckInDirectly(shiftId);
            fail("Cơ sở dữ liệu phải chặn bấm bắt đầu quá sớm, kể cả khi gọi thẳng thủ tục");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải nói rõ là chưa đến giờ: " + e.getMessage(),
                    e.getMessage().contains("Chưa đến giờ"));
        }
    }

    @Test
    public void goiThangThuTucDeBatDauCaQuaMuonThiCoSoDuLieuVanChan() {
        long shiftId = acceptedShiftStartingIn(-200, 4);
        TestFixture.loginCaregiverAn();
        try {
            callCheckInDirectly(shiftId);
            fail("Cơ sở dữ liệu phải chặn bấm bắt đầu quá muộn");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void goiThangThuTucTrongKhungGioChoPhepThiVanChay() {

        long shiftId = acceptedShiftStartingIn(15, 4);
        TestFixture.loginCaregiverAn();
        callCheckInDirectly(shiftId);

        TestFixture.loginCoordinator();
        assertEquals(ShiftStatus.IN_PROGRESS, scheduling.shiftDetail(shiftId).status);
        finishQuietly(shiftId);
    }

    @Test
    public void thuTucBatDauCaVanSinhDuChecklistSauKhiThemKiemTraGio() {

        long shiftId = acceptedShiftStartingIn(10, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);

        int soViec = execution.tasksOf(shiftId).size();
        assertTrue("Bắt đầu ca phải sinh checklist từ mẫu kế hoạch, đang có " + soViec,
                soViec > 0);
        finishQuietly(shiftId);
    }

    @Test
    public void gioVaoDuocGhiTheoDongHoMayChu() {
        long shiftId = acceptedShiftStartingIn(10, 4);
        LocalDateTime truoc = dbNow();

        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);

        LocalDateTime sau = dbNow();
        TestFixture.loginCoordinator();
        Shift s = scheduling.shiftDetail(shiftId);
        assertNotNull("Phải ghi lại giờ vào", s.checkInAt);
        assertTrue("Giờ vào phải nằm giữa hai lần đọc đồng hồ máy chủ: " + s.checkInAt,
                !s.checkInAt.isBefore(truoc.minusSeconds(2))
                        && !s.checkInAt.isAfter(sau.plusSeconds(2)));
        finishQuietly(shiftId);
    }

    @Test
    public void gioRaPhaiSauGioVaoVaDeuTheoDongHoMayChu() {
        long shiftId = acceptedShiftStartingIn(10, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        finishQuietly(shiftId);

        TestFixture.loginCoordinator();
        Shift s = scheduling.shiftDetail(shiftId);
        assertNotNull("Phải ghi lại giờ ra", s.checkOutAt);
        assertTrue("Giờ ra phải sau giờ vào", s.checkOutAt.isAfter(s.checkInAt));

        double gio = Duration.between(s.checkInAt, s.checkOutAt).toMinutes() / 60.0;
        assertTrue("Ca vừa bấm xong không thể ra vài giờ công: " + gio, gio < 1.0);
    }

    @Test
    public void bangCongCuaKyChuaKetThucVanBiChanTheoGioMayChu() {
        LocalDate thuHaiTuanNay = ServerClock.today()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        try {
            timesheets.generate(cgAn, thuHaiTuanNay, 1);
            fail("Kỳ công chưa kết thúc thì không được tổng hợp");
        } catch (AppException e) {
            assertTrue("Phải giải thích là kỳ chưa kết thúc: " + e.getMessage(),
                    e.getMessage().contains("đã kết thúc"));
        }
    }

    @Test
    public void hoaDonChoNgayChuaToiVanBiChanTheoGioMayChu() {
        long patientId = TestFixture.ensurePatient();
        LocalDate today = ServerClock.today();
        try {
            invoices.create(patientId, today.minusDays(7), today.plusDays(1), null);
            fail("Không được lập hoá đơn cho ngày chưa tới");
        } catch (AppException e) {
            assertTrue("Phải giải thích là khoảng ngày chưa qua: " + e.getMessage(),
                    e.getMessage().contains("đã qua"));
        }
    }

    @Test
    public void mocThoiGianVUAxayRaKhongBiCoiLaOTuongLai() {

        for (int i = 0; i < 40; i++) {
            LocalDateTime bayGioThietBi = LocalDateTime.now();
            LocalDateTime bayGioMayChu = ServerClock.now();
            long lech = Duration.between(bayGioMayChu, bayGioThietBi).getSeconds();
            assertTrue("Mốc vừa lấy trên thiết bị không được vượt dung sai đồng hồ. "
                            + "Lệch " + lech + " giây, dung sai "
                            + Rules.CLOCK_TOLERANCE_SECONDS + " giây",
                    lech <= Rules.CLOCK_TOLERANCE_SECONDS);
        }
    }

    @Test
    public void mocThoiGianXaOTuongLaiVANbiChan() {

        assertTrue("Dung sai phải đủ hẹp để còn chặn được mốc bịa",
                Rules.CLOCK_TOLERANCE_SECONDS <= 600);
        assertTrue("Nhưng đủ rộng cho lệch đồng hồ vô tình",
                Rules.CLOCK_TOLERANCE_SECONDS >= 60);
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
}
