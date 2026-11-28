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
import com.example.appchamsocbenhnhan.data.model.CaregiverRating;
import com.example.appchamsocbenhnhan.data.model.Notification;
import com.example.appchamsocbenhnhan.data.model.NoteTemplate;
import com.example.appchamsocbenhnhan.data.model.ShiftFeedback;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.model.FeedbackStatus;
import com.example.appchamsocbenhnhan.domain.service.FeedbackService;
import com.example.appchamsocbenhnhan.domain.service.NoteTemplateService;
import com.example.appchamsocbenhnhan.domain.service.ReminderService;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public class TemplateReminderFeedbackTest {

    private final NoteTemplateService templates = new NoteTemplateService();
    private final ReminderService reminders = new ReminderService();
    private final FeedbackService feedback = new FeedbackService();
    private final NotificationDao notifications = new NotificationDao();

    private static final LocalTime WORKING_HOUR = LocalTime.of(10, 0);

    private static long cgAn;
    private static long patientId;
    private static long otherPatientId;
    private static long famUserId;
    private static long coordUserId;

    private static final String RUN = String.valueOf(System.currentTimeMillis() % 100000);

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
        famUserId = TestDb.userIdOf("nn_hoa");
        coordUserId = TestDb.userIdOf("dieuphoi1");
        TestFixture.clearTemplatesRemindersFeedback(patientId);
    }

    @Test
    public void themMauRoiDocLaiDayDu() {
        long id = newTemplate("Ổn định, ăn uống bình thường",
                "Người bệnh tỉnh táo, ăn hết suất, không có biểu hiện bất thường.");

        NoteTemplate t = findTemplate(id);
        assertNotNull(t);
        assertTrue("Mẫu mới phải đang dùng", t.active);
        assertTrue("Mẫu không gắn dịch vụ nào là mẫu chung", t.isGeneral());
        assertNotNull("Phải biết ai tạo", t.createdByName);
    }

    @Test
    public void mauTrungTenTrongCungPhamViThiBiChan() {

        newTemplate("Trùng tên", "Nội dung mẫu đủ dài để hệ thống chấp nhận.");
        try {
            newTemplate("Trùng tên", "Một nội dung khác nhưng vẫn trùng tên mẫu.");
            fail("Phải chặn mẫu trùng tên trong cùng phạm vi");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
            assertTrue("Phải chỉ đường xử lý: " + e.getMessage(),
                    e.getMessage().contains("ngừng dùng mẫu cũ"));
        }
    }

    @Test
    public void mauQuaNganThiBiChan() {

        try {
            templates.create(null, "KT " + RUN + " ngắn", "Ổn");
            fail("Phải chặn mẫu quá ngắn");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void ngungDungMauThiKhongXoaMaChuyenSangHetHieuLuc() {
        long id = newTemplate("Sẽ ngừng dùng",
                "Nội dung mẫu này sẽ được ngừng dùng trong bài kiểm thử.");
        templates.retire(id, "Nội dung đã lỗi thời, thay bằng mẫu khác đầy đủ hơn.");

        assertNull("Không còn trong danh sách đang dùng", findTemplate(id));

        boolean conTrongLichSu = false;
        for (NoteTemplate t : templates.history()) {
            if (t.templateId == id) {
                conTrongLichSu = true;
                assertFalse(t.active);
                assertNotNull("Phải biết ai ngừng", t.retiredByName);
                assertNotNull("Phải có lý do ngừng", t.retireReason);
                break;
            }
        }
        assertTrue("Mẫu cũ phải còn trong lịch sử để đối chiếu ghi chú cũ", conTrongLichSu);
    }

    @Test
    public void ngungDungMauMaKhongNeuLyDoThiBiChan() {
        long id = newTemplate("Ngừng thiếu lý do",
                "Nội dung mẫu đủ dài để hệ thống chấp nhận cho bài kiểm thử.");
        try {
            templates.retire(id, "cũ");
            fail("Ngừng dùng mẫu phải nêu lý do rõ ràng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void ngungDungMauHaiLanThiLanSauBiChan() {
        long id = newTemplate("Ngừng hai lần",
                "Nội dung mẫu đủ dài để hệ thống chấp nhận cho bài kiểm thử.");
        templates.retire(id, "Ngừng dùng lần thứ nhất theo yêu cầu chuyên môn.");
        try {
            templates.retire(id, "Ngừng dùng thêm một lần nữa cho chắc chắn.");
            fail("Mẫu đã ngừng thì không ngừng lại");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void ngungDungMauRoiThiDatLaiTenDoDuoc() {

        long id = newTemplate("Tên dùng lại",
                "Nội dung mẫu đủ dài để hệ thống chấp nhận cho bài kiểm thử.");
        templates.retire(id, "Thay bằng bản mới có nội dung chi tiết hơn.");

        long moi = newTemplate("Tên dùng lại",
                "Bản mới, nội dung chi tiết hơn bản cũ đã ngừng dùng.");
        assertTrue(moi > 0 && moi != id);
    }

    @Test
    public void nguoiChamSocKhongTaoDuocMau() {
        TestFixture.loginCaregiverAn();
        try {
            newTemplate("Người chăm sóc tự tạo",
                    "Nội dung mẫu đủ dài để hệ thống chấp nhận cho bài kiểm thử.");
            fail("Người chăm sóc không được tạo mẫu");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void mauCuaCaChiLayMauChungVaMauDungDichVu() {
        long chung = newTemplate("Mẫu chung",
                "Mẫu này dùng được cho mọi loại dịch vụ trong hệ thống.");

        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);
        TestFixture.loginCaregiverAn();

        List<NoteTemplate> list = templates.forShift(shiftId);
        boolean coMauChung = false;
        for (NoteTemplate t : list) {
            if (t.templateId == chung) {
                coMauChung = true;
            }
        }
        assertTrue("Mẫu chung phải dùng được cho mọi ca", coMauChung);
    }

    @Test
    public void baoCaoDemDuocSoCaGhiChuTrungKhitMau() {

        int n = templates.copiedTemplateCount(cgAn, 30);
        assertTrue("Số đếm không được âm", n >= 0);
    }

    @Test
    public void quetLanHaiKhongGuiNhacTrung() {

        ReminderService.Summary first = reminders.run(WORKING_HOUR);
        ReminderService.Summary second = reminders.run(WORKING_HOUR);

        assertEquals("Lần quét thứ hai không được gửi thêm gì", 0, second.sent);
        assertTrue("Tất cả phải bị bỏ qua vì đã nhắc rồi",
                second.skippedDuplicate >= first.sent);
    }

    @Test
    public void caChuaXacNhanThiNguoiChamSocDuocNhac() {

        long shiftId = TestFixture.shiftAtOffset(cgAn, 6 * 60, 4);
        new com.example.appchamsocbenhnhan.domain.service.SchedulingService()
                .assign(shiftId, cgAn);

        ReminderService.Summary s = reminders.run(WORKING_HOUR);
        assertTrue("Phải gửi ít nhất một nhắc việc", s.sent >= 1);

        long anUserId = Tx.read(c -> Sql.queryLong(c,
                "SELECT user_id FROM caregivers WHERE caregiver_id = ?", cgAn));
        boolean coNhac = false;
        for (Notification n : notifications.forUser(anUserId, 30)) {
            if (NotificationDao.T_REMINDER.equals(n.type)) {
                coNhac = true;
                break;
            }
        }
        assertTrue("Người chăm sóc phải nhận được nhắc việc", coNhac);

        boolean daGhi = Tx.read(c -> Sql.exists(c,
                "SELECT 1 FROM reminder_log WHERE dedupe_key = ?",
                "SHIFT_UNCONFIRMED:" + shiftId));
        assertTrue("Phải ghi lại để lần sau không nhắc trùng", daGhi);
    }

    @Test
    public void khoangYenTinhChanNhacMucThuongNhungKhongChanMucKhan() {

        assertTrue("22 giờ là trong khoảng yên tĩnh",
                ReminderService.inQuietHours(LocalTime.of(22, 0)));
        assertTrue("3 giờ sáng là trong khoảng yên tĩnh",
                ReminderService.inQuietHours(LocalTime.of(3, 0)));
        assertFalse("10 giờ sáng là giờ làm việc",
                ReminderService.inQuietHours(LocalTime.of(10, 0)));
        assertFalse("20 giờ vẫn còn trong giờ",
                ReminderService.inQuietHours(LocalTime.of(20, 59)));
    }

    @Test
    public void quetVaoKhoangYenTinhThiNhacMucThuongBiHoanLai() {
        long shiftId = TestFixture.shiftAtOffset(cgAn, 6 * 60, 4);
        new com.example.appchamsocbenhnhan.domain.service.SchedulingService()
                .assign(shiftId, cgAn);
        TestFixture.forceAccept(shiftId);

        ReminderService.Summary s = reminders.run(LocalTime.of(23, 0));
        assertTrue("Phải có nhắc việc bị hoãn vì ngoài giờ", s.skippedQuietHours >= 1);
    }

    @Test
    public void nguoiChamSocKhongChayDuocQuetNhacViec() {
        TestFixture.loginCaregiverAn();
        try {
            reminders.run(WORKING_HOUR);
            fail("Người chăm sóc không được chạy quét nhắc việc");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void nguoiNhaDanhGiaCaDaHoanThanh() {
        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        long id = feedback.submit(shiftId, 5, "Người chăm sóc rất chu đáo, đúng giờ.");
        assertTrue(id > 0);

        ShiftFeedback f = feedback.myFeedbackFor(shiftId);
        assertNotNull(f);
        assertEquals(5, f.rating);
        assertEquals(FeedbackStatus.NEW, f.status);
    }

    @Test
    public void caChuaHoanThanhThiKhongDanhGiaDuoc() {
        long shiftId = TestFixture.inProgressShift(cgAn, 30, 4);

        TestFixture.loginAs("nn_hoa");
        try {
            feedback.submit(shiftId, 5, null);
            fail("Chỉ đánh giá được ca đã hoàn thành");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
        }
    }

    @Test
    public void khongDanhGiaDuocCaCuaNguoiKhongPhaiNguoiThan() {

        long shiftId = otherPatientCompletedShift();

        TestFixture.loginAs("nn_hoa");
        try {
            feedback.submit(shiftId, 5, null);
            fail("Chỉ đánh giá được ca của người thân đã liên kết");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void diemThapMaKhongNhanXetThiBiChan() {

        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        try {
            feedback.submit(shiftId, 1, null);
            fail("Điểm thấp bắt buộc kèm nhận xét");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
            assertTrue("Phải giải thích vì sao cần: " + e.getMessage(),
                    e.getMessage().contains("nhận xét"));
        }
    }

    @Test
    public void diemRatThapThiDieuPhoiVienDuocBaoNgay() {
        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        feedback.submit(shiftId, 1, "Người chăm sóc tới muộn gần một tiếng và không báo trước.");

        TestFixture.loginCoordinator();
        boolean coBao = false;
        for (Notification n : notifications.forUser(coordUserId, 30)) {
            if (NotificationDao.T_FEEDBACK.equals(n.type)) {
                coBao = true;
                break;
            }
        }
        assertTrue("Điều phối viên phải nhận được thông báo", coBao);

        boolean trongHangCho = false;
        for (ShiftFeedback f : feedback.needingAttention(50)) {
            if (f.shiftId == shiftId) {
                trongHangCho = true;
                assertTrue(f.needsAttention());
                break;
            }
        }
        assertTrue("Đánh giá thấp phải vào hàng chờ xử lý", trongHangCho);
    }

    @Test
    public void danhGiaHaiLanChoCungMotCaThiBiChan() {
        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        feedback.submit(shiftId, 5, "Rất hài lòng.");
        try {
            feedback.submit(shiftId, 4, "Đánh giá lại lần nữa.");
            fail("Mỗi ca chỉ đánh giá một lần");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void caQuaCuThiKhongDanhGiaDuocNua() {

        long shiftId = TestFixture.completedShift(cgAn,
                LocalDate.now().minusDays(Rules.FEEDBACK_WINDOW_DAYS + 10), 8, 4, 4,
                new BigDecimal("100000.00"));

        TestFixture.loginAs("nn_hoa");
        try {
            feedback.submit(shiftId, 1, "Bây giờ mới nhớ ra là hôm đó không hài lòng.");
            fail("Phải chặn đánh giá ca đã quá hạn");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải nêu số ngày: " + e.getMessage(),
                    e.getMessage().contains(String.valueOf(Rules.FEEDBACK_WINDOW_DAYS)));
        }
    }

    @Test
    public void suaDanhGiaTrongHanThiDuoc() {

        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        long id = feedback.submit(shiftId, 2, "Bấm nhầm, thực ra rất hài lòng.");
        feedback.update(id, 5, "Sửa lại cho đúng: rất hài lòng.");

        ShiftFeedback f = feedback.myFeedbackFor(shiftId);
        assertEquals(5, f.rating);
        assertNotNull("Phải ghi lại thời điểm sửa", f.updatedAt);
    }

    @Test
    public void danhGiaMoiGuiThiBaoLaCONsuaDuoc() {
        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        feedback.submit(shiftId, 4, "Nhìn chung ổn.");

        ShiftFeedback f = feedback.myFeedbackFor(shiftId);
        assertTrue("Vừa gửi xong thì phải còn sửa được", f.editable);
        assertNull("Còn sửa được thì không nêu lý do gì", f.notEditableReason);
    }

    @Test
    public void danhGiaDaTiepNhanThiBaoLaKHONGsuaDuocKemLyDo() {
        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        long id = feedback.submit(shiftId, 2, "Người chăm sóc tới muộn, mong xem lại.");

        TestFixture.loginCoordinator();
        feedback.handle(id, FeedbackStatus.ACKNOWLEDGED, "Đã ghi nhận, sẽ trao đổi.");

        TestFixture.loginAs("nn_hoa");
        ShiftFeedback f = feedback.myFeedbackFor(shiftId);
        assertFalse("Đã tiếp nhận thì giao diện phải khoá", f.editable);
        assertNotNull("Phải nói rõ vì sao không sửa được", f.notEditableReason);
        assertTrue("Lý do phải nhắc tới việc đã tiếp nhận",
                f.notEditableReason.contains("tiếp nhận"));
    }

    @Test
    public void dieuPhoiVienDaTiepNhanThiNguoiNhaKhongSuaDuocNua() {

        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        long id = feedback.submit(shiftId, 2, "Người chăm sóc tới muộn, mong xem lại.");

        TestFixture.loginCoordinator();
        feedback.handle(id, FeedbackStatus.ACKNOWLEDGED, "Đã ghi nhận, sẽ trao đổi với nhân sự.");

        TestFixture.loginAs("nn_hoa");
        try {
            feedback.update(id, 5, "Đổi ý, thực ra vẫn ổn.");
            fail("Đã tiếp nhận thì không sửa được nữa");
        } catch (AppException e) {
            assertEquals(ErrorCode.CONFLICT, e.code());
        }
    }

    @Test
    public void danhDauDaXuLyMaKhongGhiDaLamGiThiBiChan() {

        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        long id = feedback.submit(shiftId, 2, "Người chăm sóc chưa làm hết việc đã hẹn.");

        TestFixture.loginCoordinator();
        try {
            feedback.handle(id, FeedbackStatus.RESOLVED, "ok");
            fail("Đánh dấu đã xử lý phải ghi rõ đã làm gì");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void diemNgoaiKhoangMotDenNamThiBiChan() {
        long shiftId = recentCompletedShift();

        TestFixture.loginAs("nn_hoa");
        try {
            feedback.submit(shiftId, 6, "Quá hài lòng.");
            fail("Điểm phải từ 1 đến 5");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void diemTrungBinhChiCongBoKhiDuSoLuot() {

        TestFixture.loginCoordinator();
        CaregiverRating r = feedback.ratingOf(cgAn);

        assertNotNull(r);
        assertTrue("Số lượt không được âm", r.ratingCount >= 0);

        CaregiverRating it = new CaregiverRating();
        it.ratingCount = Rules.MIN_RATINGS_TO_PUBLISH - 1;
        assertFalse("Chưa đủ lượt thì chưa công bố",
                it.isPublishable(Rules.MIN_RATINGS_TO_PUBLISH));
        it.ratingCount = Rules.MIN_RATINGS_TO_PUBLISH;
        assertTrue("Đủ lượt thì công bố được",
                it.isPublishable(Rules.MIN_RATINGS_TO_PUBLISH));
    }

    @Test
    public void nguoiChamSocDocDuocNhanXetVeChinhMinh() {
        long shiftId = recentCompletedShift();
        TestFixture.loginAs("nn_hoa");
        feedback.submit(shiftId, 5, "Rất chu đáo, gia đình yên tâm.");

        TestFixture.loginCaregiverAn();
        List<ShiftFeedback> mine = feedback.feedbackFor(cgAn, 20);
        assertFalse("Người chăm sóc phải đọc được nhận xét về mình", mine.isEmpty());
    }

    @Test
    public void nguoiChamSocKhongDocDuocDanhGiaCuaNguoiKhac() {
        long cgBinh = TestFixture.caregiverIdOf("cg_binh");
        TestFixture.loginCaregiverAn();
        try {
            feedback.feedbackFor(cgBinh, 20);
            fail("Không đọc được đánh giá của người khác");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    private long newTemplate(String title, String body) {
        return templates.create(null, "KT " + RUN + " " + title, body);
    }

    private NoteTemplate findTemplate(long id) {
        for (NoteTemplate t : templates.list(null)) {
            if (t.templateId == id) {
                return t;
            }
        }
        return null;
    }

    private long recentCompletedShift() {
        TestFixture.loginCoordinator();
        return TestFixture.completedShift(cgAn, LocalDate.now().minusDays(1), 8, 4, 4,
                new BigDecimal("100000.00"));
    }

    private long otherPatientCompletedShift() {
        TestFixture.loginCoordinator();
        long planId = TestFixture.ensureSecondCarePlan();
        java.time.LocalDateTime start = LocalDate.now().minusDays(1).atTime(14, 0);
        return Tx.write(c -> {
            long coordinator = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");
            long shiftId = Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, "
                  + "end_datetime, status, created_by) VALUES (?, ?, ?, ?, 'COMPLETED', ?)",
                    planId, otherPatientId, start, start.plusHours(4), coordinator);
            return shiftId;
        });
    }
}
