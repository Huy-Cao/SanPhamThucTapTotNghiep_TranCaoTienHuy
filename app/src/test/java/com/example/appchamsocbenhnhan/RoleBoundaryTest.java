package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.domain.service.MedicationService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.time.LocalDateTime;

public class RoleBoundaryTest {

    private final MedicationService medications = new MedicationService();
    private final IncidentService incidents = new IncidentService();
    private final PatientService patients = new PatientService();
    private final SchedulingService scheduling = new SchedulingService();
    private final ShiftExecutionService execution = new ShiftExecutionService();

    private static long caCuaAn;

    private static long benhNhanCuaAn;

    private static long suCoCuaAn;

    @BeforeClass
    public static void chuanBi() {
        assumeTrue(TestDb.isAvailable());
        TestDb.init();
    }

    @Before
    public void dungDuLieu() {
        requireDb();
        if (caCuaAn != 0) {
            return;
        }
        TestFixture.loginCoordinator();
        benhNhanCuaAn = TestFixture.ensurePatient();
        long an = TestFixture.caregiverIdOf("cg_an");
        caCuaAn = TestFixture.shiftAtOffset(an, 90, 2);
        new SchedulingService().assign(caCuaAn, an);

        TestFixture.loginCaregiverAn();
        suCoCuaAn = incidents.report(benhNhanCuaAn, caCuaAn,
                com.example.appchamsocbenhnhan.domain.model.IncidentType.FALL,
                com.example.appchamsocbenhnhan.domain.model.Severity.LOW,
                LocalDateTime.now().minusMinutes(5),
                "Dựng dữ liệu cho kiểm thử ranh giới vai trò");
    }

    private void requireDb() {
        assumeTrue(TestDb.isAvailable());
    }

