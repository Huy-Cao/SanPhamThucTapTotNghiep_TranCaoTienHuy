package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.model.Caregiver;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.data.model.ServiceRequest;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.AssignmentStatus;
import com.example.appchamsocbenhnhan.domain.model.CaregiverStatus;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

public class BusinessRuleTest {

    @Test
    public void caDaHoanThanhKhongQuayLaiDuocTrangThaiNao() {

        for (ShiftStatus s : ShiftStatus.values()) {
            assertFalse("COMPLETED không được chuyển sang " + s,
                    ShiftStatus.COMPLETED.canMoveTo(s));
        }
    }

    @Test
    public void caDaHuyCungKhongQuayLaiDuoc() {
        for (ShiftStatus s : ShiftStatus.values()) {
            assertFalse("CANCELLED không được chuyển sang " + s,
                    ShiftStatus.CANCELLED.canMoveTo(s));
        }
    }

    @Test
    public void luongTrangThaiCaBinhThuongPhaiDiDuoc() {
        assertTrue(ShiftStatus.CREATED.canMoveTo(ShiftStatus.ASSIGNED));
        assertTrue(ShiftStatus.ASSIGNED.canMoveTo(ShiftStatus.ACCEPTED));
        assertTrue(ShiftStatus.ACCEPTED.canMoveTo(ShiftStatus.IN_PROGRESS));
        assertTrue(ShiftStatus.IN_PROGRESS.canMoveTo(ShiftStatus.COMPLETED));
    }

    @Test
    public void tuChoiCaThiQuayVeHangChoPhanCong() {
        assertTrue("Từ chối xong ca phải quay về CREATED để phân công lại",
                ShiftStatus.ASSIGNED.canMoveTo(ShiftStatus.CREATED));
    }

    @Test
    public void khongDuocNhaySoTrangThai() {

        assertFalse(ShiftStatus.CREATED.canMoveTo(ShiftStatus.IN_PROGRESS));
        assertFalse(ShiftStatus.CREATED.canMoveTo(ShiftStatus.COMPLETED));
        assertFalse(ShiftStatus.ASSIGNED.canMoveTo(ShiftStatus.IN_PROGRESS));
        assertFalse(ShiftStatus.ASSIGNED.canMoveTo(ShiftStatus.COMPLETED));
        assertFalse(ShiftStatus.ACCEPTED.canMoveTo(ShiftStatus.COMPLETED));
    }

    @Test
    public void huyDuocTuMoiTrangThaiChuaKetThuc() {
        assertTrue(ShiftStatus.CREATED.canMoveTo(ShiftStatus.CANCELLED));
        assertTrue(ShiftStatus.ASSIGNED.canMoveTo(ShiftStatus.CANCELLED));
        assertTrue(ShiftStatus.ACCEPTED.canMoveTo(ShiftStatus.CANCELLED));
        assertTrue(ShiftStatus.IN_PROGRESS.canMoveTo(ShiftStatus.CANCELLED));
    }

    @Test
    public void caDangLamKhongDoiGioDuoc() {
        assertFalse(ShiftStatus.IN_PROGRESS.canReschedule());
        assertFalse(ShiftStatus.COMPLETED.canReschedule());
        assertTrue(ShiftStatus.CREATED.canReschedule());
        assertTrue(ShiftStatus.ACCEPTED.canReschedule());
    }

    @Test
    public void donGiaBiKhoaSauKhiDuyet() {

        assertTrue(RequestStatus.PENDING.canEditPricing());
        assertTrue(RequestStatus.ASSESSING.canEditPricing());
        assertFalse("Đã duyệt thì khoá giá", RequestStatus.APPROVED.canEditPricing());
        assertFalse(RequestStatus.SCHEDULED.canEditPricing());
        assertFalse(RequestStatus.ACTIVE.canEditPricing());
        assertFalse(RequestStatus.COMPLETED.canEditPricing());
    }

    @Test
    public void yeuCauDaTuChoiKhongDuocDuyetLai() {
        assertFalse(RequestStatus.REJECTED.canMoveTo(RequestStatus.APPROVED));
        assertFalse(RequestStatus.REJECTED.canMoveTo(RequestStatus.PENDING));
    }

    @Test
    public void luongDuyetYeuCauDiDungThuTu() {
        assertTrue(RequestStatus.PENDING.canMoveTo(RequestStatus.ASSESSING));
        assertTrue(RequestStatus.ASSESSING.canMoveTo(RequestStatus.APPROVED));
        assertTrue(RequestStatus.APPROVED.canMoveTo(RequestStatus.SCHEDULED));

        assertFalse(RequestStatus.APPROVED.canMoveTo(RequestStatus.ACTIVE));
    }

    @Test
    public void suCoDaDongKhongMoLaiDuoc() {

        for (IncidentStatus s : IncidentStatus.values()) {
            assertFalse("CLOSED không được chuyển sang " + s,
                    IncidentStatus.CLOSED.canMoveTo(s));
        }
    }

