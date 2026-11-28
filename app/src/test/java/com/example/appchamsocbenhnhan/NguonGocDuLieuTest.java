package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;

import org.junit.BeforeClass;
import org.junit.Test;

public class NguonGocDuLieuTest {

    @BeforeClass
    public static void chuanBi() {
        assumeTrue(TestDb.isAvailable());
        TestDb.init();
    }

    private void khongDongNao(String dieuCanDung, String sql) {
        long sai = Tx.read(c -> Sql.queryLong(c, sql));
        assertEquals(dieuCanDung + " — có " + sai + " dòng không truy được nguồn gốc",
                0, sai);
    }

    @Test
    public void moiCaDeuThuocKeHoachCuaDungNguoiBenh() {
        khongDongNao("Ca phải thuộc kế hoạch của chính người bệnh đó",
                "SELECT COUNT(*) FROM shifts s "
              + "JOIN care_plans p ON p.care_plan_id = s.care_plan_id "
              + "WHERE p.patient_id <> s.patient_id");
    }

    @Test
    public void moiKeHoachDeuSinhTuYeuCauDaDuyet() {
        khongDongNao("Kế hoạch phải thuộc yêu cầu của chính người bệnh đó",
                "SELECT COUNT(*) FROM care_plans p "
              + "JOIN service_requests r ON r.request_id = p.request_id "
              + "WHERE r.patient_id <> p.patient_id");
    }

    @Test
    public void moiLuotPhanCongDeuKhopKhungGioCuaCa() {
        khongDongNao("Lượt phân công phải trùng khung giờ với ca",
                "SELECT COUNT(*) FROM shift_assignments a "
              + "JOIN shifts s ON s.shift_id = a.shift_id "
              + "WHERE a.start_datetime <> s.start_datetime "
              + "   OR a.end_datetime <> s.end_datetime");
    }

    @Test
    public void moiLuotChamCongDeuGanDungLuotPhanCongCuaCa() {
        khongDongNao("Chấm công phải thuộc lượt phân công của chính ca đó",
                "SELECT COUNT(*) FROM shift_executions e "
              + "JOIN shift_assignments a ON a.assignment_id = e.assignment_id "
              + "WHERE a.shift_id <> e.shift_id");
    }

    @Test
    public void banGhiChamSocKhongDuocMangTenNguoiKhac() {
        khongDongNao("Bản ghi chăm sóc không được mang tên người không phụ trách ca",
                "SELECT COUNT(*) FROM care_records r "
              + "WHERE EXISTS (SELECT 1 FROM shift_assignments a "
              + "               WHERE a.shift_id = r.shift_id) "
              + "  AND NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "                   WHERE a.shift_id = r.shift_id "
              + "                     AND a.caregiver_id = r.caregiver_id)");
    }

    @Test
    public void moiBanGhiChamSocDeuDungNguoiBenhCuaCa() {
        khongDongNao("Bản ghi chăm sóc phải đúng người bệnh của ca",
                "SELECT COUNT(*) FROM care_records r "
              + "JOIN shifts s ON s.shift_id = r.shift_id "
              + "WHERE s.patient_id <> r.patient_id");
    }

    @Test
    public void moiCongViecTrongCaDeuLayTuKeHoachCuaCa() {
        khongDongNao("Công việc trong ca phải thuộc kế hoạch của ca đó",
                "SELECT COUNT(*) FROM shift_task_records r "
              + "JOIN shifts s ON s.shift_id = r.shift_id "
              + "JOIN care_plan_tasks t ON t.plan_task_id = r.plan_task_id "
              + "WHERE t.care_plan_id <> s.care_plan_id");
    }

    @Test
    public void moiDongBangCongDeuUngVoiCaNguoiDoDaDi() {

        khongDongNao("Dòng bảng công phải ứng với ca của chính người đó",
                "SELECT COUNT(*) FROM timesheet_lines l "
              + "JOIN timesheets t ON t.timesheet_id = l.timesheet_id "
              + "WHERE NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "                   WHERE a.shift_id = l.shift_id "
              + "                     AND a.caregiver_id = t.caregiver_id)");
    }

    @Test
    public void moiDongBangCongDeuNamTrongKyCongCuaNo() {
        khongDongNao("Ngày công phải nằm trong kỳ của bảng công",
                "SELECT COUNT(*) FROM timesheet_lines l "
              + "JOIN timesheets t ON t.timesheet_id = l.timesheet_id "
              + "WHERE l.work_date < t.period_start OR l.work_date > t.period_end");
    }

    @Test
    public void donGiaTrenBangCongLaDonGiaDaChotLucPhanCong() {
        khongDongNao("Đơn giá phải khớp đơn giá chốt lúc phân công",
                "SELECT COUNT(*) FROM timesheet_lines l "
              + "JOIN timesheets t ON t.timesheet_id = l.timesheet_id "
              + "JOIN shift_assignments a ON a.shift_id = l.shift_id "
              + "   AND a.caregiver_id = t.caregiver_id "
              + "WHERE a.agreed_rate IS NOT NULL AND l.agreed_rate <> a.agreed_rate");
    }