    @Test
    public void nguoiChamSocKhongDocDuocNhatKyThuocCuaCaNguoiKhac() {
        TestFixture.loginCaregiverBinh();
        try {
            medications.recordsOfShift(caCuaAn);
            fail("BÌNH không phụ trách ca này nên phải BỊ CHẶN đọc nhật ký thuốc");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiChamSocKhongDemDuocThuocChuaGhiCuaCaNguoiKhac() {
        TestFixture.loginCaregiverBinh();
        try {
            medications.unrecordedCount(caCuaAn);
            fail("BÌNH không phụ trách ca này nên phải BỊ CHẶN");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiPhuTrachCaVanDocDuocNhatKyThuocCuaMinh() {
        TestFixture.loginCaregiverAn();
        assertNotNull(medications.recordsOfShift(caCuaAn));
        medications.unrecordedCount(caCuaAn);
    }

    @Test
    public void dieuPhoiVienDocDuocNhatKyThuocCuaMoiCa() {
        TestFixture.loginCoordinator();
        assertNotNull(medications.recordsOfShift(caCuaAn));
    }

    @Test
    public void nguoiChamSocKhongXemDuocChiTietCaKhongPhaiCuaMinh() {
        TestFixture.loginCaregiverBinh();
        try {
            scheduling.shiftDetail(caCuaAn);
            fail("BÌNH không phụ trách ca này nên không được xem chi tiết ca");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiPhuTrachCaVanXemDuocChiTietCaCuaMinh() {
        TestFixture.loginCaregiverAn();
        assertNotNull(scheduling.shiftDetail(caCuaAn));
    }

    @Test
    public void nguoiNhaKhongDocDuocDanhSachLienHeCuaNguoiBenhKhac() {
        long nguoiBenhKhac = TestFixture.ensureSecondPatient();
        TestFixture.loginAs("nn_hoa");
        try {
            patients.contacts(nguoiBenhKhac);
            fail("Người nhà không liên kết với người bệnh này nên phải BỊ CHẶN");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiNhaKhongDocDuocSuCoCuaNguoiBenhKhongLienKet() {
        long nguoiBenhKhac = TestFixture.ensureSecondPatient();
        TestFixture.loginCoordinator();
        long suCoKhac = incidents.report(nguoiBenhKhac, null,
                com.example.appchamsocbenhnhan.domain.model.IncidentType.OTHER,
                com.example.appchamsocbenhnhan.domain.model.Severity.LOW,
                LocalDateTime.now().minusMinutes(3),
                "Sự cố của người bệnh KHÔNG liên kết với người nhà mẫu");

        TestFixture.loginAs("nn_hoa");
        try {
            incidents.byId(suCoKhac);
            fail("Người nhà không liên kết với người bệnh này nên phải BỊ CHẶN");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiNhaDaLienKetVanDocDuocSuCoCuaNguoiThan() {
        TestFixture.ensureFamilyLink(benhNhanCuaAn);
        TestFixture.loginAs("nn_hoa");
        assertNotNull(incidents.byId(suCoCuaAn));
        assertTrue(incidents.timeline(suCoCuaAn) != null);
    }

    @Test
    public void theLocTatCaPhaiThayCaSuCoDaDong() {
        TestFixture.loginCoordinator();
        long daDong = incidents.report(benhNhanCuaAn, null,
                com.example.appchamsocbenhnhan.domain.model.IncidentType.OTHER,
                com.example.appchamsocbenhnhan.domain.model.Severity.LOW,
                LocalDateTime.now().minusMinutes(2), "Sự cố sẽ được kết luận ngay");
        incidents.takeOwnership(daDong);
        incidents.changeStatus(daDong,
                com.example.appchamsocbenhnhan.domain.model.IncidentStatus.RESOLVED,
                "Đã xử lý xong trong lúc kiểm thử.");

        assertFalse("Lọc đang mở thì KHÔNG được lẫn sự cố đã kết luận",
                coSuCoDaDong(incidents.list(null, null, 200)));
        assertTrue("Lọc tất cả thì PHẢI thấy được sự cố đã kết luận",
                coSuCoDaDong(incidents.list(null, null, 200, false)));
    }

    private boolean coSuCoDaDong(
            java.util.List<com.example.appchamsocbenhnhan.data.model.Incident> ds) {
        for (com.example.appchamsocbenhnhan.data.model.Incident i : ds) {
            if (i.status == com.example.appchamsocbenhnhan.domain.model
                    .IncidentStatus.RESOLVED
                    || i.status == com.example.appchamsocbenhnhan.domain.model
                    .IncidentStatus.CLOSED) {
                return true;
            }
        }
        return false;
    }

    private boolean coTrongDanhSach(
            java.util.List<com.example.appchamsocbenhnhan.data.model.Incident> ds, long id) {
        for (com.example.appchamsocbenhnhan.data.model.Incident i : ds) {
            if (i.incidentId == id) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void theLocDangThucHienChiTraVeCaDangThucHien() {
        TestFixture.loginCoordinator();
        java.time.LocalDate homNay = java.time.LocalDate.now();

        java.util.List<com.example.appchamsocbenhnhan.data.model.Shift> tatCa =
                scheduling.scheduleForDay(homNay, false, false);
        java.util.List<com.example.appchamsocbenhnhan.data.model.Shift> dangLam =
                scheduling.scheduleForDay(homNay, false, true);

        assertTrue("Danh sách lọc không thể dài hơn danh sách đầy đủ",
                dangLam.size() <= tatCa.size());
        for (com.example.appchamsocbenhnhan.data.model.Shift s : dangLam) {
            assertEquals("Chỉ được trả về ca đang thực hiện",
                    com.example.appchamsocbenhnhan.domain.model.ShiftStatus.IN_PROGRESS,
                    s.status);
        }
    }

    @Test
    public void bangDieuKhienChiTaiTruocMotSoCaCuaHomNay() {
        TestFixture.loginCoordinator();
        int n = new com.example.appchamsocbenhnhan.domain.service.DashboardService()
                .todaySchedule().size();
        assertTrue("Bảng điều khiển không được tải quá "
                        + com.example.appchamsocbenhnhan.domain.service
                                .DashboardService.XEM_TRUOC_HOM_NAY + " ca, đang tải " + n,
                n <= com.example.appchamsocbenhnhan.domain.service
                        .DashboardService.XEM_TRUOC_HOM_NAY);
    }

    @Test
    public void manLichCoMucTranSoCaMotNgay() {
        TestFixture.loginCoordinator();
        int n = scheduling.scheduleForDay(java.time.LocalDate.now(), false).size();
        assertTrue("Màn lịch không được tải quá "
                        + SchedulingService.MAX_CA_MOT_NGAY + " ca, đang tải " + n,
                n <= SchedulingService.MAX_CA_MOT_NGAY);
    }

    @Test
    public void locTrangThaiPhaiNamTrongCauLenhChuKhongPhaiLocSauKhiCat() {
        TestFixture.loginCoordinator();
        java.time.LocalDate homNay = java.time.LocalDate.now();
        com.example.appchamsocbenhnhan.data.dao.ShiftDao dao =
                new com.example.appchamsocbenhnhan.data.dao.ShiftDao();

        int tongDangChay = com.example.appchamsocbenhnhan.core.db.Tx.read(c ->
                dao.byDay(c, homNay, false,
                        com.example.appchamsocbenhnhan.domain.model.ShiftStatus.IN_PROGRESS,
                        1000).size());
        org.junit.Assume.assumeTrue("Hôm nay không có ca nào đang thực hiện để kiểm",
                tongDangChay > 0);

        java.util.List<com.example.appchamsocbenhnhan.data.model.Shift> motDong =
                com.example.appchamsocbenhnhan.core.db.Tx.read(c ->
                        dao.byDay(c, homNay, false,
                                com.example.appchamsocbenhnhan.domain.model
                                        .ShiftStatus.IN_PROGRESS, 1));

        assertEquals("Xin một dòng kèm điều kiện thì phải nhận đúng một dòng",
                1, motDong.size());
        assertEquals("Và dòng đó phải đúng trạng thái đã xin",
                com.example.appchamsocbenhnhan.domain.model.ShiftStatus.IN_PROGRESS,
                motDong.get(0).status);
    }

    @Test
    public void nguoiChamSocKhongKetThucDuocCaCuaNguoiKhac() {
        TestFixture.loginCaregiverBinh();
        try {
            execution.completeShift(caCuaAn, ConditionCode.STABLE, null, null, null, null,
                    "Thu ket thuc ca cua nguoi khac");
            fail("Phải bị chặn: BÌNH không phụ trách ca này");
        } catch (AppException e) {
            assertTrue(e.code() == ErrorCode.PERMISSION
                    || e.code() == ErrorCode.BUSINESS_RULE);
        }
    }
}
