package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.util.Geo;
import com.example.appchamsocbenhnhan.data.dao.ShiftDao;
import com.example.appchamsocbenhnhan.data.model.GeoPoint;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.TaskRecord;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.LocationStatus;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.domain.service.VisitVerification;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

public class VisitLocationTest {

    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftExecutionService execution = new ShiftExecutionService();
    private final PatientService patients = new PatientService();
    private final ShiftDao shiftDao = new ShiftDao();

    private static final double HOME_LAT = 21.028511;
    private static final double HOME_LNG = 105.804817;

    private static final double NEAR_LAT = HOME_LAT + 0.001;

    private static final double FAR_LAT = HOME_LAT + 0.005;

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
    public void cungMotDiemThiKhoangCachBangKhong() {
        assertEquals(0, Geo.distanceMeters(HOME_LAT, HOME_LNG, HOME_LAT, HOME_LNG));
    }

    @Test
    public void motDoViTuyenTuongUngKhoangMotTramMuoiMotKilomet() {

        int d = Geo.distanceMeters(21.0, 105.8, 22.0, 105.8);
        assertTrue("Một độ vĩ tuyến phải ra khoảng 111.195 mét, đang ra " + d,
                Math.abs(d - 111195) < 1200);
    }

    @Test
    public void toaDoKhongKhongBiCoiLaKhongHopLe() {

        assertTrue("Toạ độ thật phải hợp lệ", Geo.isValid(HOME_LAT, HOME_LNG));
        assertTrue("(0,0) phải bị coi là không hợp lệ", !Geo.isValid(0.0, 0.0));
        assertTrue("Thiếu một nửa toạ độ là không hợp lệ", !Geo.isValid(HOME_LAT, null));
        assertTrue("Vĩ độ ngoài khoảng là không hợp lệ", !Geo.isValid(95.0, 10.0));
    }

    @Test
    public void dungTrongBanKinhThiDuocXacThuc() {
        VisitVerification.Result r = VisitVerification.verify(HOME_LAT, HOME_LNG,
                new GeoPoint(NEAR_LAT, HOME_LNG, 10));
        assertEquals(LocationStatus.VERIFIED, r.status);
        assertNotNull(r.distanceM);
        assertTrue("Khoảng cách phải khoảng 111 mét, đang là " + r.distanceM,
                r.distanceM > 90 && r.distanceM < 130);
        assertTrue("Đã xác thực thì không cần ai xem lại", !r.needsReview());
    }

    @Test
    public void dungNgoaiBanKinhThiBaoNgoaiPhamViKemKhoangCach() {
        VisitVerification.Result r = VisitVerification.verify(HOME_LAT, HOME_LNG,
                new GeoPoint(FAR_LAT, HOME_LNG, 10));
        assertEquals(LocationStatus.OUT_OF_RANGE, r.status);
        assertTrue("Phải kèm khoảng cách cụ thể, đang là " + r.distanceM,
                r.distanceM != null && r.distanceM > 400);
        assertTrue("Ngoài phạm vi thì phải có người xem", r.needsReview());
        assertTrue("Mô tả phải kèm con số: " + VisitVerification.describe(r),
                VisitVerification.describe(r).contains("mét"));
    }

    @Test
    public void khongLayDuocViTriThiBaoDungNguyenNhan() {
        assertEquals(LocationStatus.NO_LOCATION,
                VisitVerification.verify(HOME_LAT, HOME_LNG, null).status);
        assertEquals(LocationStatus.NO_LOCATION,
                VisitVerification.verify(HOME_LAT, HOME_LNG, new GeoPoint(null, null, null)).status);
    }

    @Test
    public void hoSoChuaCoToaDoThiKhongPhaiLoiCuaNguoiChamSoc() {

        VisitVerification.Result r = VisitVerification.verify(null, null,
                new GeoPoint(HOME_LAT, HOME_LNG, 10));
        assertEquals(LocationStatus.NO_PATIENT_COORDS, r.status);
        assertNull("Không có gì để so thì không có khoảng cách", r.distanceM);
    }

