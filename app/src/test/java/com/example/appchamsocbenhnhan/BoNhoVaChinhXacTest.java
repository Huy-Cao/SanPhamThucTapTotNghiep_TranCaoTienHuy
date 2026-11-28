package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.data.model.Incident;
import com.example.appchamsocbenhnhan.data.model.Invoice;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.domain.service.DashboardService;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.domain.service.InvoiceService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;

import org.junit.BeforeClass;
import org.junit.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

public class BoNhoVaChinhXacTest {

    @BeforeClass
    public static void chuanBi() {
        assumeTrue(TestDb.isAvailable());
        TestDb.init();
    }

    @Test
    public void moiManDanhSachDeuCoTranSoDong() {
        final int TRAN = 300;

        TestFixture.loginAs("admin");
        kiem("Màn tài khoản", new AdminService().listUsers(null, null).size(), TRAN);
        kiem("Màn nhật ký", new AdminService().auditLog(null, null, 200).size(), TRAN);

        TestFixture.loginCoordinator();
        kiem("Bảng điều khiển — lịch hôm nay",
                new DashboardService().todaySchedule().size(),
                DashboardService.XEM_TRUOC_HOM_NAY);
        kiem("Màn lịch chăm sóc",
                new SchedulingService().scheduleForDay(LocalDate.now(), false).size(),
                SchedulingService.MAX_CA_MOT_NGAY);
        kiem("Màn người bệnh", new PatientService().search(null, null).size(), TRAN);
        kiem("Màn sự cố", new IncidentService().list(null, null, 100).size(), 100);
        kiem("Màn hoá đơn", new InvoiceService().list(null, 200).size(), TRAN);
        kiem("Màn yêu cầu dịch vụ",
                new RequestService().list(RequestStatus.PENDING, 200).size(), TRAN);

        TestFixture.loginCaregiverAn();
        kiem("Màn ca của tôi", new ShiftExecutionService().myShiftsByStatus(
                java.util.Arrays.asList(ShiftStatus.ASSIGNED, ShiftStatus.ACCEPTED,
                        ShiftStatus.IN_PROGRESS), 100).size(), 100);
    }

    private void kiem(String man, int soDong, int tran) {
        assertTrue(man + " trả về " + soDong + " dòng, vượt trần " + tran,
                soDong <= tran);
    }

    @Test
    public void bangDieuKhienChiTaiTruocKhongTaiCaNgay() {
        TestFixture.loginCoordinator();
        int xemTruoc = new DashboardService().todaySchedule().size();
        assertTrue("Bảng điều khiển tải " + xemTruoc + " ca, quá mức xem trước",
                xemTruoc <= DashboardService.XEM_TRUOC_HOM_NAY);
    }

    @Test
    public void locNguoiBenhTraVeDungTrangThaiDaHoi() {
        TestFixture.loginCoordinator();
        PatientService pt = new PatientService();
        for (EntityStatus tt : new EntityStatus[]{EntityStatus.ACTIVE, EntityStatus.INACTIVE}) {
            for (Patient p : pt.search(null, tt)) {
                assertEquals("Lọc " + tt + " mà trả về " + p.status, tt, p.status);
            }
        }
    }

    @Test
    public void locSuCoTraVeDungMucDoDaHoi() {
        TestFixture.loginCoordinator();
        for (Incident i : new IncidentService().list(null, Severity.CRITICAL, 100)) {
            assertEquals("Lọc mức nghiêm trọng mà trả về " + i.severity,
                    Severity.CRITICAL, i.severity);
        }
    }

    @Test
    public void theLocTatCaKhongBaoGioItHonTheLocDangMo() {
        TestFixture.loginCoordinator();
        IncidentService inc = new IncidentService();
        int dangMo = inc.list(null, null, 300).size();
        int tatCa = inc.list(null, null, 300, false).size();
        assertTrue("Tất cả (" + tatCa + ") không thể ít hơn đang mở (" + dangMo + ")",
                tatCa >= dangMo);
    }