    @Test
    public void moiDongHoaDonDeuUngVoiCaCuaDungNguoiBenh() {
        khongDongNao("Dòng hoá đơn phải là ca của người bệnh trên hoá đơn",
                "SELECT COUNT(*) FROM invoice_lines l "
              + "JOIN invoices v ON v.invoice_id = l.invoice_id "
              + "JOIN shifts s ON s.shift_id = l.shift_id "
              + "WHERE l.shift_id IS NOT NULL AND s.patient_id <> v.patient_id");
    }

    @Test
    public void moiDongHoaDonDeuNamTrongKyCuaHoaDon() {
        khongDongNao("Ca tính tiền phải nằm trong kỳ của hoá đơn",
                "SELECT COUNT(*) FROM invoice_lines l "
              + "JOIN invoices v ON v.invoice_id = l.invoice_id "
              + "JOIN shifts s ON s.shift_id = l.shift_id "
              + "WHERE l.shift_id IS NOT NULL AND l.is_active = 1 "
              + "  AND (CAST(s.start_datetime AS DATE) < v.period_start "
              + "    OR CAST(s.start_datetime AS DATE) > v.period_end)");
    }

    @Test
    public void chiCaDaHoanThanhMoiDuocTinhTien() {
        khongDongNao("Dòng hoá đơn chỉ được lấy ca đã hoàn thành",
                "SELECT COUNT(*) FROM invoice_lines l "
              + "JOIN shifts s ON s.shift_id = l.shift_id "
              + "WHERE l.shift_id IS NOT NULL AND l.is_active = 1 "
              + "  AND s.status <> 'COMPLETED'");
        khongDongNao("Dòng bảng công chỉ được lấy ca đã hoàn thành",
                "SELECT COUNT(*) FROM timesheet_lines l "
              + "JOIN shifts s ON s.shift_id = l.shift_id "
              + "WHERE l.is_active = 1 AND s.status <> 'COMPLETED'");
    }

    @Test
    public void suCoGanVaoCaPhaiLaCaCuaDungNguoiBenh() {
        khongDongNao("Sự cố phải gắn vào ca của chính người bệnh đó",
                "SELECT COUNT(*) FROM incidents i "
              + "JOIN shifts s ON s.shift_id = i.shift_id "
              + "WHERE i.shift_id IS NOT NULL AND s.patient_id <> i.patient_id");
    }

    @Test
    public void nguoiBaoSuCoGanCaPhaiLaNguoiDiCaDo() {
        khongDongNao("Sự cố gắn ca phải do chính người đi ca đó báo",
                "SELECT COUNT(*) FROM incidents i "
              + "JOIN caregivers g ON g.user_id = i.reported_by "
              + "WHERE i.shift_id IS NOT NULL "
              + "  AND NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "                   WHERE a.shift_id = i.shift_id "
              + "                     AND a.caregiver_id = g.caregiver_id)");
    }

    @Test
    public void danhGiaPhaiDoNguoiNhaCoLienKetGui() {
        khongDongNao("Người gửi đánh giá phải là người nhà của người bệnh trong ca",
                "SELECT COUNT(*) FROM shift_feedback f "
              + "JOIN shifts s ON s.shift_id = f.shift_id "
              + "WHERE NOT EXISTS (SELECT 1 FROM patient_contacts pc "
              + "                   WHERE pc.patient_id = s.patient_id "
              + "                     AND pc.user_id = f.rated_by)");
    }

    @Test
    public void chiDanhGiaDuocCaDaHoanThanh() {
        khongDongNao("Đánh giá chỉ gắn vào ca đã hoàn thành",
                "SELECT COUNT(*) FROM shift_feedback f "
              + "JOIN shifts s ON s.shift_id = f.shift_id "
              + "WHERE s.status <> 'COMPLETED'");
    }

    @Test
    public void hoSoNgheNghiepPhaiGanTaiKhoanDungVaiTro() {
        khongDongNao("Hồ sơ điều dưỡng viên phải thuộc tài khoản có vai trò đó",
                "SELECT COUNT(*) FROM caregivers g "
              + "WHERE NOT EXISTS (SELECT 1 FROM user_roles ur "
              + "                    JOIN roles r ON r.role_id = ur.role_id "
              + "                   WHERE ur.user_id = g.user_id "
              + "                     AND r.role_code = 'CAREGIVER')");
    }

    @Test
    public void duyetDonXinNhanCaThiPhaiSinhRaLuotPhanCong() {
        khongDongNao("Đơn đã duyệt phải có lượt phân công tương ứng",
                "SELECT COUNT(*) FROM shift_claims k "
              + "WHERE k.status = 'APPROVED' "
              + "  AND NOT EXISTS (SELECT 1 FROM shift_assignments a "
              + "                   WHERE a.shift_id = k.shift_id "
              + "                     AND a.caregiver_id = k.caregiver_id)");
    }

    @Test
    public void moiNguoiBenhChiCoMotNguoiLienHeChinh() {
        khongDongNao("Không người bệnh nào được có hai người liên hệ chính",
                "SELECT COUNT(*) FROM (SELECT patient_id FROM patient_contacts "
              + "  WHERE is_primary = 1 GROUP BY patient_id HAVING COUNT(*) > 1) t");
    }
}
