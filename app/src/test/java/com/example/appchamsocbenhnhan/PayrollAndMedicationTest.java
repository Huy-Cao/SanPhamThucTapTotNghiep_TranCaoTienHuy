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
import com.example.appchamsocbenhnhan.data.dao.NotificationDao;
import com.example.appchamsocbenhnhan.data.model.Invoice;
import com.example.appchamsocbenhnhan.data.model.InvoiceLine;
import com.example.appchamsocbenhnhan.data.model.Medication;
import com.example.appchamsocbenhnhan.data.model.MedicationAdministration;
import com.example.appchamsocbenhnhan.data.model.Payment;
import com.example.appchamsocbenhnhan.data.model.Timesheet;
import com.example.appchamsocbenhnhan.data.model.TimesheetLine;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.AdministrationStatus;
import com.example.appchamsocbenhnhan.domain.model.InvoiceStatus;
import com.example.appchamsocbenhnhan.domain.model.MedicationRoute;
import com.example.appchamsocbenhnhan.domain.model.PaymentMethod;
import com.example.appchamsocbenhnhan.domain.model.TimesheetStatus;
import com.example.appchamsocbenhnhan.domain.model.VarianceFlag;
import com.example.appchamsocbenhnhan.domain.service.InvoiceService;
import com.example.appchamsocbenhnhan.domain.service.MedicationService;
import com.example.appchamsocbenhnhan.domain.service.TimesheetService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class PayrollAndMedicationTest {

    private final TimesheetService timesheets = new TimesheetService();
    private final InvoiceService invoices = new InvoiceService();
    private final MedicationService medications = new MedicationService();
    private final NotificationDao notifications = new NotificationDao();

    private LocalDate week;

    private static final BigDecimal RATE = new BigDecimal("100000.00");

    private static long cgAn;
    private static long cgBinh;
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
        patientId = TestFixture.ensurePatient();
        TestFixture.ensureCarePlan();
        TestFixture.clearPayrollAndMeds(patientId, cgAn, cgBinh);

        week = TestFixture.nextPayrollWeek(6);
    }

    @Test
    public void kyCongKhongBatDauThuHaiThiBiChan() {

        try {
            timesheets.generate(cgAn, week.plusDays(2), 1);
            fail("Phải chặn kỳ công không bắt đầu vào thứ Hai");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải giải thích vì sao: " + e.getMessage(),
                    e.getMessage().contains("thứ Hai"));
        }
    }

    @Test
    public void kyCongChuaKetThucThiBiChan() {

        LocalDate thisMonday = LocalDate.now()
                .minusDays(LocalDate.now().getDayOfWeek().getValue() - 1L);
        try {
            timesheets.generate(cgAn, thisMonday, 1);
            fail("Phải chặn tổng hợp kỳ chưa kết thúc");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void tongHopDungSoCaVaDungSoTien() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        TestFixture.completedShift(cgAn, week.plusDays(1), 8, 4, 4, RATE);

        long id = timesheets.generate(cgAn, week, 1);
        Timesheet t = timesheets.byId(id);

        assertEquals(TimesheetStatus.DRAFT, t.status);
        assertEquals("Hai ca trong kỳ", 2, t.lines.size());
        assertEquals("8 giờ trong định mức", 0,
                new BigDecimal("8.00").compareTo(t.regularHours));
        assertEquals("Chưa vượt định mức tuần", 0,
                BigDecimal.ZERO.compareTo(t.overtimeHours));
        assertEquals("8 giờ x 100.000đ", 0,
                new BigDecimal("800000.00").compareTo(t.totalAmount));
    }

    @Test
    public void donGiaLayTheoLucPhanCongChuKhongPhaiDonGiaHienTai() {

        TestFixture.completedShift(cgAn, week, 8, 4, 4, new BigDecimal("80000.00"));

        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE caregivers SET hourly_rate = 250000 WHERE caregiver_id = ?", cgAn));

        long id = timesheets.generate(cgAn, week, 1);
        Timesheet t = timesheets.byId(id);

        assertEquals("Phải dùng đơn giá đã chốt lúc phân công", 0,
                new BigDecimal("80000.00").compareTo(t.lines.get(0).agreedRate));
        assertEquals("4 giờ x 80.000đ", 0,
                new BigDecimal("320000.00").compareTo(t.totalAmount));
    }

    @Test
    public void gioVuotDinhMucTuanDuocTraHeSoCaoHon() {

        for (int i = 0; i < 6; i++) {
            TestFixture.completedShift(cgAn, week.plusDays(i), 8, 8, 8, RATE);
        }

        long id = timesheets.generate(cgAn, week, 1);
        Timesheet t = timesheets.byId(id);

        assertEquals("Đúng 40 giờ trong định mức", 0,
                new BigDecimal("40.00").compareTo(t.regularHours));
        assertEquals("8 giờ vượt định mức", 0,
                new BigDecimal("8.00").compareTo(t.overtimeHours));

        assertEquals("Giờ vượt phải trả hệ số " + Rules.OVERTIME_MULTIPLIER, 0,
                new BigDecimal("5200000.00").compareTo(t.totalAmount));
    }

    @Test
    public void motCaKhongDuocTraCongHaiLan() {

        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);

        long first = timesheets.generate(cgAn, week, 1);
        assertEquals(1, timesheets.byId(first).lines.size());

        long second = timesheets.generate(cgAn, week.plusDays(7), 1);
        Timesheet t2 = timesheets.byId(second);
        assertTrue("Ca đã tính công không được vào bảng công khác", t2.lines.isEmpty());
        assertEquals("Không phát sinh tiền", 0, BigDecimal.ZERO.compareTo(t2.totalAmount));
    }

    @Test
    public void sinhLaiBangCongNhapThiKhongNhanDoiSoDong() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);

        long id = timesheets.generate(cgAn, week, 1);
        timesheets.generate(cgAn, week, 1);
        timesheets.generate(cgAn, week, 1);

        Timesheet t = timesheets.byId(id);
        assertEquals("Sinh lại ba lần vẫn chỉ một dòng đang hiệu lực", 1, t.lines.size());
        assertEquals(0, new BigDecimal("400000.00").compareTo(t.totalAmount));
    }

    @Test
    public void gioLechNhieuThiDanhDauVaChanChotKhiChuaGhiChu() {

        TestFixture.completedShift(cgAn, week, 8, 4, 7, RATE);

        long id = timesheets.generate(cgAn, week, 1);
        Timesheet t = timesheets.byId(id);

        assertEquals(VarianceFlag.OVER_SCHEDULE, t.lines.get(0).flag);
        assertEquals("Chưa ai ghi chú", 1, t.unreviewedCount());

        try {
            timesheets.lock(id);
            fail("Phải chặn chốt khi còn dòng bất thường chưa ai xem");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu số dòng: " + e.getMessage(),
                    e.getMessage().contains("Còn 1 dòng"));
        }
    }

    @Test
    public void ghiChuXongThiChotDuoc() {
        TestFixture.completedShift(cgAn, week, 8, 4, 7, RATE);
        long id = timesheets.generate(cgAn, week, 1);
        Timesheet t = timesheets.byId(id);

        timesheets.reviewLine(id, t.lines.get(0).lineId,
                "Người bệnh trở bệnh nên ở lại thêm, điều phối viên đã đồng ý qua điện thoại.");
        timesheets.lock(id);

        Timesheet after = timesheets.byId(id);
        assertEquals(TimesheetStatus.LOCKED, after.status);
        assertNotNull("Phải ghi ai chốt", after.lockedByName);
        assertNotNull("Phải ghi thời điểm chốt", after.lockedAt);
    }

    @Test
    public void caKhongCoGioKetThucThiTraTheoGioLichVaBiDanhDau() {

        TestFixture.completedShiftNoCheckout(cgAn, week, 8, 4, RATE);

        long id = timesheets.generate(cgAn, week, 1);
        TimesheetLine l = timesheets.byId(id).lines.get(0);

        assertEquals(VarianceFlag.NO_CHECKOUT, l.flag);
        assertEquals("Trả theo giờ lịch", 0, new BigDecimal("4.00").compareTo(l.payableHours));
        assertEquals(0, new BigDecimal("400000.00").compareTo(l.amount));
    }

    @Test
    public void bangCongDaChotThiKhongSinhLaiDuoc() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = timesheets.generate(cgAn, week, 1);
        timesheets.lock(id);

        try {
            timesheets.generate(cgAn, week, 1);
            fail("Bảng công đã chốt thì không sinh lại");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
            assertTrue("Phải chỉ đường xử lý: " + e.getMessage(),
                    e.getMessage().contains("dòng điều chỉnh"));
        }
    }

    @Test
    public void chotBangCongHaiLanThiLanSauBiChan() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = timesheets.generate(cgAn, week, 1);
        timesheets.lock(id);
        try {
            timesheets.lock(id);
            fail("Không chốt được hai lần");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void bangCongDaChotThiKhongGhiChuDuocNua() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = timesheets.generate(cgAn, week, 1);
        TimesheetLine l = timesheets.byId(id).lines.get(0);
        timesheets.lock(id);

        try {
            timesheets.reviewLine(id, l.lineId, "Ghi chú sau khi đã chốt");
            fail("Bảng công đã chốt thì không sửa được");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void nguoiChamSocKhongXemDuocBangCongCuaNguoiKhac() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = timesheets.generate(cgAn, week, 1);

        TestFixture.loginCaregiverBinh();
        try {
            timesheets.byId(id);
            fail("Không xem được bảng công của người khác");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiChamSocXemDuocBangCongCuaChinhMinh() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        timesheets.generate(cgAn, week, 1);

        TestFixture.loginCaregiverAn();
        List<Timesheet> mine = timesheets.myTimesheets(20);
        assertFalse("Phải thấy bảng công của mình", mine.isEmpty());
    }

    @Test
    public void lapHoaDonDungCaVaDungDonGiaCuaGiaDinh() {

        TestFixture.completedShift(cgAn, week, 8, 4, 4, new BigDecimal("80000.00"));

        long id = invoices.create(patientId, week, week.plusDays(6), "Kỳ kiểm thử");
        Invoice v = invoices.byId(id);

        assertEquals(InvoiceStatus.DRAFT, v.status);
        assertEquals("Một ca trong kỳ", 1, v.lines.size());
        assertEquals("Phải dùng đơn giá của gia đình", 0,
                new BigDecimal("100000.00").compareTo(v.lines.get(0).unitPrice));
        assertEquals(0, new BigDecimal("400000.00").compareTo(v.totalAmount));
        assertTrue("Mã hoá đơn phải đúng định dạng: " + v.invoiceCode,
                v.invoiceCode.matches("HD\\d{6}"));
    }

    @Test
    public void tinhTienTheoSoGioNhoHonGiuaLichVaThucTe() {

        TestFixture.completedShift(cgAn, week, 8, 4, 6, RATE);
        TestFixture.completedShift(cgAn, week.plusDays(1), 8, 4, 3, RATE);

        long id = invoices.create(patientId, week, week.plusDays(6), null);
        Invoice v = invoices.byId(id);

        BigDecimal tong = BigDecimal.ZERO;
        for (InvoiceLine l : v.lines) {
            tong = tong.add(l.hours);
        }
        assertEquals("4 giờ theo lịch cộng 3 giờ thực tế", 0,
                new BigDecimal("7.00").compareTo(tong));
    }

    @Test
    public void motCaKhongDuocThuTienHaiLan() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);

        long first = invoices.create(patientId, week, week.plusDays(6), null);
        assertEquals(1, invoices.byId(first).lines.size());

        long second = invoices.create(patientId, week, week.plusDays(6), null);
        Invoice v2 = invoices.byId(second);
        assertTrue("Ca đã xuất hoá đơn không được xuất lại", v2.lines.isEmpty());
    }

    @Test
    public void hoaDonRongThiKhongPhatHanhDuoc() {

        long id = invoices.create(patientId, week.plusDays(21), week.plusDays(27), null);
        try {
            invoices.issue(id);
            fail("Phải chặn phát hành hoá đơn rỗng");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void hoaDonDaPhatHanhThiKhongSuaNoiDungDuoc() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = invoices.create(patientId, week, week.plusDays(6), null);
        invoices.issue(id);

        try {
            invoices.addManualLine(id, "Thêm sau khi phát hành",
                    BigDecimal.ONE, new BigDecimal("50000"));
            fail("Hoá đơn đã phát hành thì khoá nội dung");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void thanhToanVuotSoTienHoaDonThiBiChan() {

        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = invoices.create(patientId, week, week.plusDays(6), null);
        invoices.issue(id);

        try {
            invoices.recordPayment(id, new BigDecimal("500000"), LocalDateTime.now(),
                    PaymentMethod.CASH, null);
            fail("Phải chặn thu quá số tiền hoá đơn");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu số còn lại: " + e.getMessage(),
                    e.getMessage().contains("còn lại"));
        }
    }

    @Test
    public void thanhToanDuThiHoaDonChuyenSangDaThanhToan() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = invoices.create(patientId, week, week.plusDays(6), null);
        invoices.issue(id);

        invoices.recordPayment(id, new BigDecimal("150000"), LocalDateTime.now(),
                PaymentMethod.TRANSFER, "Đợt một");
        assertEquals("Trả một phần thì vẫn đang chờ",
                InvoiceStatus.ISSUED, invoices.byId(id).status);

        invoices.recordPayment(id, new BigDecimal("250000"), LocalDateTime.now(),
                PaymentMethod.CASH, "Đợt hai");

        Invoice v = invoices.byId(id);
        assertEquals(InvoiceStatus.PAID, v.status);
        assertTrue("Không còn nợ", v.isFullyPaid());
        assertEquals("Phải lưu đủ hai lần thanh toán", 2, invoices.payments(id).size());
    }

    @Test
    public void khongGhiThanhToanChoHoaDonChuaPhatHanh() {

        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = invoices.create(patientId, week, week.plusDays(6), null);

        try {
            invoices.recordPayment(id, new BigDecimal("100000"), LocalDateTime.now(),
                    PaymentMethod.CASH, null);
            fail("Chỉ ghi thanh toán cho hoá đơn đã phát hành");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void ngayThanhToanOTuongLaiThiBiChan() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = invoices.create(patientId, week, week.plusDays(6), null);
        invoices.issue(id);

        try {
            invoices.recordPayment(id, new BigDecimal("100000"),
                    LocalDateTime.now().plusDays(3), PaymentMethod.CASH, null);
            fail("Không ghi nhận tiền chưa nhận");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void hoaDonDaCoTienVaoThiKhongHuyDuoc() {

        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long id = invoices.create(patientId, week, week.plusDays(6), null);
        invoices.issue(id);
        invoices.recordPayment(id, new BigDecimal("100000"), LocalDateTime.now(),
                PaymentMethod.CASH, null);

        try {
            invoices.cancel(id, "Gia đình khiếu nại về số tiền trên hoá đơn này.");
            fail("Đã có tiền vào thì không huỷ được");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải chỉ đường xử lý: " + e.getMessage(),
                    e.getMessage().contains("hoàn trả"));
        }
    }

    @Test
    public void huyHoaDonMaKhongNeuLyDoThiBiChan() {
        long id = invoices.create(patientId, week.plusDays(28), week.plusDays(34), null);
        try {
            invoices.cancel(id, "sai");
            fail("Huỷ chứng từ tài chính phải nêu lý do rõ ràng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void huyHoaDonNhapThiCacCaQuayLaiHangChoXuatHoaDon() {
        TestFixture.completedShift(cgAn, week, 8, 4, 4, RATE);
        long first = invoices.create(patientId, week, week.plusDays(6), null);
        assertEquals(1, invoices.byId(first).lines.size());

        invoices.cancel(first, "Chọn nhầm khoảng ngày, lập lại hoá đơn khác.");
        assertEquals(InvoiceStatus.CANCELLED, invoices.byId(first).status);

        long second = invoices.create(patientId, week, week.plusDays(6), null);
        assertTrue("Ca vẫn thuộc hoá đơn đã huỷ cho tới khi được nhả ra",
                invoices.byId(second).lines.isEmpty());
    }

    @Test
    public void themThuocRoiDocLaiDayDu() {
        long id = newMedication("Amlodipine", "5mg", "Mỗi sáng một viên");
        Medication m = findMedication(id);

        assertNotNull(m);
        assertEquals("Amlodipine", m.drugName);
        assertEquals("5mg", m.dose);
        assertEquals(MedicationRoute.ORAL, m.route);
        assertTrue(m.active);
        assertNotNull("Phải biết ai thêm", m.createdByName);
    }

    @Test
    public void themTrungTenThuocDangDungThiBiChan() {

        newMedication("Metformin", "500mg", "Sau ăn sáng");
        try {
            newMedication("metformin", "850mg", "Sau ăn tối");
            fail("Phải chặn thêm trùng tên thuốc đang dùng");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
            assertTrue("Phải chỉ đường xử lý: " + e.getMessage(),
                    e.getMessage().contains("ngừng thuốc cũ"));
        }
    }

    @Test
    public void ngungThuocRoiThemLaiCungTenThiDuoc() {
        long id = newMedication("Aspirin", "81mg", "Mỗi sáng");
        medications.stop(id, "Bác sĩ đổi phác đồ, chuyển sang thuốc khác.");

        long moi = newMedication("Aspirin", "100mg", "Mỗi sáng, liều mới");
        assertTrue(moi > 0 && moi != id);
    }

    @Test
    public void ngungThuocMaKhongNeuLyDoThiBiChan() {
        long id = newMedication("Paracetamol", "500mg", "Khi sốt");
        try {
            medications.stop(id, "het");
            fail("Ngừng thuốc phải nêu lý do rõ ràng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void ngungThuocHaiLanThiLanSauBiChan() {
        long id = newMedication("Omeprazole", "20mg", "Trước ăn sáng");
        medications.stop(id, "Đã hết đợt điều trị theo chỉ định của bác sĩ.");
        try {
            medications.stop(id, "Ngừng lại một lần nữa cho chắc chắn.");
            fail("Thuốc đã ngừng thì không ngừng lại");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void nguoiChamSocKhongThemDuocThuoc() {

        TestFixture.loginCaregiverAn();
        try {
            newMedication("Insulin", "10 đơn vị", "Trước ăn");
            fail("Người chăm sóc không được thêm thuốc");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void ghiNhanChoDungThuocTrongCaCuaMinh() {
        long medId = newMedication("Amlodipine", "5mg", "Mỗi sáng một viên");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        TestFixture.loginCaregiverAn();
        long id = medications.record(shiftId, medId, AdministrationStatus.GIVEN,
                LocalDateTime.now(), null, null);
        assertTrue(id > 0);

        List<MedicationAdministration> list = medications.recordsOfShift(shiftId);
        assertEquals(1, list.size());
        assertEquals(AdministrationStatus.GIVEN, list.get(0).status);
        assertFalse("Cho dùng bình thường thì không cần báo động",
                list.get(0).notifiedCoordinator);
    }

    @Test
    public void ghiNhanChoCaCuaNguoiKhacThiBiChan() {
        long medId = newMedication("Amlodipine", "5mg", "Mỗi sáng");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        TestFixture.loginCaregiverBinh();
        try {
            medications.record(shiftId, medId, AdministrationStatus.GIVEN,
                    LocalDateTime.now(), null, null);
            fail("Không ghi nhận hộ ca của người khác");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void khongPhaiDaChoDungMaThieuLyDoThiBiChan() {

        long medId = newMedication("Amlodipine", "5mg", "Mỗi sáng");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        TestFixture.loginCaregiverAn();
        try {
            medications.record(shiftId, medId, AdministrationStatus.REFUSED,
                    LocalDateTime.now(), null, null);
            fail("Từ chối thuốc bắt buộc nêu lý do");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void nguoiBenhTuChoiThuocThiDieuPhoiVienDuocBaoNgay() {

        long medId = newMedication("Amlodipine", "5mg", "Mỗi sáng");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);
        long dieuPhoiUserId = TestDb.userIdOf("dieuphoi1");

        TestFixture.loginCaregiverAn();
        medications.record(shiftId, medId, AdministrationStatus.REFUSED,
                LocalDateTime.now(), "Người bệnh nói chóng mặt, không chịu uống.",
                "Tôi thấy mệt, để lát nữa");

        TestFixture.loginCoordinator();
        List<MedicationAdministration> list = medications.recordsOfShift(shiftId);
        assertEquals(AdministrationStatus.REFUSED, list.get(0).status);
        assertTrue("Phải đánh dấu đã báo", list.get(0).notifiedCoordinator);
        assertEquals("Phải giữ nguyên văn lời người bệnh",
                "Tôi thấy mệt, để lát nữa", list.get(0).patientWords);

        boolean coBao = false;
        for (com.example.appchamsocbenhnhan.data.model.Notification n
                : notifications.forUser(dieuPhoiUserId, 20)) {
            if (NotificationDao.T_MEDICATION_ALERT.equals(n.type)) {
                coBao = true;
                break;
            }
        }
        assertTrue("Điều phối viên phải nhận được thông báo", coBao);
    }

    @Test
    public void gioGhiNhanNamNgoaiKhoangCaThiBiChan() {

        long medId = newMedication("Amlodipine", "5mg", "Mỗi sáng");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        TestFixture.loginCaregiverAn();
        try {
            medications.record(shiftId, medId, AdministrationStatus.GIVEN,
                    LocalDateTime.now().minusDays(3), null, null);
            fail("Phải chặn ghi nhận ngoài khoảng ca");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void gioGhiNhanOTuongLaiThiBiChan() {
        long medId = newMedication("Amlodipine", "5mg", "Mỗi sáng");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        TestFixture.loginCaregiverAn();
        try {
            medications.record(shiftId, medId, AdministrationStatus.GIVEN,
                    LocalDateTime.now().plusHours(1), null, null);
            fail("Không ghi nhận thời điểm ở tương lai");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void thuocDaNgungThiKhongGhiNhanDuoc() {
        long medId = newMedication("Amlodipine", "5mg", "Mỗi sáng");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);
        medications.stop(medId, "Bác sĩ đã cho ngừng thuốc này từ hôm nay.");

        TestFixture.loginCaregiverAn();
        try {
            medications.record(shiftId, medId, AdministrationStatus.GIVEN,
                    LocalDateTime.now(), null, null);
            fail("Thuốc đã ngừng thì không ghi nhận được");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void demDungSoThuocChuaGhiNhanTrongCa() {

        newMedication("Amlodipine", "5mg", "Mỗi sáng");
        long med2 = newMedication("Metformin", "500mg", "Sau ăn");
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        assertEquals("Hai thuốc chưa ghi nhận", 2, medications.unrecordedCount(shiftId));

        TestFixture.loginCaregiverAn();
        medications.record(shiftId, med2, AdministrationStatus.GIVEN,
                LocalDateTime.now(), null, null);

        assertEquals("Còn một thuốc chưa ghi nhận", 1, medications.unrecordedCount(shiftId));
    }

    @Test
    public void danhSachThuocCuaCaChiLayThuocDangDung() {
        long med1 = newMedication("Amlodipine", "5mg", "Mỗi sáng");
        newMedication("Metformin", "500mg", "Sau ăn");
        medications.stop(med1, "Bác sĩ cho ngừng để theo dõi huyết áp thêm.");

        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);
        TestFixture.loginCaregiverAn();

        List<Medication> list = medications.forMyShift(shiftId);
        assertEquals("Chỉ còn một thuốc đang dùng", 1, list.size());
        assertEquals("Metformin", list.get(0).drugName);
    }

    private long newMedication(String name, String dose, String instruction) {
        Medication m = new Medication();
        m.patientId = patientId;
        m.drugName = name;
        m.dose = dose;
        m.route = MedicationRoute.ORAL;
        m.frequency = "Hằng ngày";
        m.instruction = instruction;
        m.startDate = LocalDate.now().minusDays(1);
        return medications.create(m);
    }

    private Medication findMedication(long id) {
        for (Medication m : medications.activeFor(patientId)) {
            if (m.medicationId == id) {
                return m;
            }
        }
        return null;
    }
}