    @Test
    public void locCaDangThucHienTraVeDungTrangThai() {
        TestFixture.loginCoordinator();
        for (Shift s : new SchedulingService()
                .scheduleForDay(LocalDate.now(), false, true)) {
            assertEquals("Lọc đang thực hiện mà trả về " + s.status,
                    ShiftStatus.IN_PROGRESS, s.status);
        }
    }

    @Test
    public void locCaChuaPhanCongTraVeDungCaChuaCoNguoi() {
        TestFixture.loginCoordinator();
        for (Shift s : new SchedulingService()
                .scheduleForDay(LocalDate.now(), true)) {
            assertTrue("Ca " + s.shiftId + " đã có người mà vẫn lọt vào danh sách "
                    + "chưa phân công", s.caregiverId == null);
        }
    }

    @Test
    public void locYeuCauDichVuTraVeDungTrangThai() {
        TestFixture.loginCoordinator();
        RequestService req = new RequestService();
        for (RequestStatus tt : new RequestStatus[]{RequestStatus.PENDING,
                                                    RequestStatus.APPROVED}) {
            for (ServiceRequest r : req.list(tt, 200)) {
                assertEquals("Lọc " + tt + " mà trả về " + r.status, tt, r.status);
            }
        }
    }

    @Test
    public void caCuaNguoiChamSocDungLaCaCuaChinhHo() {
        TestFixture.loginCaregiverAn();
        long cgAn = TestFixture.caregiverIdOf("cg_an");
        for (Shift s : new ShiftExecutionService().myShiftsByStatus(
                Collections.singletonList(ShiftStatus.ACCEPTED), 100)) {
            assertEquals("Lọt ca của người khác vào danh sách của mình",
                    Long.valueOf(cgAn), s.caregiverId);
        }
    }

    @Test
    public void nguoiNhaChiThayNguoiThanCuaMinh() {
        long nguoiThan = TestFixture.ensurePatient();
        TestFixture.ensureFamilyLink(nguoiThan);
        TestFixture.loginAs("nn_hoa");
        List<Patient> ds = new FamilyService().myPatients();
        assertTrue("Phải thấy người thân đã liên kết", !ds.isEmpty());
        for (Patient p : ds) {
            assertTrue("Người bệnh " + p.patientId + " không liên kết mà vẫn hiện",
                    coLienKet(p.patientId));
        }
    }

    private boolean coLienKet(long patientId) {
        return com.example.appchamsocbenhnhan.core.db.Tx.read(c ->
                com.example.appchamsocbenhnhan.core.db.Sql.exists(c,
                        "SELECT 1 FROM patient_contacts pc JOIN users u "
                      + "  ON u.user_id = pc.user_id "
                      + "WHERE pc.patient_id = ? AND u.username = 'nn_hoa' "
                      + "  AND pc.can_view_care = 1", patientId));
    }

    @Test
    public void soLieuBangDieuKhienKhopVoiDanhSachNoDanToi() {
        TestFixture.loginCoordinator();
        DashboardService dash = new DashboardService();
        IncidentService inc = new IncidentService();

        int theoBangDieuKhien = dash.summary().openIncidents;
        int theoDanhSach = inc.list(null, null, 1000).size();
        assertEquals("Số sự cố đang mở trên bảng điều khiển phải khớp danh sách",
                theoBangDieuKhien, theoDanhSach);
    }

    @Test
    public void locHoaDonTraVeDungTrangThai() {
        TestFixture.loginCoordinator();
        InvoiceService inv = new InvoiceService();
        for (com.example.appchamsocbenhnhan.domain.model.InvoiceStatus tt
                : com.example.appchamsocbenhnhan.domain.model.InvoiceStatus.values()) {
            for (Invoice v : inv.list(tt, 200)) {
                assertEquals("Lọc " + tt + " mà trả về " + v.status, tt, v.status);
            }
        }
    }
}
