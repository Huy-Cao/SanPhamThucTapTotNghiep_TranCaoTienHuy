package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.data.offline.ShiftActionSender;
import com.example.appchamsocbenhnhan.core.offline.PendingAction;
import com.example.appchamsocbenhnhan.core.offline.OfflineQueue;
import com.example.appchamsocbenhnhan.core.offline.FileActionStore;
import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.util.ServerClock;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.dao.VitalDao;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.CaptureMode;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.NoteSource;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.model.VitalSource;
import com.example.appchamsocbenhnhan.domain.service.OfflineSync;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.domain.service.VitalService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class CaptureProvenanceTest {

    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftExecutionService execution = new ShiftExecutionService();
    private final VitalService vitals = new VitalService();
    private final ShiftDao shiftDao = new ShiftDao();
    private final VitalDao vitalDao = new VitalDao();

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

    private long runningShift() {
        long shiftId = acceptedShiftStartingIn(5, 4);
        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);
        return shiftId;
    }

    @Test
    public void bamNgoaiTuyenDungGioThiKhongCanAiDuyet() {
        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);
        LocalDateTime device = start.plusMinutes(2);
        LocalDateTime server = device.plusHours(3);

        OfflineSync.Result r = OfflineSync.reconcile(
                device, server, start, start.plusHours(4));

        assertEquals(CaptureMode.OFFLINE, r.mode);
        assertFalse("Ba tiếng nằm trong hàng đợi là bình thường ở vùng mất sóng",
                r.needsReview);
    }

    @Test
    public void doLechDongHoLonMotMinhKhongBiCoiLaDauHieuGianLan() {

        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);
        OfflineSync.Result r = OfflineSync.reconcile(
                start, start.plusHours(4), start, start.plusHours(4));

        assertTrue("Độ lệch phải được ghi lại", r.skewSeconds > 4 * 3600 - 60);
        assertFalse("Nhưng độ lệch lớn một mình không phải là dấu hiệu", r.needsReview);
    }

    @Test
    public void khaiBatDauSomHonLichThiPhaiDuyet() {

        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);
        LocalDateTime device = start.minusHours(3);
        OfflineSync.Result r = OfflineSync.reconcile(
                device, start.plusHours(1), start, start.plusHours(4));

        assertTrue("Khai sớm hơn lịch phải bị đánh dấu", r.needsReview);
        assertTrue("Lý do phải nói rõ là sớm hơn lịch: " + r.reviewReason,
                r.reviewReason.contains("sớm hơn lịch"));
    }

    @Test
    public void denSomTrongNguongChoPhepThiVanBinhThuong() {

        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);
        OfflineSync.Result r = OfflineSync.reconcile(
                start.minusMinutes(15), start.plusHours(1), start, start.plusHours(4));
        assertFalse(r.needsReview);
    }

    @Test
    public void dongHoMayChayNhanhHonMayChuThiPhaiDuyet() {

        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);
        OfflineSync.Result r = OfflineSync.reconcile(
                start.plusHours(2), start, start, start.plusHours(4));

        assertTrue(r.needsReview);
        assertTrue("Lý do phải nói rõ là đồng hồ chạy nhanh: " + r.reviewReason,
                r.reviewReason.contains("chạy nhanh"));
        assertTrue("Độ lệch phải là số âm", r.skewSeconds < 0);
    }

    @Test
    public void thaoTacQuaCuThiChuyenSangDienNhapTayCoDuyet() {
        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);
        OfflineSync.Result r = OfflineSync.reconcile(
                start, start.plusHours(Rules.OFFLINE_MAX_AGE_HOURS + 5),
                start, start.plusHours(4));

        assertEquals("Quá cũ thì không còn là ngoại tuyến bình thường",
                CaptureMode.MANUAL, r.mode);
        assertTrue(r.needsReview);
    }

    @Test
    public void thieuMocThoiGianThiVanNhanNhungPhaiDuyet() {
        OfflineSync.Result r = OfflineSync.reconcile(null, LocalDateTime.now(), null, null);
        assertEquals(CaptureMode.MANUAL, r.mode);
        assertTrue(r.needsReview);
        assertNotNull("Phải giải thích vì sao cần duyệt", r.reviewReason);
    }

    @Test
    public void khaiBatDauSauKhiCaDaKetThucThiPhaiDuyet() {
        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);
        LocalDateTime end = start.plusHours(4);
        OfflineSync.Result r = OfflineSync.reconcile(
                end.plusMinutes(30), end.plusHours(1), start, end);
        assertTrue(r.needsReview);
    }

    @Test
    public void chiNhungViecPhaiLamTaiNhaNguoiBenhMoiChayDuocNgoaiTuyen() {

        assertTrue(OfflineSync.allowedOffline("CHECK_IN"));
        assertTrue(OfflineSync.allowedOffline("CHECK_OUT"));
        assertTrue(OfflineSync.allowedOffline("VITAL_RECORD"));
        assertTrue(OfflineSync.allowedOffline("MEDICATION_RECORD"));

        assertFalse("Chốt bảng công ngoại tuyến thì không biết kỳ đã chốt chưa",
                OfflineSync.allowedOffline("TIMESHEET_LOCK"));
        assertFalse("Phân công ngoại tuyến thì không biết người kia đã bận chưa",
                OfflineSync.allowedOffline("ASSIGN_SHIFT"));
        assertFalse("Phát hành hoá đơn là việc về tiền",
                OfflineSync.allowedOffline("INVOICE_ISSUE"));
        assertFalse("Thao tác lạ thì mặc định là không",
                OfflineSync.allowedOffline("XOA_HET"));
        assertFalse(OfflineSync.allowedOffline(null));
    }

    @Test
    public void tiLeNgoaiTuyenChiCoYNghiaKhiDuSoCa() {

        assertFalse("Ba ca thì tỉ lệ chưa có ý nghĩa thống kê",
                OfflineSync.rateNeedsAttention(1, 0, 3));
        assertFalse("Không có ca nào thì không kết luận gì",
                OfflineSync.rateNeedsAttention(0, 0, 0));
        assertFalse("Hai trên hai mươi là 10%, dưới ngưỡng",
                OfflineSync.rateNeedsAttention(2, 0, 20));
        assertTrue("Tám trên hai mươi là 40%, đáng để hỏi",
                OfflineSync.rateNeedsAttention(5, 3, 20));
    }

    @Test
    public void dongBoBamCaNgoaiTuyenThiGhiCaHaiMocGio() {
        long shiftId = acceptedShiftStartingIn(-30, 4);
        LocalDateTime deviceAt = Tx.read(c -> ServerClock.now(c)).minusMinutes(25);

        TestFixture.loginCaregiverAn();
        execution.syncOfflineCheckIn(shiftId, deviceAt,
                "Nhà người bệnh ở vùng không có sóng, bấm xong mới ra đường lớn gửi lên",
                UUID.randomUUID().toString());

        TestFixture.loginCoordinator();
        assertEquals(ShiftStatus.IN_PROGRESS, scheduling.shiftDetail(shiftId).status);
        assertEquals(CaptureMode.OFFLINE, Tx.read(c -> shiftDao.captureModeOf(c, shiftId)));
        assertNotNull("Phải ghi lại độ lệch đồng hồ",
                Tx.read(c -> shiftDao.clockSkewOf(c, shiftId)));

        Shift s = scheduling.shiftDetail(shiftId);
        assertNotNull("Phải có giờ vào", s.checkInAt);
        long lech = Math.abs(java.time.Duration.between(deviceAt, s.checkInAt).toMinutes());
        assertTrue("Giờ vào phải là giờ NGƯỜI CHĂM SÓC BẤM, không phải giờ đồng bộ. "
                        + "Lệch " + lech + " phút", lech <= 1);
        finishQuietly(shiftId);
    }

    @Test
    public void guiLaiCungMaThaoTacThiKhongTaoBanGhiThuHai() {

        long shiftId = acceptedShiftStartingIn(-20, 4);
        LocalDateTime deviceAt = Tx.read(c -> ServerClock.now(c)).minusMinutes(15);
        String actionId = UUID.randomUUID().toString();

        TestFixture.loginCaregiverAn();
        execution.syncOfflineCheckIn(shiftId, deviceAt, "Mất sóng trong nhà người bệnh",
                actionId);
        execution.syncOfflineCheckIn(shiftId, deviceAt, "Mất sóng trong nhà người bệnh",
                actionId);

        TestFixture.loginCoordinator();
        int soBanGhi = Tx.read(c -> (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shift_executions WHERE shift_id = ?", shiftId));
        assertEquals("Gửi hai lần chỉ được tạo một bản ghi chấm công", 1, soBanGhi);
        finishQuietly(shiftId);
    }

    @Test
    public void thieuLyDoThiKhongDongBoNgoaiTuyenDuoc() {
        long shiftId = acceptedShiftStartingIn(-20, 4);
        TestFixture.loginCaregiverAn();
        try {
            execution.syncOfflineCheckIn(shiftId, LocalDateTime.now(), "mất sóng",
                    UUID.randomUUID().toString());
            fail("Lý do quá ngắn thì phải bị chặn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void thieuMaThaoTacThiKhongDongBoDuoc() {
        long shiftId = acceptedShiftStartingIn(-20, 4);
        TestFixture.loginCaregiverAn();
        try {
            execution.syncOfflineCheckIn(shiftId, LocalDateTime.now(),
                    "Nhà người bệnh không có sóng điện thoại", "  ");
            fail("Không có mã thao tác thì không chặn được gửi trùng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void caBiChuyenNguoiTrongLucMatMangThiBaoRoRang() {
        long shiftId = acceptedShiftStartingIn(-20, 4);

        TestFixture.loginCoordinator();
        long binh = TestFixture.caregiverIdOf("cg_binh");
        TestFixture.ensureElderlyCareSkills(binh);

        TestFixture.goCaCuaNguoiTrongKhoang(binh,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(1));
        scheduling.unassign(shiftId, "Người chăm sóc không liên lạc được, phải đổi người");
        scheduling.assign(shiftId, binh);

        TestFixture.loginCaregiverAn();
        try {
            execution.syncOfflineCheckIn(shiftId, LocalDateTime.now(),
                    "Nhà người bệnh không có sóng điện thoại",
                    UUID.randomUUID().toString());
            fail("Ca đã chuyển người thì không đồng bộ vào được");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
            assertTrue("Thông báo phải chỉ đường phải làm gì: " + e.getMessage(),
                    e.getMessage().contains("điều phối viên"));
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void hangDoiNgoaiTuyenNoiVoiDichVuThatThiCaBatDauDuoc() throws Exception {

        long shiftId = acceptedShiftStartingIn(-20, 4);
        java.io.File f = java.io.File.createTempFile("hangdoi-e2e", ".txt");
        f.delete();
        try {
            OfflineQueue q = new OfflineQueue(new FileActionStore(f));
            PendingAction a = new PendingAction(UUID.randomUUID().toString(), "CHECK_IN",
                    shiftId, Tx.read(c -> ServerClock.now(c)).minusMinutes(15),
                    "Nhà người bệnh trong ngõ sâu, không có sóng", null);

            TestFixture.loginCaregiverAn();
            q.enqueue(a);
            assertEquals(1, q.pendingCount());

            OfflineQueue.SyncResult r = q.sync(new ShiftActionSender());
            assertEquals("Phải gửi được: " + r.describe(), 1, r.sent);
            assertEquals("Gửi xong thì hàng đợi rỗng", 0, q.pendingCount());

            TestFixture.loginCoordinator();
            assertEquals(ShiftStatus.IN_PROGRESS, scheduling.shiftDetail(shiftId).status);
            assertEquals(CaptureMode.OFFLINE,
                    Tx.read(c -> shiftDao.captureModeOf(c, shiftId)));
            finishQuietly(shiftId);
        } finally {
            f.delete();
        }
    }

    @Test
    public void guiLaiSauKhiDaGuiThanhCongThiKhongTaoBanGhiThuHai() throws Exception {

        long shiftId = acceptedShiftStartingIn(-20, 4);
        java.io.File f = java.io.File.createTempFile("hangdoi-trung", ".txt");
        f.delete();
        try {
            OfflineQueue q = new OfflineQueue(new FileActionStore(f));
            String actionId = UUID.randomUUID().toString();
            java.time.LocalDateTime deviceAt =
                    Tx.read(c -> ServerClock.now(c)).minusMinutes(10);

            TestFixture.loginCaregiverAn();
            ShiftActionSender sender = new ShiftActionSender();
            q.enqueue(new PendingAction(actionId, "CHECK_IN", shiftId, deviceAt,
                    "Vùng không có sóng điện thoại", null));
            assertEquals(1, q.sync(sender).sent);

            q.enqueue(new PendingAction(actionId, "CHECK_IN", shiftId, deviceAt,
                    "Vùng không có sóng điện thoại", null));
            assertEquals("Lần gửi lại phải im lặng đi qua", 1, q.sync(sender).sent);

            TestFixture.loginCoordinator();
            int soBanGhi = Tx.read(c -> (int) Sql.queryLong(c,
                    "SELECT COUNT(*) FROM shift_executions WHERE shift_id = ?", shiftId));
            assertEquals("Vẫn chỉ một bản ghi chấm công", 1, soBanGhi);
            finishQuietly(shiftId);
        } finally {
            f.delete();
        }
    }

    @Test
    public void loaiThaoTacChuaNoiThiHongVINHVIENchuKhongKetHangDoi() throws Exception {

        java.io.File f = java.io.File.createTempFile("hangdoi-chuanoi", ".txt");
        f.delete();
        try {
            OfflineQueue q = new OfflineQueue(new FileActionStore(f));
            TestFixture.loginCaregiverAn();
            q.enqueue(new PendingAction(UUID.randomUUID().toString(), "TASK_DONE", 1,
                    java.time.LocalDateTime.now(), "Không có sóng ở nhà người bệnh", null));

            OfflineQueue.SyncResult r = q.sync(new ShiftActionSender());
            assertEquals(0, r.sent);
            assertEquals("Phải đánh dấu hỏng vĩnh viễn để không kẹt hàng đợi", 1, r.dead);
            assertEquals(0, q.pendingCount());
            assertEquals("Nhưng vẫn giữ lại để người dùng thấy", 1, q.deadCount());
        } finally {
            TestFixture.loginCoordinator();
            f.delete();
        }
    }

    @Test
    public void ghiChuGiongNoiPhaiKemBanChepTho() {
        long shiftId = runningShift();
        doneAllTasks(shiftId);
        try {
            execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null,
                    "Người bệnh ăn hết suất, đi lại được trong nhà",
                    null, null, NoteSource.VOICE, null);
            fail("Thiếu bản chép thô thì không lưu được");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
            assertTrue("Phải giải thích vì sao cần bản thô: " + e.getMessage(),
                    e.getMessage().contains("đối chiếu"));
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void banChepQuaNganThiBiChanVaGiaiThichVISAO() {
        long shiftId = runningShift();
        doneAllTasks(shiftId);
        try {
            execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null,
                    "ổn", null, null, NoteSource.VOICE, "ổn");
            fail("Bản chép quá ngắn gần như luôn là máy nghe hụt");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void banChepThoMaKhongDanhDauLaGiongNoiThiBiChan() {

        long shiftId = runningShift();
        doneAllTasks(shiftId);
        try {
            execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null,
                    "Người bệnh ăn hết suất, đi lại được trong nhà",
                    null, null, NoteSource.TYPED, "nguoi benh an het xuat");
            fail("Có bản chép thô mà đánh dấu là gõ tay thì mâu thuẫn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void ghiChuGiongNoiHopLeThiLuuCaBanDaSuaLanBanTho() {
        long shiftId = runningShift();
        doneAllTasks(shiftId);

        String daSua = "Người bệnh uống 15 miligam thuốc huyết áp, ăn hết suất trưa";
        String banTho = "người bệnh uống 50 miligam thuốc huyết áp ăn hết xuất trưa";

        execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null,
                daSua, null, null, NoteSource.VOICE, banTho);

        TestFixture.loginCoordinator();
        Object[] luu = Tx.read(c -> Sql.queryOne(c,
                "SELECT note, note_source, voice_raw_text FROM care_records WHERE shift_id = ?",
                rs -> new Object[]{rs.getString(1), rs.getString(2), rs.getString(3)},
                shiftId));
        assertEquals("Nội dung lưu phải là bản người đã sửa", daSua, luu[0]);
        assertEquals("VOICE", luu[1]);
        assertEquals("Bản thô phải được giữ nguyên để đối chiếu", banTho, luu[2]);
    }

    @Test
    public void ghiChuGoTayNhuCuVanChayBinhThuong() {

        long shiftId = runningShift();
        doneAllTasks(shiftId);
        execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null,
                "Ghi chú gõ tay bình thường");

        TestFixture.loginCoordinator();
        String src = Tx.read(c -> Sql.queryOne(c,
                "SELECT note_source FROM care_records WHERE shift_id = ?",
                rs -> rs.getString(1), shiftId));
        assertNull("Không khai nguồn thì để trống, không gán giá trị giả", src);
    }

    @Test
    public void ghiChiSoTuThietBiThiLuuKemTenMay() {
        long shiftId = runningShift();
        VitalMeasurement m = new VitalMeasurement();
        m.systolic = 128;
        m.diastolic = 82;
        m.pulse = 74;
        m.source = VitalSource.DEVICE;
        m.deviceModel = "Omron HEM-7156T";
        m.deviceId = "OM-2026-0417";

        long id = vitals.record(shiftId, m);
        assertTrue(id > 0);

        List<VitalMeasurement> ds = vitals.forShift(shiftId);
        assertEquals(1, ds.size());
        assertEquals(VitalSource.DEVICE, ds.get(0).source);
        assertEquals("Omron HEM-7156T", ds.get(0).deviceModel);
        assertFalse("Chỉ số bình thường thì không đánh dấu", ds.get(0).abnormal);
        finishQuietly(shiftId);
    }

    @Test
    public void thietBiKhongKhaiTenMayThiBiChan() {
        long shiftId = runningShift();
        VitalMeasurement m = new VitalMeasurement();
        m.pulse = 80;
        m.source = VitalSource.DEVICE;
        try {
            vitals.record(shiftId, m);
            fail("Số đo của máy mà không biết máy nào thì không đối chiếu được");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
            assertTrue("Phải giải thích vì sao cần tên máy: " + e.getMessage(),
                    e.getMessage().contains("đo sai"));
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void soDoCuTrongBoNhoMayThiBiChan() {

        long shiftId = runningShift();
        VitalMeasurement m = new VitalMeasurement();
        m.pulse = 80;
        m.source = VitalSource.DEVICE;
        m.deviceModel = "Omron HEM-7156T";
        m.measuredAt = Tx.read(c -> ServerClock.now(c)).minusHours(20);
        try {
            vitals.record(shiftId, m);
            fail("Số đo của 20 tiếng trước không thuộc ca này");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void chiSoBatThuongVANDuocLuuVaChiDanhDau() {

        long shiftId = runningShift();
        VitalMeasurement m = new VitalMeasurement();
        m.systolic = 195;
        m.diastolic = 110;
        m.pulse = 132;
        m.spo2 = 88;
        m.source = VitalSource.MANUAL;

        long id = vitals.record(shiftId, m);
        assertTrue("Số bất thường vẫn phải lưu được", id > 0);
        assertTrue("Nhưng phải được đánh dấu", vitals.forShift(shiftId).get(0).abnormal);
        finishQuietly(shiftId);
    }

    @Test
    public void soPhiLyVeSinhLyThiBiChan() {

        long shiftId = runningShift();
        int[][] xau = {{400, 0}, {0, 0}};
        VitalMeasurement m = new VitalMeasurement();
        m.pulse = 400;
        try {
            vitals.record(shiftId, m);
            fail("Mạch 400 là gõ nhầm");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }

        VitalMeasurement m2 = new VitalMeasurement();
        m2.systolic = 80;
        m2.diastolic = 120;
        try {
            vitals.record(shiftId, m2);
            fail("Tâm thu phải cao hơn tâm trương");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
        finishQuietly(shiftId);
    }

    @Test
    public void lanDoRongThiBiChan() {
        long shiftId = runningShift();
        try {
            vitals.record(shiftId, new VitalMeasurement());
            fail("Bản ghi rỗng chỉ làm nhiễu lịch sử");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        } finally {
            finishQuietly(shiftId);
        }
    }

    @Test
    public void chiGhiDuocChiSoChoCaCuaChinhMinh() {
        long shiftId = runningShift();
        TestFixture.loginCaregiverBinh();
        VitalMeasurement m = new VitalMeasurement();
        m.pulse = 80;
        try {
            vitals.record(shiftId, m);
            fail("Đây là hồ sơ sức khoẻ của người bệnh do người khác phụ trách");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginCaregiverAn();
            finishQuietly(shiftId);
        }
    }

    @Test
    public void goLanDoGhiNhamPhaiCoLyDoVaKhongXoaVatLy() {

        long shiftId = runningShift();
        VitalMeasurement m = new VitalMeasurement();
        m.pulse = 80;
        long id = vitals.record(shiftId, m);

        try {
            vitals.discard(shiftId, id, "nhầm");
            fail("Lý do quá ngắn thì phải bị chặn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }

        vitals.discard(shiftId, id, "Bấm nhầm vào máy đo của người nhà chứ không phải người bệnh");
        assertEquals("Gỡ rồi thì không còn trong danh sách", 0, vitals.forShift(shiftId).size());

        int conTrongBang = Tx.read(c -> (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM vital_readings WHERE reading_id = ?", id));
        assertEquals("Nhưng dòng dữ liệu vẫn còn nguyên, chỉ ngừng hiệu lực",
                1, conTrongBang);
        finishQuietly(shiftId);
    }

    @Test
    public void soDoTrongCaChayVaoDuocPhanTichXuHuongCuaCN69() {

        long shiftId = runningShift();
        VitalMeasurement m = new VitalMeasurement();
        m.systolic = 132;
        m.diastolic = 84;
        m.source = VitalSource.DEVICE;
        m.deviceModel = "Omron HEM-7156T";
        long id = vitals.record(shiftId, m);

        TestFixture.loginCoordinator();
        long patientId = scheduling.shiftDetail(shiftId).patientId;
        int trongView = Tx.read(c -> (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM v_patient_vitals WHERE patient_id = ? "
              + "AND care_record_id = ?", patientId, -id));
        assertEquals("Lần đo trong ca phải xuất hiện trong nguồn dữ liệu của CN-69",
                1, trongView);
        finishQuietly(shiftId);
    }

    @Test
    public void khongGhiDuocChiSoKhiCaChuaBatDau() {
        long shiftId = acceptedShiftStartingIn(60, 4);
        TestFixture.loginCaregiverAn();
        VitalMeasurement m = new VitalMeasurement();
        m.pulse = 80;
        try {
            vitals.record(shiftId, m);
            fail("Chỉ số phải được ghi trong lúc đang chăm sóc");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    private void doneAllTasks(long shiftId) {
        for (TaskRecord t : execution.tasksOf(shiftId)) {
            if (t.mandatory && !t.done) {
                execution.setTaskDone(shiftId, t.taskRecordId, true, null);
            }
        }
    }

    private void finishQuietly(long shiftId) {
        try {
            TestFixture.loginCaregiverAn();
            doneAllTasks(shiftId);
            execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null, null);
        } catch (RuntimeException ignored) {

        } finally {
            TestFixture.loginCoordinator();
        }
    }
}
