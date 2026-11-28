package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.service.AdminService;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.DashboardService;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.domain.service.InvoiceService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ServiceTypeService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.domain.service.ShiftMarketService;

import org.junit.BeforeClass;
import org.junit.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

public class TocDoTruyVanTest {

    private static final long TRAN_MOT_MAN = 2000;

    private static final long TRAN_MAN_NANG = 4000;

    @BeforeClass
    public static void chuanBi() {
        assumeTrue(TestDb.isAvailable());
        TestDb.init();

        TestFixture.loginCoordinator();
        new DashboardService().summary();
    }

    private void do_(String man, long tran, Runnable viec) {
        long t0 = System.nanoTime();
        viec.run();
        long ms = (System.nanoTime() - t0) / 1000000;
        assertTrue(man + " mất " + ms + " ms, vượt mức trần " + tran + " ms",
                ms <= tran);
    }

    @Test
    public void quanTriVien_cacManChinhTraVeKipThoi() {
        TestFixture.loginAs("admin");
        AdminService admin = new AdminService();
        CaregiverService cg = new CaregiverService();
        ServiceTypeService st = new ServiceTypeService();

        do_("Màn tài khoản", TRAN_MOT_MAN, () -> admin.listUsers(null, null));
        do_("Màn nhân sự", TRAN_MOT_MAN, () -> cg.search(null, null));
        do_("Màn loại dịch vụ", TRAN_MOT_MAN, () -> st.list(false));
        do_("Màn nhật ký thao tác", TRAN_MOT_MAN, () -> admin.auditLog(null, null, 200));
    }

    @Test
    public void dieuPhoiVien_cacManChinhTraVeKipThoi() {
        TestFixture.loginCoordinator();
        DashboardService dash = new DashboardService();
        PatientService pt = new PatientService();
        SchedulingService sch = new SchedulingService();
        IncidentService inc = new IncidentService();
        InvoiceService inv = new InvoiceService();
        RequestService req = new RequestService();

        do_("Bảng điều khiển — số liệu", TRAN_MOT_MAN, dash::summary);
        do_("Bảng điều khiển — lịch hôm nay", TRAN_MOT_MAN, dash::todaySchedule);
        do_("Màn người bệnh", TRAN_MOT_MAN, () -> pt.search(null, null));
        do_("Màn lịch chăm sóc", TRAN_MOT_MAN,
                () -> sch.scheduleForDay(LocalDate.now(), false));
        do_("Màn sự cố", TRAN_MOT_MAN, () -> inc.list(null, null, 100));
        do_("Màn yêu cầu dịch vụ", TRAN_MOT_MAN,
                () -> req.list(RequestStatus.PENDING, 200));
        do_("Màn hoá đơn", TRAN_MOT_MAN, () -> inv.list(null, 200));
    }

    @Test
    public void dieuPhoiVien_manPhanCongKhongHoiTungNguoiMot() {
        TestFixture.loginCoordinator();
        SchedulingService sch = new SchedulingService();
        List<Shift> ds = sch.scheduleForDay(LocalDate.now(), false);
        assumeTrue("Hôm nay không có ca nào để xét", !ds.isEmpty());
        long shiftId = ds.get(0).shiftId;
        do_("Màn phân công", TRAN_MAN_NANG, () -> sch.candidatesFor(shiftId));
    }

    @Test
    public void dieuDuongVien_cacManChinhTraVeKipThoi() {
        TestFixture.loginCaregiverAn();
        ShiftExecutionService ex = new ShiftExecutionService();
        ShiftMarketService cho = new ShiftMarketService();

        do_("Trang chủ — ca hôm nay", TRAN_MOT_MAN, ex::myShiftsToday);
        do_("Trang chủ — ca chờ xác nhận", TRAN_MOT_MAN,
                () -> ex.myShiftsByStatus(
                        Collections.singletonList(ShiftStatus.ASSIGNED), 1));
        do_("Màn ca của tôi", TRAN_MOT_MAN,
                () -> ex.myShiftsByStatus(java.util.Arrays.asList(
                        ShiftStatus.ASSIGNED, ShiftStatus.ACCEPTED,
                        ShiftStatus.IN_PROGRESS), 100));
        do_("Màn chợ ca trống", TRAN_MAN_NANG, () -> cho.openShiftsForMe(50));
        do_("Màn đơn của tôi", TRAN_MOT_MAN, () -> cho.myClaims(50));
    }

    @Test
    public void nguoiNha_cacManChinhTraVeKipThoi() {
        TestFixture.ensureFamilyLink(TestFixture.ensurePatient());
        TestFixture.loginAs("nn_hoa");
        FamilyService fam = new FamilyService();

        do_("Trang chủ — người thân", TRAN_MOT_MAN, fam::myPatients);
        List<Patient> ds = fam.myPatients();
        assumeTrue("Tài khoản người nhà chưa liên kết người bệnh nào", !ds.isEmpty());
        long pid = ds.get(0).patientId;
        do_("Trang chủ — ca đang diễn ra", TRAN_MOT_MAN, () -> fam.liveStatus(pid));
        do_("Màn lịch chăm sóc", TRAN_MOT_MAN, () -> fam.recentShifts(pid, 50));
        do_("Màn sự cố liên quan", TRAN_MOT_MAN, () -> fam.incidents(pid, 50));
    }
}