    @Test
    public void chuyenSangDaXuLyThiBatBuocCoKetQua() {
        assertTrue(IncidentStatus.RESOLVED.requiresResolution());
        assertTrue(IncidentStatus.CLOSED.requiresResolution());
        assertFalse(IncidentStatus.OPEN.requiresResolution());
        assertFalse(IncidentStatus.INVESTIGATING.requiresResolution());
    }

    @Test
    public void mucNangTroLenPhaiBaoNgay() {
        assertTrue(Severity.HIGH.isUrgent());
        assertTrue(Severity.CRITICAL.isUrgent());
        assertFalse(Severity.LOW.isUrgent());
        assertFalse(Severity.MEDIUM.isUrgent());
    }

    @Test
    public void tinhTrangXauDiPhaiBaoDieuPhoiVien() {
        assertTrue(ConditionCode.WORSE.needsAttention());
        assertTrue(ConditionCode.CRITICAL.needsAttention());
        assertFalse(ConditionCode.STABLE.needsAttention());
        assertFalse(ConditionCode.IMPROVED.needsAttention());
    }

    @Test
    public void nguoiNghiPhepKhongDuocPhanCong() {
        assertTrue(CaregiverStatus.AVAILABLE.canBeAssigned());
        assertTrue("Đang bận vẫn nhận thêm ca khác giờ được",
                CaregiverStatus.BUSY.canBeAssigned());
        assertFalse(CaregiverStatus.ON_LEAVE.canBeAssigned());
        assertFalse(CaregiverStatus.INACTIVE.canBeAssigned());
    }

    @Test
    public void chiLuotPhanCongConHieuLucMoiChiemCho() {
        assertTrue(AssignmentStatus.PENDING.isLive());
        assertTrue(AssignmentStatus.ACCEPTED.isLive());
        assertFalse("Đã từ chối thì không chiếm chỗ nữa",
                AssignmentStatus.REJECTED.isLive());
        assertFalse(AssignmentStatus.REPLACED.isLive());
        assertFalse(AssignmentStatus.CANCELLED.isLive());
    }

    @Test
    public void ungVienThieuKyNangThiKhongPhanCongDuoc() {
        CaregiverCandidate k = candidate();
        k.hasAllSkills = false;
        k.missingSkills.add("Chăm sóc sau phẫu thuật");
        assertFalse(k.isAssignable());
    }

    @Test
    public void ungVienTrungGioThiKhongPhanCongDuoc() {
        CaregiverCandidate k = candidate();
        k.hasConflict = true;
        assertFalse(k.isAssignable());
    }

    @Test
    public void ungVienDuDieuKienThiPhanCongDuoc() {
        assertTrue(candidate().isAssignable());
    }

    @Test
    public void chungChiHetHanChiCanhBaoChuKhongChan() {

        CaregiverCandidate k = candidate();
        k.certificateValid = false;
        assertTrue("Vẫn phân công được", k.isAssignable());
        assertTrue("Nhưng phải có cảnh báo", k.hasWarning());
    }

    @Test
    public void lamQuaNhieuGioTrongNgayThiCanhBao() {
        CaregiverCandidate k = candidate();
        k.hoursThatDay = 10;
        assertTrue(k.isAssignable());
        assertTrue(k.hasWarning());
    }

    @Test
    public void nghiQuaNganGiuaHaiCaThiCanhBao() {
        CaregiverCandidate k = candidate();
        k.restTooShort = true;
        assertTrue(k.hasWarning());
    }

    private CaregiverCandidate candidate() {
        CaregiverCandidate k = new CaregiverCandidate();
        Caregiver g = new Caregiver();
        g.caregiverId = 1;
        g.status = CaregiverStatus.AVAILABLE;
        g.hourlyRate = new BigDecimal("100000");
        k.caregiver = g;
        k.hasAllSkills = true;
        k.missingSkills = new ArrayList<>();
        k.hasConflict = false;
        k.statusOk = true;
        k.certificateValid = true;
        k.hoursThatDay = 4;
        k.restTooShort = false;
        return k;
    }

    @Test
    public void soDienThoaiSaiDinhDangThiBiTuChoi() {
        String[] xau = {"123", "abcdefghij", "0912345", "091234567890", "1912345678"};
        for (String s : xau) {
            try {
                Validate.phone(s, "số điện thoại");
                fail("Phải từ chối số điện thoại: " + s);
            } catch (AppException e) {
                assertEquals(ErrorCode.VALIDATION, e.code());
            }
        }
    }

    @Test
    public void soDienThoaiDungDinhDangThiChapNhan() {
        Validate.phone("0912345678", "số điện thoại");
        Validate.phone("+84912345678", "số điện thoại");
        Validate.phone("091 234 5678", "số điện thoại");
        Validate.phone("091-234-5678", "số điện thoại");
        Validate.phone(null, "số điện thoại");
    }