    @Test
    public void viTriGiaLapBiDanhDauDuDungNgayTaiNha() {

        VisitVerification.Result r = VisitVerification.verify(HOME_LAT, HOME_LNG,
                new GeoPoint(HOME_LAT, HOME_LNG, 5, true));
        assertEquals(LocationStatus.MOCKED, r.status);
        assertTrue("Vị trí giả lập luôn cần người xem", r.needsReview());
    }

    @Test
    public void saiSoQuaLonThiKhongKetLuanLaDaXacThuc() {

        VisitVerification.Result r = VisitVerification.verify(HOME_LAT, HOME_LNG,
                new GeoPoint(NEAR_LAT, HOME_LNG, 500));
        assertEquals(LocationStatus.LOW_ACCURACY, r.status);
        assertNotNull("Vẫn ghi khoảng cách để người xem có số liệu", r.distanceM);
    }

    @Test
    public void saiSoThietBiDuocCongVaoBanKinhChoPhep() {

        GeoPoint chinhXac = new GeoPoint(HOME_LAT + 0.0018, HOME_LNG, 5);
        GeoPoint saiSoLon = new GeoPoint(HOME_LAT + 0.0018, HOME_LNG, 80);

        assertEquals("Sai số nhỏ mà cách 200 mét thì đúng là ngoài phạm vi",
                LocationStatus.OUT_OF_RANGE,
                VisitVerification.verify(HOME_LAT, HOME_LNG, chinhXac).status);
        assertEquals("Cùng khoảng cách nhưng sai số 80 mét thì phải chấp nhận",
                LocationStatus.VERIFIED,
                VisitVerification.verify(HOME_LAT, HOME_LNG, saiSoLon).status);
    }

    @Test
    public void moiTrangThaiTruDaXacThucDeuCanNguoiXem() {
        for (LocationStatus st : LocationStatus.values()) {
            if (st == LocationStatus.VERIFIED) {
                assertTrue("Đã xác thực thì không cần xem", !st.needsReview());
            } else {
                assertTrue(st.name() + " phải cần người xem", st.needsReview());
            }
            assertNotNull("Mọi trạng thái phải có nhãn tiếng Việt", st.label());
        }
    }

    @Test
    public void datVaGoDuocToaDoNhaNguoiBenh() {
        long patientId = TestFixture.ensurePatient();

        patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
        Patient p = Tx.read(c -> new com.example.appchamsocbenhnhan.data.dao.PatientDao()
                .byId(c, patientId));
        assertTrue("Hồ sơ phải có toạ độ dùng được", p.hasCoords());
        assertEquals(HOME_LAT, p.latitude, 0.000001);

        patients.setCoordinates(patientId, null, null);
        Patient sau = Tx.read(c -> new com.example.appchamsocbenhnhan.data.dao.PatientDao()
                .byId(c, patientId));
        assertTrue("Gỡ toạ độ là trạng thái hợp lệ", !sau.hasCoords());

        patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
    }

