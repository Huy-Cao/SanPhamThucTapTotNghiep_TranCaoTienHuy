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
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.Assessment;
import com.example.appchamsocbenhnhan.data.model.ServiceType;
import com.example.appchamsocbenhnhan.data.model.Skill;
import com.example.appchamsocbenhnhan.domain.model.AdlLevel;
import com.example.appchamsocbenhnhan.domain.service.AssessmentService;
import com.example.appchamsocbenhnhan.domain.service.ServiceTypeService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AssessmentAndServiceTypeTest {

    private final AssessmentService assessment = new AssessmentService();
    private final ServiceTypeService serviceTypes = new ServiceTypeService();

    private static long patientId;

    @BeforeClass
    public static void setUpClass() {
        TestDb.init();
    }

    @Before
    public void setUp() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        TestFixture.loginAs("admin");
        patientId = TestFixture.ensurePatient();
    }

    @Test
    public void banTrangCoDuMoiLinhVucDangDung() {
        List<AdlDomain> sheet = assessment.blankSheet();
        assertFalse("Phải có lĩnh vực để chấm", sheet.isEmpty());
        for (AdlDomain d : sheet) {
            assertNotNull("Lĩnh vực phải có tên", d.domainName);
        }
    }

    @Test
    public void boTrongMotLinhVucThiKhongLuuDuoc() {

        List<AdlDomain> items = fullSheet();
        items.get(2).level = null;

        try {
            assessment.save(patientId, items, "Thử bỏ trống một lĩnh vực");
            fail("Phải chặn khi còn lĩnh vực chưa chấm");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải nêu tên lĩnh vực còn thiếu: " + e.getMessage(),
                    e.getMessage().contains(items.get(2).domainName));
        }
    }

    @Test
    public void luuBanMoiThiBanCuHetHieuLucVaSoPhienBanTang() {
        long firstId = assessment.save(patientId, fullSheet(), "Bản thứ nhất");
        Assessment first = assessment.byId(firstId);
        assertTrue("Bản vừa lưu phải đang hiệu lực", first.current);

        long secondId = assessment.save(patientId, fullSheet(), "Bản thứ hai");
        Assessment second = assessment.byId(secondId);

        assertEquals("Số phiên bản phải tăng đúng một",
                first.versionNo + 1, second.versionNo);
        assertTrue(second.current);
        assertFalse("Bản cũ phải hết hiệu lực", assessment.byId(firstId).current);

        long stillThere = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM care_assessments WHERE assessment_id = ?", firstId));
        assertEquals("Bản cũ phải được giữ lại để truy vết", 1, stillThere);
    }

    @Test
    public void chiCoDungMotBanHieuLucChoMoiNguoiBenh() {
        assessment.save(patientId, fullSheet(), "Bản A");
        assessment.save(patientId, fullSheet(), "Bản B");
        assessment.save(patientId, fullSheet(), "Bản C");

        long n = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM care_assessments WHERE patient_id = ? AND is_current = 1",
                patientId));
        assertEquals("Chỉ được một bản đang hiệu lực", 1, n);
    }

    @Test
    public void hoSoDaNgungSuDungThiKhongDanhGiaDuoc() {

        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE patients SET status = 'INACTIVE' WHERE patient_id = ?", patientId));
        try {
            assessment.save(patientId, fullSheet(), "Thử khi hồ sơ đã ngừng");
            fail("Phải chặn đánh giá cho hồ sơ đã ngừng sử dụng");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        } finally {
            Tx.writeVoid(c -> Sql.update(c,
                    "UPDATE patients SET status = 'ACTIVE' WHERE patient_id = ?", patientId));
        }
    }

    @Test
    public void banDanhGiaLuuXongDocLaiDayDuCacMuc() {
        List<AdlDomain> items = fullSheet();
        items.get(0).level = AdlLevel.DEPENDENT;
        items.get(0).note = "Không tự đi lại được";

        long id = assessment.save(patientId, items, "Kiểm tra đọc lại");
        Assessment saved = assessment.byId(id);

        assertEquals("Phải đọc lại đủ mọi lĩnh vực", items.size(), saved.items.size());
        assertEquals(AdlLevel.DEPENDENT, saved.items.get(0).level);
        assertEquals("Không tự đi lại được", saved.items.get(0).note);
    }

    @Test
    public void diemPhuThuocDemDungSoLinhVucKhongTuLamDuoc() {
        Assessment a = new Assessment();
        a.items = new ArrayList<>();
        a.items.add(domain(1, "Vận động", AdlLevel.INDEPENDENT));
        a.items.add(domain(2, "Tắm rửa", AdlLevel.NEEDS_ASSISTANCE));
        a.items.add(domain(3, "Ăn uống", AdlLevel.DEPENDENT));
        a.items.add(domain(4, "Mặc quần áo", AdlLevel.NEEDS_SUPERVISION));

        assertEquals("Ba lĩnh vực không tự làm được", 3, AssessmentService.dependencyScore(a));
    }

    @Test
    public void nhanMucDoPhuThuocMoTaDungTinhTrang() {
        Assessment doclap = new Assessment();
        doclap.items = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            doclap.items.add(domain(i, "L" + i, AdlLevel.INDEPENDENT));
        }
        assertEquals("Tự lập hoàn toàn", AssessmentService.dependencyLabel(doclap));

        Assessment nang = new Assessment();
        nang.items = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            nang.items.add(domain(i, "L" + i, AdlLevel.DEPENDENT));
        }
        assertEquals("Phụ thuộc nhiều", AssessmentService.dependencyLabel(nang));

        assertEquals("Chưa đánh giá", AssessmentService.dependencyLabel(null));
    }

    @Test
    public void danhGiaQuaHanMotThangThiBiDanhDauCanXemLai() {

        Assessment moi = new Assessment();
        moi.assessedAt = LocalDateTime.now().minusDays(5);
        assertFalse(AssessmentService.isStale(moi));

        Assessment cu = new Assessment();
        cu.assessedAt = LocalDateTime.now().minusDays(45);
        assertTrue("Đánh giá 45 ngày trước phải bị nhắc xem lại",
                AssessmentService.isStale(cu));

        assertTrue("Chưa từng đánh giá cũng tính là cần đánh giá",
                AssessmentService.isStale(null));
    }

    @Test
    public void maDichVuSaiDinhDangThiBiTuChoi() {
        String[] xau = {"ab", "night care", "night-care", "1NIGHT", "night_care_qua_dai_qua_dai_qua_dai"};
        for (String code : xau) {
            ServiceType t = newType(code, "Dịch vụ thử", "100000");
            try {
                serviceTypes.create(t);
                fail("Phải từ chối mã: " + code);
            } catch (AppException e) {
                assertEquals(ErrorCode.VALIDATION, e.code());
            }
        }
    }

    @Test
    public void donGiaCaoBatThuongThiBiChan() {

        ServiceType t = newType("TEST_RATE", "Dịch vụ thử", "999000000");
        try {
            serviceTypes.create(t);
            fail("Phải chặn đơn giá cao bất thường");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void donGiaAmThiBiChan() {
        ServiceType t = newType("TEST_NEG", "Dịch vụ thử", "-1000");
        try {
            serviceTypes.create(t);
            fail("Phải chặn đơn giá âm");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void khongNgungDuocDichVuConYeuCauChuaKetThuc() {

        int elderlyId = idOfCode("ELDERLY_CARE");
        try {
            serviceTypes.setActive(elderlyId, false);
            fail("Phải chặn vì còn yêu cầu dịch vụ chưa kết thúc");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Thông báo phải nêu số yêu cầu còn lại: " + e.getMessage(),
                    e.getMessage().contains("chưa kết thúc"));
        }
    }

    @Test
    public void themKyNangBatBuocBiChanKhiCoNguoiDangGiuCaMaThieuKyNangDo() {

        int elderlyId = idOfCode("ELDERLY_CARE");
        int strokeSkillId = skillIdOfCode("STROKE_CARE");

        long shiftId = TestFixture.newIsolatedShift(8, 4);
        TestFixture.loginCoordinator();
        new com.example.appchamsocbenhnhan.domain.service.SchedulingService()
                .assign(shiftId, TestFixture.caregiverIdOf("cg_an"));
        TestFixture.loginAs("admin");

        try {
            serviceTypes.setRequiredSkill(elderlyId, strokeSkillId, true);
            fail("Phải chặn vì có người đang giữ ca nhưng thiếu kỹ năng mới");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu tên người bị ảnh hưởng: " + e.getMessage(),
                    e.getMessage().contains("Le Van An") || e.getMessage().contains("người"));
        }
    }

    @Test
    public void boKyNangBatBuocLuonAnToan() {

        int basicId = idOfCode("BASIC_CARE");
        int hygieneId = skillIdOfCode("PERSONAL_HYGIENE");

        serviceTypes.setRequiredSkill(basicId, hygieneId, false);
        List<Skill> after = serviceTypes.skillMatrix(basicId);
        for (Skill s : after) {
            if (s.skillId == hygieneId) {
                assertFalse("Kỹ năng phải được bỏ khỏi danh sách bắt buộc", s.owned);
            }
        }

        serviceTypes.setRequiredSkill(basicId, hygieneId, true);
    }

    @Test
    public void suaDichVuKhongDoiDuocMaDichVu() {

        int id = idOfCode("REHAB");
        ServiceType t = serviceTypes.byId(id);
        String maGoc = t.serviceCode;

        t.serviceCode = "DA_DOI_MA";
        t.serviceName = t.serviceName + "";
        serviceTypes.update(t);

        assertEquals("Mã dịch vụ phải giữ nguyên sau khi sửa",
                maGoc, serviceTypes.byId(id).serviceCode);
    }

    @Test
    public void nguoiKhongPhaiQuanTriThiKhongSuaDuocDanhMucDichVu() {
        TestFixture.loginCaregiverAn();
        try {
            serviceTypes.setActive(idOfCode("REHAB"), false);
            fail("Chỉ quản trị viên mới sửa được danh mục dịch vụ");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        } finally {
            TestFixture.loginAs("admin");
        }
    }

    private List<AdlDomain> fullSheet() {
        List<AdlDomain> items = assessment.blankSheet();
        for (AdlDomain d : items) {
            d.level = AdlLevel.NEEDS_ASSISTANCE;
        }
        return items;
    }

    private AdlDomain domain(int id, String name, AdlLevel level) {
        AdlDomain d = new AdlDomain();
        d.domainId = id;
        d.domainName = name;
        d.level = level;
        return d;
    }

    private ServiceType newType(String code, String name, String rate) {
        ServiceType t = new ServiceType();
        t.serviceCode = code;
        t.serviceName = name;
        t.defaultHourlyRate = new BigDecimal(rate);
        return t;
    }

    private int idOfCode(String code) {
        long id = Tx.read(c -> Sql.queryLong(c,
                "SELECT service_type_id FROM service_types WHERE service_code = ?", code));
        return (int) id;
    }

    private int skillIdOfCode(String code) {
        long id = Tx.read(c -> Sql.queryLong(c,
                "SELECT skill_id FROM skills WHERE skill_code = ?", code));
        return (int) id;
    }
}