    @Test
    public void ngaySinhOTuongLaiThiBiTuChoi() {
        try {
            Validate.birthDate(LocalDate.now().plusDays(1));
            fail("Ngày sinh không thể ở tương lai");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void ngaySinhQuaXaThiBiTuChoi() {

        try {
            Validate.birthDate(LocalDate.of(1090, 1, 1));
            fail("Phải chặn ngày sinh quá xa");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void matKhauYeuThiBiTuChoi() {
        String[] xau = {null, "", "1234", "abc", "1234567", "abcdefgh", "12345678"};
        for (String s : xau) {
            try {
                Validate.password(s);
                fail("Phải từ chối mật khẩu yếu: " + s);
            } catch (AppException e) {
                assertEquals(ErrorCode.VALIDATION, e.code());
            }
        }
        Validate.password("MatKhau123");
    }

    @Test
    public void khoangTrangThuaBiCatBo() {
        assertEquals("Nguyễn Văn Tâm", Validate.clean("  Nguyễn   Văn  Tâm  "));

        assertEquals("cg_an", Validate.clean("cg_an "));
    }

    @Test
    public void chuoiRongCoiNhuKhongNhap() {
        try {
            Validate.required("   ", "họ tên");
            fail("Chuỗi toàn khoảng trắng phải bị coi là chưa nhập");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void ngayKetThucTruocNgayBatDauThiBiTuChoi() {
        try {
            Validate.dateRange(LocalDate.of(2026, 9, 30), LocalDate.of(2026, 9, 1));
            fail("Phải chặn khoảng ngày ngược");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void gioKetThucTruocGioBatDauThiBiTuChoi() {
        try {
            Validate.period(LocalDateTime.of(2026, 9, 1, 12, 0),
                            LocalDateTime.of(2026, 9, 1, 8, 0));
            fail("Phải chặn khoảng giờ ngược");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void uocTinhChiPhiTinhDungTheoDonGiaDaChot() {
        ServiceRequest r = new ServiceRequest();
        r.startDate = LocalDate.of(2026, 9, 1);
        r.endDate = LocalDate.of(2026, 9, 30);
        r.hoursPerDay = new BigDecimal("4");
        r.agreedHourlyRate = new BigDecimal("100000");

        assertEquals(30, r.totalDays());
        assertEquals(0, new BigDecimal("12000000").compareTo(r.estimatedCost()));
    }

    @Test
    public void soGioCaTinhTheoLichVaTheoThucTeLaHaiThuKhacNhau() {
        Shift s = new Shift();
        s.startAt = LocalDateTime.of(2026, 9, 1, 8, 0);
        s.endAt = LocalDateTime.of(2026, 9, 1, 12, 0);
        assertEquals(4.0, s.scheduledHours(), 0.001);

        assertEquals(0.0, s.actualHours(), 0.001);

        s.checkInAt = LocalDateTime.of(2026, 9, 1, 8, 15);
        s.checkOutAt = LocalDateTime.of(2026, 9, 1, 12, 30);
        assertEquals(4.25, s.actualHours(), 0.001);
    }

    @Test
    public void chungChiSapHetHanDuocNhanDienDung() {
        Certificate t = new Certificate();
        t.issueDate = LocalDate.now().minusYears(2);

        t.expiryDate = LocalDate.now().plusDays(10);
        assertTrue(t.isExpiringSoon());
        assertFalse(t.isExpired());

        t.expiryDate = LocalDate.now().minusDays(1);
        assertTrue(t.isExpired());
        assertFalse("Đã hết hạn thì không còn là sắp hết hạn", t.isExpiringSoon());

        t.expiryDate = LocalDate.now().plusYears(1);
        assertFalse(t.isExpiringSoon());

        t.expiryDate = null;
        assertFalse(t.isExpired());
        assertFalse(t.isExpiringSoon());
    }

    @Test
    public void tuoiTinhDungVaXuLyDuocTruongHopThieuNgaySinh() {
        com.example.appchamsocbenhnhan.data.model.Patient p =
                new com.example.appchamsocbenhnhan.data.model.Patient();
        p.dateOfBirth = LocalDate.now().minusYears(81).minusDays(1);
        assertEquals(81, p.age());

        p.dateOfBirth = null;
        assertEquals("Thiếu ngày sinh thì trả về -1 chứ không được ném lỗi", -1, p.age());
    }

    @Test
    public void docMaTrangThaiChiuDuocDuLieuBanVaThieu() {
        assertEquals(ShiftStatus.COMPLETED, ShiftStatus.from("COMPLETED"));
        assertEquals(ShiftStatus.COMPLETED, ShiftStatus.from("completed"));
        assertEquals(ShiftStatus.COMPLETED, ShiftStatus.from("  Completed  "));
        assertEquals(null, ShiftStatus.from(null));
        assertEquals(null, ShiftStatus.from("KHONG_TON_TAI"));
    }

    @Test
    public void moiTrangThaiDeuCoNhanTiengViet() {
        for (ShiftStatus s : ShiftStatus.values()) {
            assertTrue(s.name() + " thiếu nhãn", s.label() != null && !s.label().isEmpty());
        }
        for (Severity s : Severity.values()) {
            assertTrue(s.label() != null && !s.label().isEmpty());
        }
        for (IncidentStatus s : IncidentStatus.values()) {
            assertTrue(s.label() != null && !s.label().isEmpty());
        }
    }
}
