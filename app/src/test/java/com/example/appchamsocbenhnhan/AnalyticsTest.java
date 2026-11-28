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
import com.example.appchamsocbenhnhan.data.model.AssignmentSuggestion;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.data.model.FallRisk;
import com.example.appchamsocbenhnhan.data.model.LiveShiftStatus;
import com.example.appchamsocbenhnhan.data.model.StaffingForecast;
import com.example.appchamsocbenhnhan.data.model.TrendFinding;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.TrendSeverity;
import com.example.appchamsocbenhnhan.domain.service.AssignmentRecommender;
import com.example.appchamsocbenhnhan.domain.service.FallRiskService;
import com.example.appchamsocbenhnhan.domain.service.FamilyService;
import com.example.appchamsocbenhnhan.domain.service.ForecastService;
import com.example.appchamsocbenhnhan.domain.service.VitalTrendService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class AnalyticsTest {

    private final VitalTrendService trends = new VitalTrendService();
    private final FallRiskService fallRisk = new FallRiskService();
    private final AssignmentRecommender recommender = new AssignmentRecommender();
    private final ForecastService forecast = new ForecastService();
    private final FamilyService family = new FamilyService();

    private static long cgAn;
    private static long patientId;
    private static long otherPatientId;

    @BeforeClass
    public static void setUpClass() {
        TestDb.init();
    }

    @Before
    public void setUp() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        TestFixture.loginCoordinator();
        cgAn = TestFixture.caregiverIdOf("cg_an");
        patientId = TestFixture.ensurePatient();
        otherPatientId = TestFixture.ensureSecondPatient();
        TestFixture.ensureCarePlan();
        TestFixture.ensureFamilyLink(patientId);
    }

    @Test
    public void chiSoBinhThuongThiKhongBaoGiDoCa() {

        long p = TestFixture.freshPatientWithVitals(new int[] {120, 122, 118, 121, 119, 120},
                null, null);
        List<TrendFinding> f = trends.findingsFor(p);
        assertTrue("Chỉ số ổn định thì không được báo gì: " + f, f.isEmpty());
    }

    @Test
    public void huyetApTangDanSoVoiNenCuaChinhNguoiBenhThiDuocBao() {

        long p = TestFixture.freshPatientWithVitals(
                new int[] {118, 120, 122, 148, 150, 152}, null, null);

        List<TrendFinding> f = trends.findingsFor(p);
        TrendFinding bp = findByMetric(f, "Huyết áp tâm thu");

        assertNotNull("Phải phát hiện xu hướng tăng", bp);
        assertEquals(TrendSeverity.WATCH, bp.severity);
        assertTrue("Phải nói rõ là tăng: " + bp.message, bp.message.contains("tăng"));
        assertNotNull("Phải kèm bằng chứng", bp.evidence);
        assertTrue("Bằng chứng phải gồm cả mức thường ngày: " + bp.evidence,
                bp.evidence.toString().contains("thường ngày"));
    }

    @Test
    public void chuaDuSoLanDoThiKhongKetLuanXuHuong() {

        long p = TestFixture.freshPatientWithVitals(new int[] {120, 155}, null, null);
        List<TrendFinding> f = trends.findingsFor(p);
        assertNull("Chưa đủ dữ liệu thì không kết luận xu hướng",
                findByMetric(f, "Huyết áp tâm thu"));
    }

    @Test
    public void huyetApRatCaoThiBaoNgayDuChiCoMotLanDo() {

        long p = TestFixture.freshPatientWithVitals(new int[] {195}, null, null);
        List<TrendFinding> f = trends.findingsFor(p);
        TrendFinding bp = findByMetric(f, "Huyết áp tâm thu");

        assertNotNull(bp);
        assertEquals(TrendSeverity.URGENT, bp.severity);
        assertTrue(bp.isUrgent());
    }

    @Test
    public void sotThiDuocBaoOMucCanXemSom() {
        long p = TestFixture.freshPatientWithVitals(null, null, new double[] {38.6});
        TrendFinding t = findByMetric(trends.findingsFor(p), "Nhiệt độ");
        assertNotNull(t);
        assertEquals(TrendSeverity.CONCERN, t.severity);
    }

    @Test
    public void machQuaNhanhThiDuocBao() {
        long p = TestFixture.freshPatientWithVitals(null, new int[] {135}, null);
        TrendFinding t = findByMetric(trends.findingsFor(p), "Mạch");
        assertNotNull(t);
        assertEquals(TrendSeverity.CONCERN, t.severity);
    }

    @Test
    public void nguoiBenhChuaDoChiSoNaoThiKhongBaoGi() {
        long p = TestFixture.freshPatientWithVitals(null, null, null);
        assertTrue(trends.findingsFor(p).isEmpty());
    }

    @Test
    public void nguoiChamSocKhongXemDuocPhanTichXuHuong() {
        TestFixture.loginCaregiverAn();
        try {
            trends.findingsFor(patientId);
            fail("Người chăm sóc không được xem phân tích này");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void chuaDanhGiaNhuCauThiNoiThangLaChuaDuDuLieu() {

        long p = TestFixture.freshPatientWithVitals(null, null, null);
        FallRisk r = fallRisk.forPatient(p);

        assertFalse(r.hasEnoughData);
        assertEquals("Chưa đủ dữ liệu", r.level());
        assertTrue("Phải nói rõ còn thiếu gì: " + r.factors,
                r.factors.toString().toLowerCase(java.util.Locale.ROOT)
                        .contains("chưa có bản đánh giá"));
    }

    @Test
    public void tienSuTeNgaLaYeuToNangNhat() {
        long p = TestFixture.freshPatientWithFalls(2);
        FallRisk r = fallRisk.forPatient(p);

        assertTrue("Hai lần té ngã phải cộng " + (2 * Rules.FALL_POINTS_PER_INCIDENT)
                        + " điểm, đang là " + r.score,
                r.score >= 2 * Rules.FALL_POINTS_PER_INCIDENT);
        assertTrue("Phải nêu rõ đây là dấu hiệu mạnh nhất: " + r.factors,
                r.factors.toString().contains("mạnh nhất"));
    }

    @Test
    public void moiYeuToDeuPhaiGiaiThichDuocBangLoi() {

        FallRisk r = fallRisk.forPatient(patientId);
        assertNotNull(r.factors);
        assertFalse("Luôn phải có ít nhất một dòng giải thích", r.factors.isEmpty());
        for (String f : r.factors) {
            assertTrue("Mỗi dòng phải là câu đọc được, không phải mã: " + f,
                    f.length() > 10);
        }
    }

    @Test
    public void khongCoYeuToNaoThiVanNoiRoLaKhongCo() {
        long p = TestFixture.freshPatientWithVitals(null, null, null);
        FallRisk r = fallRisk.forPatient(p);
        assertEquals(0, r.score);
        assertFalse(r.isHigh());
    }

    @Test
    public void mucNguyCoPhanNguongDungTheoDiem() {
        FallRisk r = new FallRisk();
        r.hasEnoughData = true;
        r.score = 2;
        assertEquals("Thấp", r.level());
        r.score = 5;
        assertEquals("Trung bình", r.level());
        r.score = 9;
        assertEquals("Cao", r.level());
        assertTrue(r.isHigh());
    }

    @Test
    public void nguoiChamSocKhongXemDuocUocLuongNguyCo() {
        TestFixture.loginCaregiverAn();
        try {
            fallRisk.forPatient(patientId);
            fail("Người chăm sóc không được xem ước lượng này");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void goiYChiXepHangNguoiPhanCongDuoc() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        List<AssignmentSuggestion> list = recommender.suggest(shiftId, 20);

        for (AssignmentSuggestion s : list) {
            assertTrue("Chỉ gợi ý người phân công được: " + s.caregiverName(),
                    s.candidate.isAssignable());
        }
    }

    @Test
    public void moiGoiYDeuPhaiKemLyDo() {

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        for (AssignmentSuggestion s : recommender.suggest(shiftId, 20)) {
            assertNotNull(s.reasons);
            assertFalse("Phải có ít nhất một lý do", s.reasons.isEmpty());
        }
    }

    @Test
    public void danhSachGoiYXepTheoDiemGiamDan() {
        long shiftId = TestFixture.newIsolatedShift(8, 4);
        List<AssignmentSuggestion> list = recommender.suggest(shiftId, 20);
        for (int i = 1; i < list.size(); i++) {
            assertTrue("Điểm phải giảm dần",
                    list.get(i - 1).score >= list.get(i).score);
        }
    }

    @Test
    public void nguoiDaTungChamSocDuocCongDiemNhungCoTran() {

        CaregiverCandidate k = assignableCandidate();
        k.completedWithPatient = 100;
        AssignmentSuggestion s = AssignmentRecommender.score(k);

        assertTrue("Điểm tính liên tục phải bị chặn trần",
                s.score <= Rules.SUGGEST_CONTINUITY_CAP + Rules.SUGGEST_IN_AVAILABILITY
                        + Rules.SUGGEST_CERT_VALID + Rules.SUGGEST_PREFERRED);
    }

    @Test
    public void donGiaKhongAnhHuongToiDiemGoiY() {

        CaregiverCandidate re = assignableCandidate();
        re.caregiver.hourlyRate = new BigDecimal("50000");
        CaregiverCandidate dat = assignableCandidate();
        dat.caregiver.hourlyRate = new BigDecimal("500000");

        assertEquals("Đơn giá khác nhau không được làm điểm khác nhau",
                AssignmentRecommender.score(re).score,
                AssignmentRecommender.score(dat).score);
    }

    @Test
    public void nghiChuaDuGiuaHaiCaThiBiTruDiem() {
        CaregiverCandidate k = assignableCandidate();
        int truoc = AssignmentRecommender.score(k).score;

        k.restTooShort = true;
        AssignmentSuggestion sau = AssignmentRecommender.score(k);

        assertEquals(truoc - Rules.SUGGEST_SHORT_REST_PENALTY, sau.score);
        assertTrue("Phải nói rõ vì sao bị trừ: " + sau.reasons,
                sau.reasons.toString().contains("Khoảng nghỉ"));
    }

    @Test
    public void ngoaiKhungGioDaKhaiThiKhongCongDiemNhungVanGoiY() {

        CaregiverCandidate k = assignableCandidate();
        k.outsideDeclaredHours = true;
        AssignmentSuggestion s = AssignmentRecommender.score(k);

        assertTrue("Phải nhắc nên hỏi trước: " + s.reasons,
                s.reasons.toString().contains("nên hỏi trước"));
    }

    @Test
    public void duBaoTraVeDungSoTuanVaTuanBatDauVaoThuHai() {
        List<StaffingForecast> f = forecast.forecast(4);
        for (StaffingForecast w : f) {
            assertTrue("Mọi tuần phải bắt đầu vào thứ Hai: " + w.weekStart,
                    ForecastService.isMonday(w.weekStart));
            assertEquals("Tuần phải dài đúng bảy ngày",
                    w.weekStart.plusDays(6), w.weekEnd());
        }
    }

    @Test
    public void soTuanNgoaiKhoangChoPhepThiBiChan() {

        try {
            forecast.forecast(0);
            fail("Phải chặn số tuần không hợp lệ");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
        try {
            forecast.forecast(50);
            fail("Phải chặn số tuần quá xa");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void nangLucKhongBaoGioAm() {

        for (StaffingForecast w : forecast.forecast(6)) {
            assertTrue("Số giờ khả dụng không được âm", w.availableHours >= 0);
        }
    }

    @Test
    public void thieuHutTinhDungTheoGioChuaCoNguoiNhan() {
        StaffingForecast f = new StaffingForecast();
        f.weekStart = LocalDate.of(2026, 9, 7);
        f.unassignedHours = 100;
        f.availableHours = 40;
        assertEquals(60.0, f.gapHours(), 0.001);
        assertTrue(f.isShort());

        f.availableHours = 200;
        assertFalse("Dư năng lực thì không phải thiếu", f.isShort());
    }

    @Test
    public void tinhThuHaiCuaMotTuanDungVoiMoiNgayTrongTuan() {
        LocalDate monday = LocalDate.of(2026, 9, 7);
        for (int i = 0; i < 7; i++) {
            assertEquals("Mọi ngày trong tuần phải quy về cùng một thứ Hai",
                    monday, ForecastService.weekStartOf(monday.plusDays(i)));
        }
    }

    @Test
    public void nguoiChamSocKhongXemDuocDuBao() {
        TestFixture.loginCaregiverAn();
        try {
            forecast.forecast(4);
            fail("Người chăm sóc không được xem dự báo nhân sự");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void coCaDangLamThiNguoiNhaThayTrangThaiVaTienDo() {
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        TestFixture.loginAs("nn_hoa");
        LiveShiftStatus s = family.liveStatus(patientId);

        assertTrue("Phải thấy có ca đang diễn ra", s.hasActiveShift);
        assertEquals(shiftId, s.shiftId);
        assertNotNull("Phải biết ai đang chăm sóc", s.caregiverName);
        assertTrue("Phải biết người đó đã tới", s.hasArrived());
        assertTrue("Tiến độ phải nằm trong khoảng 0 đến 100",
                s.progressPercent() >= 0 && s.progressPercent() <= 100);
    }

    @Test
    public void khongCoCaDangLamThiVanNoiDuocKhiNaoCoNguoiToi() {

        TestFixture.loginCoordinator();
        long shiftId = TestFixture.shiftAtOffset(cgAn, 8 * 60, 4);
        new com.example.appchamsocbenhnhan.domain.service.SchedulingService()
                .assign(shiftId, cgAn);

        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE shifts SET status = 'CANCELLED', "
              + "cancel_reason = N'Don du lieu kiem thu' "
              + "WHERE patient_id = ? AND status = 'IN_PROGRESS'", patientId));

        TestFixture.loginAs("nn_hoa");
        LiveShiftStatus s = family.liveStatus(patientId);

        assertFalse(s.hasActiveShift);
        assertNotNull("Phải cho biết ca sắp tới khi nào", s.nextShiftStart);
    }

    @Test
    public void trangThaiCaKhongBaoGioChuaViTriHayLienLacCuaNguoiChamSoc() {

        java.lang.reflect.Field[] fields = LiveShiftStatus.class.getFields();
        for (java.lang.reflect.Field f : fields) {
            String n = f.getName().toLowerCase(java.util.Locale.ROOT);
            assertFalse("Không được có trường vị trí: " + f.getName(),
                    n.contains("lat") || n.contains("lng") || n.contains("location")
                            || n.contains("gps"));
            assertFalse("Không được có số điện thoại người chăm sóc: " + f.getName(),
                    n.contains("phone"));
        }
    }

    @Test
    public void nguoiNhaKhongXemDuocTrangThaiCaCuaNguoiKhongPhaiNguoiThan() {
        TestFixture.loginAs("nn_hoa");
        try {
            family.liveStatus(otherPatientId);
            fail("Không được xem trạng thái ca của người bệnh chưa liên kết");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void tienDoTinhDungTheoSoViecDaXong() {
        LiveShiftStatus s = new LiveShiftStatus();
        s.totalTasks = 4;
        s.doneTasks = 1;
        assertEquals(25, s.progressPercent());
        s.doneTasks = 4;
        assertEquals(100, s.progressPercent());

        s.totalTasks = 0;
        assertEquals("Không có việc nào thì không chia cho 0", 0, s.progressPercent());
    }

    private static TrendFinding findByMetric(List<TrendFinding> list, String metric) {
        for (TrendFinding f : list) {
            if (metric.equals(f.metric)) {
                return f;
            }
        }
        return null;
    }

    private static CaregiverCandidate assignableCandidate() {
        CaregiverCandidate k = new CaregiverCandidate();
        k.caregiver = new com.example.appchamsocbenhnhan.data.model.Caregiver();
        k.caregiver.caregiverId = 1;
        k.caregiver.fullName = "Ứng viên kiểm thử";
        k.hasAllSkills = true;
        k.statusOk = true;
        k.certificateValid = true;
        k.missingSkills = new java.util.ArrayList<>();
        return k;
    }
}