    @Test
    public void toaDoVoLyBiChan() {
        long patientId = TestFixture.ensurePatient();
        try {
            patients.setCoordinates(patientId, 95.0, 105.8);
            fail("Vĩ độ 95 không tồn tại trên Trái Đất");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
        try {
            patients.setCoordinates(patientId, HOME_LAT, null);
            fail("Nửa toạ độ thì vô nghĩa");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void nguoiChamSocKhongDatDuocToaDoNhaNguoiBenh() {
        long patientId = TestFixture.ensurePatient();
        TestFixture.loginCaregiverAn();
        try {
            patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
            fail("Toạ độ là dữ liệu kiểm chứng, người chăm sóc không được tự sửa");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void batDauCaDungViTriThiLuuTrangThaiDaXacThuc() {
        long patientId = TestFixture.ensurePatient();
        patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
        long shiftId = acceptedShiftStartingIn(10, 4);

        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId, new GeoPoint(NEAR_LAT, HOME_LNG, 12), null);

        LocationStatus st = Tx.read(c -> shiftDao.checkInLocationStatus(c, shiftId));
        assertEquals(LocationStatus.VERIFIED, st);
        Integer d = Tx.read(c -> shiftDao.checkInDistance(c, shiftId));
        assertNotNull("Phải lưu cả khoảng cách để đối chiếu về sau", d);
        finishQuietly(shiftId);
    }

    @Test
    public void batDauCaSaiViTriMaKhongNeuLyDoThiBiChan() {
        long patientId = TestFixture.ensurePatient();
        patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
        long shiftId = acceptedShiftStartingIn(10, 4);

        TestFixture.loginCaregiverAn();
        try {
            execution.checkIn(shiftId, new GeoPoint(FAR_LAT, HOME_LNG, 10), "   ");
            fail("Vị trí không khớp thì bắt buộc nêu lý do");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
            assertTrue("Thông báo phải nói rõ cách bao xa: " + e.getMessage(),
                    e.getMessage().contains("mét"));
        } finally {
            TestFixture.loginCoordinator();
        }
    }

    @Test
    public void batDauCaSaiViTriNhungCoLyDoThiVanTiepTucDuoc() {

        long patientId = TestFixture.ensurePatient();
        patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
        long shiftId = acceptedShiftStartingIn(10, 4);

        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId, new GeoPoint(FAR_LAT, HOME_LNG, 10),
                "Nhà người bệnh trong ngõ, điện thoại bắt vị trí ngoài đường lớn");

        TestFixture.loginCoordinator();
        assertEquals("Ca vẫn phải bắt đầu được",
                ShiftStatus.IN_PROGRESS, scheduling.shiftDetail(shiftId).status);
        assertEquals(LocationStatus.OUT_OF_RANGE,
                Tx.read(c -> shiftDao.checkInLocationStatus(c, shiftId)));
        finishQuietly(shiftId);
    }

    @Test
    public void khongLayDuocViTriThiVanBatDauCaDuocNeuNeuLyDo() {
        long patientId = TestFixture.ensurePatient();
        patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
        long shiftId = acceptedShiftStartingIn(10, 4);

        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId, new GeoPoint(null, null, null),
                "Điện thoại không bắt được định vị trong nhà");

        TestFixture.loginCoordinator();
        assertEquals(ShiftStatus.IN_PROGRESS, scheduling.shiftDetail(shiftId).status);
        assertEquals(LocationStatus.NO_LOCATION,
                Tx.read(c -> shiftDao.checkInLocationStatus(c, shiftId)));
        finishQuietly(shiftId);
    }

    @Test
    public void khongDungChucNangViTriThiTrangThaiDeTrong() {

        long shiftId = acceptedShiftStartingIn(10, 4);

        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId);

        assertNull("Không truyền vị trí thì trạng thái phải để trống",
                Tx.read(c -> shiftDao.checkInLocationStatus(c, shiftId)));
        finishQuietly(shiftId);
    }

    @Test
    public void ketThucCaCungGhiNhanViTri() {

        long patientId = TestFixture.ensurePatient();
        patients.setCoordinates(patientId, HOME_LAT, HOME_LNG);
        long shiftId = acceptedShiftStartingIn(10, 4);

        TestFixture.loginCaregiverAn();
        execution.checkIn(shiftId, new GeoPoint(NEAR_LAT, HOME_LNG, 12), null);
        for (TaskRecord t : execution.tasksOf(shiftId)) {
            if (t.mandatory && !t.done) {
                execution.setTaskDone(shiftId, t.taskRecordId, true, null);
            }
        }
        execution.completeShift(shiftId, ConditionCode.STABLE, null, null, null, null, null,
                new GeoPoint(NEAR_LAT, HOME_LNG, 12), null);

        TestFixture.loginCoordinator();
        assertEquals(ShiftStatus.COMPLETED, scheduling.shiftDetail(shiftId).status);
    }

    @Test
    public void banKinhChoPhepLaMotConSoNghiepVuCoLyDo() {

        assertTrue("Bán kính phải đủ rộng cho sai số GPS trong đô thị",
                Rules.VISIT_RADIUS_METERS >= 100);
        assertTrue("Nhưng không rộng tới mức mất ý nghĩa",
                Rules.VISIT_RADIUS_METERS <= 500);
        assertTrue("Ngưỡng sai số phải nhỏ hơn bán kính mới có tác dụng lọc",
                Rules.GPS_MAX_ACCURACY_METERS < Rules.VISIT_RADIUS_METERS);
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
