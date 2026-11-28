package com.example.appchamsocbenhnhan;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.model.AdlDomain;
import com.example.appchamsocbenhnhan.data.model.Certificate;
import com.example.appchamsocbenhnhan.data.model.Medication;
import com.example.appchamsocbenhnhan.data.model.OpenShift;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.data.model.Shift;
import com.example.appchamsocbenhnhan.domain.model.AdlLevel;
import com.example.appchamsocbenhnhan.domain.model.ConditionCode;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.Gender;
import com.example.appchamsocbenhnhan.domain.model.IncidentStatus;
import com.example.appchamsocbenhnhan.domain.model.IncidentType;
import com.example.appchamsocbenhnhan.domain.model.LeaveStatus;
import com.example.appchamsocbenhnhan.domain.model.LeaveType;
import com.example.appchamsocbenhnhan.domain.model.MedicationRoute;
import com.example.appchamsocbenhnhan.domain.model.Proficiency;
import com.example.appchamsocbenhnhan.domain.model.PreferenceKind;
import com.example.appchamsocbenhnhan.domain.model.Relationship;
import com.example.appchamsocbenhnhan.domain.model.RequestStatus;
import com.example.appchamsocbenhnhan.domain.model.Severity;
import com.example.appchamsocbenhnhan.domain.model.ShiftStatus;
import com.example.appchamsocbenhnhan.domain.Rules;
import com.example.appchamsocbenhnhan.domain.service.CaregiverService;
import com.example.appchamsocbenhnhan.domain.service.AssessmentService;
import com.example.appchamsocbenhnhan.domain.service.AvailabilityService;
import com.example.appchamsocbenhnhan.domain.service.FeedbackService;
import com.example.appchamsocbenhnhan.domain.service.IncidentService;
import com.example.appchamsocbenhnhan.domain.service.InvoiceService;
import com.example.appchamsocbenhnhan.domain.service.LeaveService;
import com.example.appchamsocbenhnhan.domain.service.MedicationService;
import com.example.appchamsocbenhnhan.domain.service.NoteTemplateService;
import com.example.appchamsocbenhnhan.domain.service.PatientService;
import com.example.appchamsocbenhnhan.domain.service.PreferenceService;
import com.example.appchamsocbenhnhan.domain.service.RequestService;
import com.example.appchamsocbenhnhan.domain.service.SchedulingService;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;
import com.example.appchamsocbenhnhan.domain.service.ShiftMarketService;
import com.example.appchamsocbenhnhan.domain.service.TimesheetService;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class DuLieuMau {

    private static final String LAN =
            String.format(java.util.Locale.ROOT, "%05d", System.currentTimeMillis() % 100000);

    private static final PatientService patients = new PatientService();
    private static final AssessmentService assessments = new AssessmentService();
    private static final RequestService requests = new RequestService();
    private static final SchedulingService scheduling = new SchedulingService();
    private static final ShiftExecutionService execution = new ShiftExecutionService();
    private static final IncidentService incidents = new IncidentService();
    private static final MedicationService medications = new MedicationService();
    private static final LeaveService leaves = new LeaveService();
    private static final ShiftMarketService market = new ShiftMarketService();
    private static final FeedbackService feedback = new FeedbackService();
    private static final TimesheetService timesheets = new TimesheetService();
    private static final InvoiceService invoices = new InvoiceService();
    private static final NoteTemplateService templates = new NoteTemplateService();
    private static final PreferenceService prefs = new PreferenceService();
    private static final AvailabilityService availability = new AvailabilityService();
    private static final CaregiverService caregivers = new CaregiverService();

    private static final int GIO_GOC = 5 + (int) (Long.parseLong(LAN) % 8);

    private static int buoc;

    private DuLieuMau() {
    }

    public static void main(String[] args) {
        TestDb.init();
        if (!TestDb.isAvailable()) {
            System.out.println("Không kết nối được cơ sở dữ liệu. Dừng.");
            return;
        }

        if (args.length > 0 && "--bosung".equals(args[0])) {

            boolean caMoi = false;
            for (String a : args) {
                if ("--camoi".equals(a)) {
                    caMoi = true;
                }
            }
            System.out.println("Chế độ bổ sung: chỉ lấp dữ liệu của hôm nay."
                    + (caMoi ? " Xếp ca mới nếu ca cũ đã hết giờ bắt đầu." : ""));
            System.out.println();
            long an = TestFixture.caregiverIdOf("cg_an");
            long binh = TestFixture.caregiverIdOf("cg_binh");
            long cuong = TestFixture.caregiverIdOf("cg_cuong");
            long bn = Tx.read(c -> Sql.queryLong(c,
                    "SELECT TOP (1) patient_id FROM patients ORDER BY patient_id"));
            buoc("Lấp lại dữ liệu của hôm nay");
            final boolean caMoiF = caMoi;
            thu(() -> lapNotManConTrong(bn, an, binh, cuong, caMoiF));
            buoc("Lấp dữ liệu riêng cho vai điều dưỡng viên");
            thu(() -> lapChoDieuDuong(an, binh, cuong));
            System.out.println();
            System.out.println("Xong. Tóm tắt dữ liệu hiện có:");
            tomTat();
            return;
        }
        System.out.println("Sinh dữ liệu mẫu, đuôi nhận dạng: " + LAN);
        System.out.println();

        long anId = TestFixture.caregiverIdOf("cg_an");
        long binhId = TestFixture.caregiverIdOf("cg_binh");
        long cuongId = TestFixture.caregiverIdOf("cg_cuong");

        long bnMot = tiepNhanNguoiBenh("Trần Thị Mai", 1944, Gender.FEMALE,
                "0912" + LAN + "1", "27 Nguyễn Huệ", true);
        long bnHai = tiepNhanNguoiBenh("Lê Văn Hùng", 1950, Gender.MALE,
                "0912" + LAN + "2", "14 Trần Phú", false);
        long bnBa = tiepNhanNguoiBenh("Phạm Thị Sen", 1938, Gender.FEMALE,
                "0912" + LAN + "3", "88 Lý Thường Kiệt", false);

        long khMot = quyTrinhDenKeHoach(bnMot, "ELDERLY_CARE",
                "Hỗ trợ sinh hoạt hằng ngày và theo dõi huyết áp.");
        long khHai = quyTrinhDenKeHoach(bnHai, "POST_SURGERY",
                "Chăm sóc sau mổ khớp háng, tập vận động nhẹ.");
        long khBa = quyTrinhDenKeHoach(bnBa, "BASIC_CARE",
                "Hỗ trợ vệ sinh cá nhân và ăn uống.");

        buoc("Sinh ca theo kế hoạch cho hai tuần tới");
        LocalDate tuMai = LocalDate.now().plusDays(1);
        sinhCa(khMot, tuMai, tuMai.plusDays(10), GIO_GOC, 4);
        sinhCa(khHai, tuMai, tuMai.plusDays(10), GIO_GOC + 5, 3);
        sinhCa(khBa, tuMai, tuMai.plusDays(6), GIO_GOC + 9, 2);

        buoc("Điều phối viên phân công ca cho điều dưỡng viên");
        int daGiao = 0;
        for (LocalDate d = tuMai; !d.isAfter(tuMai.plusDays(10)); d = d.plusDays(1)) {
            TestFixture.loginCoordinator();
            for (Shift s : scheduling.scheduleForDay(d, true)) {
                long ai = daGiao % 3 == 0 ? anId : daGiao % 3 == 1 ? binhId : cuongId;
                try {
                    scheduling.assign(s.shiftId, ai);
                    daGiao++;
                } catch (RuntimeException e) {

                }
            }
        }
        System.out.println("   đã phân công " + daGiao + " ca");

        buoc("Điều dưỡng viên nhận ca được giao");
        int daNhan = nhanCa("cg_an") + nhanCa("cg_binh") + nhanCa("cg_cuong");
        System.out.println("   đã nhận " + daNhan + " ca");

        buoc("Một ca diễn ra NGAY BÂY GIỜ, đi trọn vòng từ bấm bắt đầu tới bàn giao");
        thu(() -> caDangDienRa(khMot));

        buoc("Ca đã hoàn thành của tuần trước, làm căn cứ tính công và lập hoá đơn");
        LocalDate thuHaiTuanTruoc = LocalDate.now()
                .minusDays(LocalDate.now().getDayOfWeek().getValue() - 1L)
                .minusWeeks(1);
        String[] luanPhien = {"cg_an", "cg_binh", "cg_cuong"};
        for (int i = 0; i < 6; i++) {
            LocalDate ngay = thuHaiTuanTruoc.plusDays(i);

            caQuaKhu(khMot, bnMot, ngay, GIO_GOC, 4, new BigDecimal("110000"),
                    luanPhien[i % 3]);
            caQuaKhu(khHai, bnHai, ngay, GIO_GOC + 5, 3, new BigDecimal("100000"),
                    luanPhien[(i + 1) % 3]);
        }

        buoc("Tổng hợp bảng công của kỳ đã kết thúc");
        TestFixture.loginCoordinator();
        for (long ai : new long[]{anId, binhId, cuongId}) {
            final long cg = ai;
            thu(() -> System.out.println("   bảng công #"
                    + timesheets.generate(cg, thuHaiTuanTruoc, 1)));
        }

        buoc("Sự cố do điều dưỡng viên báo trong ca của mình, điều phối viên xử lý");
        thu(() -> voDongSuCo(bnMot));

        buoc("Lập và phát hành hoá đơn gửi gia đình");
        thu(() -> {

            TestFixture.loginCoordinator();
            long hd = invoices.create(bnMot, thuHaiTuanTruoc,
                    thuHaiTuanTruoc.plusDays(6), "Hoá đơn tuần " + thuHaiTuanTruoc);
            invoices.issue(hd);
            System.out.println("   hoá đơn #" + hd + " đã phát hành");
        });

        buoc("Đơn thuốc của người bệnh");
        keThuoc(bnMot, "Amlodipin", "5mg", "Mỗi sáng sau ăn");
        keThuoc(bnMot, "Metformin", "500mg", "Sáng và tối sau ăn");
        keThuoc(bnHai, "Paracetamol", "500mg", "Khi đau, cách nhau 6 giờ");

        buoc("Đơn xin nghỉ phép và việc duyệt đơn");
        thu(() -> donNghiPhep("cg_cuong"));

        buoc("Chợ ca trống: điều dưỡng viên xin nhận, điều phối viên duyệt");
        thu(() -> choCaTrong(binhId));

        buoc("Mẫu ghi chú chăm sóc dùng chung");
        TestFixture.loginCoordinator();
        taoMau("Bàn giao ca " + LAN,
                "Tình trạng người bệnh ổn định. Đã hoàn thành các việc theo kế hoạch. "
              + "Lưu ý ca sau: nhắc uống thuốc đúng giờ.");
        taoMau("Theo dõi huyết áp " + LAN,
                "Đo huyết áp hai lần trong ca, ghi lại cả hai kết quả. "
              + "Báo ngay nếu tâm thu vượt 160 hoặc dưới 90.");

        buoc("Người nhà đánh giá ca đã hoàn thành");
        thu(() -> danhGia(bnMot));

        buoc("Để lại việc ĐANG CHỜ trong hàng đợi của điều phối viên");
        thu(DuLieuMau::viecDangCho);

        buoc("Bổ sung dữ liệu con cho những người bệnh ĐẦU DANH SÁCH");
        thu(() -> loDauDanhSach(anId, binhId));

        buoc("Lịch rảnh của điều dưỡng viên");
        thu(DuLieuMau::lichRanh);

        buoc("Chừa lại một ca CHƯA nhận cho mỗi điều dưỡng viên");
        thu(() -> caChoXacNhan(khMot));

        buoc("Người nhà phải thấy ca sắp tới của người thân ĐẦU DANH SÁCH");
        thu(() -> caSapToiChoNguoiNha(anId, binhId, cuongId));

        buoc("MỌI tài khoản điều dưỡng viên đều phải có dữ liệu trên mọi màn");
        thu(() -> moiDieuDuongDeuCoDuLieu(anId, binhId, cuongId));

        buoc("Lấp nốt những màn vẫn còn trống");
        thu(() -> lapNotManConTrong(bnMot, anId, binhId, cuongId, false));

        System.out.println();
        System.out.println("Xong. Tóm tắt dữ liệu hiện có:");
        tomTat();
    }

    private static Shift caQuayDuoc(boolean caMoi) {
        List<Shift> homNay = execution.myShiftsToday();
        if (!caMoi) {
            return homNay.isEmpty() ? null : homNay.get(0);
        }
        LocalDateTime gio = LocalDateTime.now();
        for (Shift s : homNay) {
            if (s.status == ShiftStatus.IN_PROGRESS) {
                return s;
            }
            boolean chuaBatDau = s.status == ShiftStatus.ASSIGNED
                    || s.status == ShiftStatus.ACCEPTED;
            if (!chuaBatDau) {
                continue;
            }
            LocalDateTime som = s.startAt.minusMinutes(Rules.CHECK_IN_EARLIEST_MINUTES);
            LocalDateTime muon = s.startAt.plusMinutes(Rules.CHECK_IN_LATEST_MINUTES);
            if (!gio.isBefore(som) && !gio.isAfter(muon)) {
                return s;
            }
        }
        return null;
    }

    private static void lapNotManConTrong(long benhNhanId, long anId,
                                          long binhId, long cuongId,
                                          boolean caMoi) {
        String[] tk = {"cg_an", "cg_binh", "cg_cuong"};
        long[] id = {anId, binhId, cuongId};

        List<Long> keHoach = Tx.read(c -> Sql.query(c,
                "SELECT k.care_plan_id FROM care_plans k "
              + "WHERE k.care_plan_id IN ("
              + "  SELECT MAX(care_plan_id) FROM care_plans GROUP BY patient_id) "
              + "ORDER BY k.care_plan_id",
                rs -> rs.getLong(1)));

        java.time.LocalDateTime gocCa = java.time.LocalDateTime.now()
                .minusMinutes(30).withSecond(0).withNano(0);

        for (int i = 0; i < tk.length; i++) {
            TestFixture.loginAs("admin");
            if (!feedback.feedbackFor(id[i], 1).isEmpty()) {
                continue;
            }

            boolean xong = danhGiaCaDaCo(tk[i], id[i]);

            for (int k = 0; k < keHoach.size() && !xong; k++) {
                xong = caHoanThanh(tk[i], id[i],
                        keHoach.get((i + k) % keHoach.size()), gocCa);
            }
            if (!xong) {
                System.out.println("   " + tk[i]
                        + ": không xếp được ca hoàn thành nào (mọi kế hoạch đều vướng)");
            }
        }

        for (int i = 0; i < tk.length; i++) {
            final String t = tk[i];
            final long g = id[i];
            TestFixture.loginAs(t);
            Shift san = caQuayDuoc(caMoi);
            if (san != null) {
                if (san.status == ShiftStatus.IN_PROGRESS) {
                    System.out.println("   " + t + ": đang chăm sóc ca "
                            + san.startAt.toLocalTime() + " — quay được ngay");
                } else {
                    System.out.println("   " + t + ": đã có ca "
                            + san.startAt.toLocalTime()
                            + " — bấm bắt đầu được đến "
                            + san.startAt.plusMinutes(Rules.CHECK_IN_LATEST_MINUTES)
                                    .toLocalTime());
                }
                continue;
            }

            java.time.LocalDateTime bayGio = java.time.LocalDateTime.now()
                    .plusMinutes(5).withSecond(0).withNano(0);
            java.time.LocalDateTime dauNgay = bayGio
                    .plusMinutes((15 - bayGio.getMinute() % 15) % 15);
            java.time.LocalDateTime cuoiNgay = LocalDate.now().atTime(23, 59);
            if (java.time.Duration.between(dauNgay, cuoiNgay).toMinutes() < 20) {
                System.out.println("   " + t
                        + ": h\u00f4m nay kh\u00f4ng c\u00f2n khung gi\u1edd n\u00e0o");
                continue;
            }

            boolean co = false;

            for (java.time.LocalDateTime m = dauNgay;
                 !co && java.time.Duration.between(m, cuoiNgay).toMinutes() >= 20;
                 m = m.plusMinutes(45)) {
                final java.time.LocalDateTime bd = m;
                final long soPhut = Math.min(
                        60, java.time.Duration.between(bd, cuoiNgay).toMinutes());
                for (int k = 0; k < keHoach.size() && !co; k++) {
                    final long kh = keHoach.get((i + k) % keHoach.size());

                    capDuKyNang(g, kh);

                    if (!rangKhung(g, kh, bd, bd.plusMinutes(soPhut))) {
                        continue;
                    }
                    co = thuImLang(() -> {
                        TestFixture.loginCoordinator();
                        long caId = scheduling.createSingleShift(kh, bd,
                                bd.plusMinutes(soPhut),
                                "Ca trong ng\u00e0y, \u0111i\u1ec1u ph\u1ed1i vi\u00ean x\u1ebfp b\u1ed5 sung.");
                        scheduling.assign(caId, g);
                        TestFixture.loginAs(t);
                        execution.acceptShift(caId);

                        System.out.println("   " + t
                                + ": ca h\u00f4m nay l\u00fac " + bd.toLocalTime()
                                + " \u2014 b\u1ea5m b\u1eaft \u0111\u1ea7u \u0111\u01b0\u1ee3c t\u1eeb "
                                + bd.minusMinutes(Rules.CHECK_IN_EARLIEST_MINUTES)
                                        .toLocalTime()
                                + " \u0111\u1ebfn "
                                + bd.plusMinutes(Rules.CHECK_IN_LATEST_MINUTES)
                                        .toLocalTime());
                    });
                }
            }
            if (!co) {
                System.out.println("   " + t + ": kh\u00f4ng c\u00f2n khung gi\u1edd n\u00e0o"
                        + " trong ng\u00e0y x\u1ebfp \u0111\u01b0\u1ee3c ca");
            }
        }

        if (!coCanhBaoChiSo()) {
            for (int i = 0; i < tk.length; i++) {
                final String t = tk[i];
                TestFixture.loginAs(t);
                List<Shift> homNay = execution.myShiftsToday();
                if (homNay.isEmpty()) {
                    continue;
                }
                final long caId = homNay.get(0).shiftId;
                boolean ok = thuCoKetQua(() -> {
                    TestFixture.loginAs(t);
                    execution.checkIn(caId);
                    for (com.example.appchamsocbenhnhan.data.model.TaskRecord v
                            : execution.tasksOf(caId)) {
                        if (v.mandatory && !v.done) {
                            execution.setTaskDone(caId, v.taskRecordId, true, null);
                        }
                    }
                    execution.completeShift(caId, ConditionCode.WORSE, 195, 110, 92,
                            new BigDecimal("37.2"),
                            "Huyết áp cao hơn thường ngày, đã báo điều phối viên.");
                    System.out.println("   " + t
                            + ": ca #" + caId + " kết thúc với huyết áp cao");
                });
                if (ok) {
                    break;
                }
            }
        }

        for (int i = 0; i < tk.length; i++) {
            final String t = tk[i];
            final long g = id[i];
            TestFixture.loginAs(t);
            if (!execution.myShiftsByStatus(java.util.Collections.singletonList(
                    com.example.appchamsocbenhnhan.domain.model.ShiftStatus.ASSIGNED), 1)
                    .isEmpty()) {
                continue;
            }
            for (int k = 0; k < keHoach.size(); k++) {
                final long kh = keHoach.get((i + k) % keHoach.size());
                final int lech = 3 + i;
                boolean ok = thuCoKetQua(() -> {
                    TestFixture.loginCoordinator();
                    long caId = scheduling.createSingleShift(kh,
                            LocalDate.now().plusDays(lech).atTime(15, 0),
                            LocalDate.now().plusDays(lech).atTime(18, 0),
                            "Ca chờ điều dưỡng viên xác nhận.");
                    scheduling.assign(caId, g);
                });
                if (ok) {
                    System.out.println("   " + t + ": có một ca đang chờ xác nhận");
                    break;
                }
            }
        }

        TestFixture.loginCoordinator();
        if (requests.list(RequestStatus.PENDING, 1).isEmpty()) {
            thu(() -> {
                TestFixture.loginCoordinator();
                int loai = Tx.read(c -> (int) Sql.queryLong(c,
                        "SELECT service_type_id FROM service_types "
                      + "WHERE service_code = 'BASIC_CARE'"));
                requests.create(benhNhanId, loai, LocalDate.now().plusDays(14),
                        LocalDate.now().plusDays(44), new BigDecimal("3.0"),
                        new BigDecimal("90000"),
                        "Gia đình đề nghị thêm ca buổi chiều, chờ duyệt.");
                System.out.println("   một yêu cầu dịch vụ đang chờ duyệt");
            });
        }
    }

    private static boolean caHoanThanh(String tenDangNhap, long caregiverId,
                                       long carePlanId,
                                       java.time.LocalDateTime batDau) {
        return thuCoKetQua(() -> {
            TestFixture.loginCoordinator();
            long caId = scheduling.createSingleShift(carePlanId, batDau,
                    batDau.plusHours(1), "Ca mẫu, kết thúc sớm hơn lịch.");
            scheduling.assign(caId, caregiverId);

            TestFixture.loginAs(tenDangNhap);
            execution.acceptShift(caId);
            execution.checkIn(caId);

            for (com.example.appchamsocbenhnhan.data.model.TaskRecord v : execution.tasksOf(caId)) {
                if (v.mandatory && !v.done) {
                    execution.setTaskDone(caId, v.taskRecordId, true, null);
                }
            }

            execution.completeShift(caId, ConditionCode.WORSE, 195, 110, 92,
                    new BigDecimal("37.2"),
                    "Huyết áp cao hơn thường ngày, đã báo điều phối viên.");

            lienKetNguoiNha(carePlanId);

            TestFixture.loginAs("nn_hoa");
            feedback.submit(caId, 4,
                    "Người chăm sóc tận tình, có báo lại tình hình cho gia đình.");
            System.out.println("   " + tenDangNhap
                    + ": ca hôm nay đã hoàn thành, kèm đánh giá của gia đình");
        });
    }

    private static void lienKetNguoiNha(long carePlanId) {
        TestFixture.loginCoordinator();
        long benhNhanId = Tx.read(c -> Sql.queryLong(c,
                "SELECT patient_id FROM care_plans WHERE care_plan_id = ?", carePlanId));
        long nguoiNha = Tx.read(c -> Sql.queryLong(c,
                "SELECT user_id FROM users WHERE username = 'nn_hoa'"));

        for (PatientContact k : patients.contacts(benhNhanId)) {
            if (k.userId != null && k.userId == nguoiNha && k.canViewCare) {
                return;
            }
        }
        PatientContact k = new PatientContact();
        k.patientId = benhNhanId;
        k.userId = nguoiNha;
        k.fullName = "Nguyễn Thị Hoa";
        k.relationship = Relationship.DAUGHTER;
        k.phone = "0900000021";
        k.isPrimary = false;
        k.canViewCare = true;
        patients.saveContact(k);
    }

    private static boolean danhGiaCaDaCo(String tenDangNhap, long caregiverId) {
        Long caId = Tx.read(c -> Sql.queryOne(c,
                "SELECT TOP (1) s.shift_id FROM shifts s "
              + "JOIN shift_assignments a ON a.shift_id = s.shift_id AND a.is_active = 1 "
              + "WHERE a.caregiver_id = ? AND s.status = 'COMPLETED' "
              + "ORDER BY s.start_datetime DESC",
                rs -> rs.getLong(1), caregiverId));
        if (caId == null) {
            return false;
        }
        final long ca = caId;
        return thuCoKetQua(() -> {
            long kh = Tx.read(c -> Sql.queryLong(c,
                    "SELECT care_plan_id FROM shifts WHERE shift_id = ?", ca));
            lienKetNguoiNha(kh);
            TestFixture.loginAs("nn_hoa");
            feedback.submit(ca, 5, "Người chăm sóc đúng giờ, gia đình rất yên tâm.");
            System.out.println("   " + tenDangNhap
                    + ": gia đình đã đánh giá ca #" + ca);
        });
    }

    private static boolean coCanhBaoChiSo() {
        TestFixture.loginCoordinator();
        return !new com.example.appchamsocbenhnhan.domain.service.VitalTrendService()
                .scanAll().isEmpty();
    }

    private static void capDuKyNang(long caregiverId, long carePlanId) {
        List<Integer> doi = Tx.read(c -> Sql.query(c,
                "SELECT r.skill_id FROM service_type_required_skills r "
              + "JOIN service_requests q ON q.service_type_id = r.service_type_id "
              + "JOIN care_plans k ON k.request_id = q.request_id "
              + "WHERE k.care_plan_id = ?",
                rs -> rs.getInt(1), carePlanId));
        if (doi.isEmpty()) {
            return;
        }
        TestFixture.loginAs("admin");
        for (int kn : doi) {
            thu(() -> caregivers.setSkill(caregiverId, kn, true, Proficiency.INTERMEDIATE));
        }
    }

    private static void lapChoDieuDuong(long anId, long binhId, long cuongId) {
        String[] tk = {"cg_an", "cg_binh", "cg_cuong"};
        long[] id = {anId, binhId, cuongId};

        List<Long> keHoach = Tx.read(c -> Sql.query(c,
                "SELECT k.care_plan_id FROM care_plans k "
              + "WHERE k.care_plan_id IN ("
              + "  SELECT MAX(care_plan_id) FROM care_plans GROUP BY patient_id) "
              + "ORDER BY k.care_plan_id",
                rs -> rs.getLong(1)));

        for (int i = 0; i < tk.length; i++) {
            final String t = tk[i];
            final long g = id[i];

            boolean daCo = Tx.read(c -> Sql.exists(c,
                    "SELECT 1 FROM shift_assignments WHERE caregiver_id = ? "
                  + "AND status = 'PENDING' AND is_active = 1", g));
            if (!daCo) {

                LocalDateTime bd = LocalDate.now().plusDays(1).atTime(9, 0);
                boolean xong = false;
                for (int k = 0; k < keHoach.size() && !xong; k++) {
                    final long kh = keHoach.get((i + k) % keHoach.size());
                    final LocalDateTime batDau = bd.plusMinutes(90L * k);
                    capDuKyNang(g, kh);
                    if (!rangKhung(g, kh, batDau, batDau.plusMinutes(60))) {
                        continue;
                    }
                    xong = thuImLang(() -> {
                        TestFixture.loginCoordinator();
                        long caId = scheduling.createSingleShift(kh, batDau,
                                batDau.plusMinutes(60),
                                "Ca chờ xác nhận, dùng để "
                              + "demo bước nhận ca.");
                        scheduling.assign(caId, g);
                        System.out.println("   " + t + ": thêm ca CHỜ "
                                + "XÁC NHẬN " + batDau.toLocalDate()
                                + " " + batDau.toLocalTime());
                    });
                }
                if (!xong) {
                    System.out.println("   " + t + ": không xếp "
                            + "được ca chờ xác nhận");
                }
            }

            Long caXong = Tx.read(c -> Sql.queryOne(c,
                    "SELECT TOP (1) s.shift_id FROM shifts s "
                  + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
                  + " AND a.status <> 'REPLACED' "
                  + "WHERE a.caregiver_id = ? AND s.status = 'COMPLETED' "
                  + " AND NOT EXISTS (SELECT 1 FROM shift_handovers h "
                  + "   WHERE h.from_shift_id = s.shift_id) "
                  + "ORDER BY s.start_datetime DESC",
                    rs -> rs.getLong(1), g));
            if (caXong != null) {
                final long ca = caXong;
                boolean ok = thuImLang(() -> {
                    TestFixture.loginAs(t);
                    execution.createHandover(ca,
                            "Đã làm xong phần vệ sinh "
                          + "và ăn uống. Người bệnh "
                          + "ngủ kém, ca sau chú ý theo "
                          + "dõi giấc ngủ và nhắc "
                          + "uống đủ nước.");
                });
                if (ok) {
                    System.out.println("   " + t + ": thêm phiếu "
                            + "bàn giao cho ca " + ca);
                }
            }

            boolean coSuCo = Tx.read(c -> Sql.exists(c,
                    "SELECT 1 FROM incidents i JOIN users u ON u.user_id = i.reported_by "
                  + "WHERE u.username = ?", t));
            if (!coSuCo) {
                Long caBao = Tx.read(c -> Sql.queryOne(c,
                        "SELECT TOP (1) s.shift_id FROM shifts s "
                      + "JOIN shift_assignments a ON a.shift_id = s.shift_id "
                      + " AND a.status <> 'REPLACED' "
                      + "WHERE a.caregiver_id = ? AND s.status = 'COMPLETED' "
                      + "ORDER BY s.start_datetime DESC",
                        rs -> rs.getLong(1), g));
                if (caBao != null) {
                    final long ca = caBao;
                    boolean ok = thuImLang(() -> {
                        TestFixture.loginAs(t);
                        Shift s = execution.myShiftDetail(ca);
                        incidents.report(s.patientId, ca, IncidentType.FALL,
                                Severity.LOW, s.startAt.plusMinutes(20),
                                "Người bệnh trượt chân "
                              + "ở cửa phòng tắm, đã "
                              + "đỡ dậy ngay, không chảy "
                              + "máu, không sưng. Đã "
                              + "đặt thêm thảm chống "
                              + "trượt.");
                    });
                    if (ok) {
                        System.out.println("   " + t + ": thêm sự "
                                + "cố do chính họ báo");
                    }
                }
            }
        }
    }

    private static boolean rangKhung(long caregiverId, long carePlanId,
                                     LocalDateTime tu, LocalDateTime den) {
        return Tx.read(c -> {
            boolean nguoiBan = Sql.exists(c,
                    "SELECT 1 FROM shift_assignments WHERE caregiver_id = ? "
                  + "AND is_active = 1 AND start_datetime < ? AND ? < end_datetime",
                    caregiverId, den, tu);
            if (nguoiBan) {
                return false;
            }
            Long bn = Sql.queryOne(c,
                    "SELECT patient_id FROM care_plans WHERE care_plan_id = ?",
                    rs -> rs.getLong(1), carePlanId);
            if (bn == null) {
                return false;
            }
            return !Sql.exists(c,
                    "SELECT 1 FROM shifts WHERE patient_id = ? "
                  + "AND status <> 'CANCELLED' "
                  + "AND start_datetime < ? AND ? < end_datetime",
                    bn, den, tu);
        });
    }

    private static boolean thuImLang(Runnable viec) {
        try {
            viec.run();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean thuCoKetQua(Runnable viec) {
        try {
            viec.run();
            return true;
        } catch (RuntimeException e) {
            System.out.println("   bỏ qua: " + e.getMessage());
            return false;
        }
    }

    private static void caSapToiChoNguoiNha(long anId, long binhId, long cuongId) {
        TestFixture.loginCoordinator();

        List<Long> dau = Tx.read(c -> Sql.query(c,
                "SELECT TOP (3) p.patient_id FROM patients p "
              + "JOIN patient_contacts pc ON pc.patient_id = p.patient_id "
              + "JOIN users u ON u.user_id = pc.user_id "
              + "WHERE u.username = 'nn_hoa' AND pc.can_view_care = 1 "
              + "  AND p.status = 'ACTIVE' "
              + "ORDER BY p.full_name",
                rs -> rs.getLong(1)));

        LocalDate tuMai = LocalDate.now().plusDays(1);
        long[] nguoi = {anId, binhId, cuongId};
        int i = 0, them = 0;
        for (long bn : dau) {
            TestFixture.loginCoordinator();

            long daCo = Tx.read(c -> Sql.queryLong(c,
                    "SELECT COUNT(*) FROM shifts WHERE patient_id = ? "
                  + "AND start_datetime >= SYSDATETIME() AND status <> 'CANCELLED'", bn));
            if (daCo > 0) {
                continue;
            }
            long kh = quyTrinhDenKeHoach(bn, "ELDERLY_CARE",
                    "Hỗ trợ sinh hoạt hằng ngày, gia đình theo dõi qua ứng dụng.");

            int batDau = Math.min(GIO_GOC + 12, 20);
            sinhCa(kh, tuMai, tuMai.plusDays(6), batDau, 2);

            TestFixture.loginCoordinator();
            for (LocalDate d = tuMai; !d.isAfter(tuMai.plusDays(6)); d = d.plusDays(1)) {
                for (Shift s : scheduling.scheduleForDay(d, true)) {
                    if (s.patientId != bn) {
                        continue;
                    }
                    try {
                        scheduling.assign(s.shiftId, nguoi[i % nguoi.length]);
                        i++;
                    } catch (RuntimeException e) {

                    }
                }
            }
            them++;
            System.out.println("   hồ sơ #" + bn + " đã có ca sắp tới");
        }
        if (them == 0) {
            System.out.println("   ba hồ sơ đầu danh sách đều đã có ca sắp tới");
        }
    }

    private static void moiDieuDuongDeuCoDuLieu(long anId, long binhId, long cuongId) {
        String[] tk = {"cg_an", "cg_binh", "cg_cuong"};
        long[] id = {anId, binhId, cuongId};

        List<Integer> kyNang = Tx.read(c -> Sql.query(c,
                "SELECT r.skill_id FROM service_type_required_skills r "
              + "JOIN service_types t ON t.service_type_id = r.service_type_id "
              + "WHERE t.service_code = 'ELDERLY_CARE'",
                rs -> rs.getInt(1)));
        for (long g : id) {
            TestFixture.loginAs("admin");
            for (int k : kyNang) {
                thu(() -> caregivers.setSkill(g, k, true, Proficiency.INTERMEDIATE));
            }
        }

        for (long g : id) {
            TestFixture.loginAs("admin");
            if (!caregivers.certificatesOf(g).isEmpty()) {
                continue;
            }
            thu(() -> {
                Certificate t = new Certificate();
                t.caregiverId = g;
                t.certificateName = "Chứng chỉ chăm sóc người cao tuổi";
                t.issuedBy = "Trung tâm đào tạo điều dưỡng";
                t.issueDate = LocalDate.now().minusYears(1);
                t.expiryDate = LocalDate.now().plusYears(2);
                caregivers.addCertificate(t);
            });
        }

        for (String t : tk) {
            TestFixture.loginAs(t);
            if (leaves.myRequests(1).isEmpty()) {
                thu(() -> donNghiPhep(t));
            }
        }

        for (int i = 0; i < tk.length; i++) {
            final long g = id[i];
            final String t = tk[i];
            TestFixture.loginAs(t);
            if (!execution.myShiftsToday().isEmpty()) {
                continue;
            }
            TestFixture.loginCoordinator();
            for (Shift s : scheduling.scheduleForDay(LocalDate.now(), true)) {
                try {
                    scheduling.assign(s.shiftId, g);
                    break;
                } catch (RuntimeException e) {

                }
            }
            thu(() -> nhanCa(t));
        }

        for (String t : tk) {
            TestFixture.loginAs(t);
            if (!market.myClaims(1).isEmpty()) {
                continue;
            }
            List<OpenShift> trong = market.openShiftsForMe(10);
            if (trong.isEmpty()) {
                System.out.println("   " + t + ": không còn ca trống phù hợp để xin nhận");
                continue;
            }
            final long caId = trong.get(0).shiftId;
            thu(() -> market.claim(caId, "Khung giờ này tôi rảnh, xin nhận ca."));
        }

        for (int i = 0; i < tk.length; i++) {
            TestFixture.loginAs(tk[i]);
            System.out.printf("   %-9s ca hôm nay %d · chợ ca trống %d · đơn %d · nghỉ phép %d · chứng chỉ %d%n",
                    tk[i], execution.myShiftsToday().size(), market.openShiftsForMe(50).size(),
                    market.myClaims(50).size(), leaves.myRequests(50).size(),
                    caregiversCertCount(id[i]));
        }
    }

    private static int caregiversCertCount(long caregiverId) {
        TestFixture.loginAs("admin");
        return caregivers.certificatesOf(caregiverId).size();
    }

    private static void thu(Runnable viec) {
        try {
            viec.run();
        } catch (RuntimeException e) {
            System.out.println("   bỏ qua: " + e.getMessage());
        }
    }

    private static void buoc(String ten) {
        System.out.println(++buoc + ". " + ten);
    }

    private static long tiepNhanNguoiBenh(String ten, int namSinh, Gender gioi,
                                          String dienThoai, String diaChi,
                                          boolean lienKetNguoiNha) {
        buoc("Tiếp nhận người bệnh " + ten);
        TestFixture.loginCoordinator();

        Patient p = new Patient();
        p.fullName = ten;
        p.dateOfBirth = LocalDate.of(namSinh, 5, 12);
        p.gender = gioi;
        p.phone = dienThoai;
        p.addressLine = diaChi;
        p.districtId = 1;
        p.status = EntityStatus.ACTIVE;
        long id = patients.create(p);

        PatientContact k = new PatientContact();
        k.patientId = id;
        k.fullName = "Người nhà của " + ten;
        k.relationship = Relationship.DAUGHTER;
        k.phone = "0988" + LAN + (lienKetNguoiNha ? "1" : "2");
        k.isPrimary = true;
        k.canViewCare = true;
        patients.saveContact(k);

        if (lienKetNguoiNha) {

            TestFixture.ensureFamilyLink(id);
        }

        List<AdlDomain> bang = assessments.blankSheet();
        for (int i = 0; i < bang.size(); i++) {
            bang.get(i).level = i % 3 == 0 ? AdlLevel.NEEDS_ASSISTANCE
                    : i % 3 == 1 ? AdlLevel.INDEPENDENT : AdlLevel.DEPENDENT;
            bang.get(i).note = "Ghi nhận khi tiếp nhận";
        }
        assessments.save(id, bang, "Đánh giá nhu cầu lúc tiếp nhận " + ten);
        return id;
    }

    private static long quyTrinhDenKeHoach(long patientId, String maDichVu, String mucTieu) {
        buoc("Yêu cầu dịch vụ và kế hoạch chăm sóc cho người bệnh #" + patientId);
        TestFixture.loginCoordinator();

        int loaiDv = (int) (long) Tx.read(c -> Sql.queryLong(c,
                "SELECT service_type_id FROM service_types WHERE service_code = ?", maDichVu));

        long yc = requests.create(patientId, loaiDv, LocalDate.now(),
                LocalDate.now().plusMonths(3), new BigDecimal("4"),
                new BigDecimal("110000"), "Gia đình đề nghị hỗ trợ thường xuyên.");
        requests.changeStatus(yc, RequestStatus.APPROVED,
                "Đã thống nhất giá và lịch với gia đình.");

        return requests.createCarePlan(yc, LocalDate.now(),
                LocalDate.now().plusMonths(3), mucTieu,
                java.util.Arrays.asList(
                        viec("Hỗ trợ vệ sinh cá nhân", true, 1),
                        viec("Đo và ghi chỉ số sinh tồn", true, 2),
                        viec("Nhắc uống thuốc đúng giờ", true, 3),
                        viec("Trò chuyện và theo dõi tinh thần", false, 4)));
    }

    private static com.example.appchamsocbenhnhan.data.model.PlanTask viec(
            String ten, boolean batBuoc, int thuTu) {
        com.example.appchamsocbenhnhan.data.model.PlanTask t =
                new com.example.appchamsocbenhnhan.data.model.PlanTask();
        t.taskName = ten;
        t.mandatory = batBuoc;
        t.displayOrder = thuTu;
        return t;
    }

    private static void sinhCa(long carePlanId, LocalDate tu, LocalDate den,
                               int gioBatDau, int soGio) {
        TestFixture.loginCoordinator();
        SchedulingService.BulkResult r = scheduling.generateShifts(carePlanId, tu, den,
                java.util.EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                java.time.LocalTime.of(gioBatDau, 0),
                java.time.LocalTime.of(gioBatDau + soGio, 0), null);
        System.out.println("   kế hoạch #" + carePlanId + ": tạo " + r.created + " ca");
    }

    private static int nhanCa(String tenDangNhap) {
        TestFixture.loginAs(tenDangNhap);
        int n = 0;
        for (Shift s : execution.myShiftsByStatus(
                java.util.Collections.singletonList(
                        com.example.appchamsocbenhnhan.domain.model.ShiftStatus.ASSIGNED), 20)) {
            try {
                execution.acceptShift(s.shiftId);
                n++;
            } catch (RuntimeException ignored) {

            }
        }
        return n;
    }

    private static void caDangDienRa(long carePlanId) {
        TestFixture.loginCoordinator();
        LocalDateTime batDau = LocalDateTime.now().minusMinutes(20).withSecond(0).withNano(0);
        long caId = scheduling.createSingleShift(carePlanId, batDau, batDau.plusHours(3),
                "Ca mẫu đang diễn ra");

        String[] ten = {"cg_an", "cg_binh", "cg_cuong"};
        String nguoiNhan = null;
        for (String t : ten) {
            try {
                scheduling.assign(caId, TestFixture.caregiverIdOf(t));
                nguoiNhan = t;
                break;
            } catch (RuntimeException e) {

            }
        }
        if (nguoiNhan == null) {
            System.out.println("   cả ba điều dưỡng viên đều bận khung giờ này, "
                    + "ca #" + caId + " để trống");
            return;
        }

        TestFixture.loginAs(nguoiNhan);
        try {
            execution.acceptShift(caId);
            execution.checkIn(caId);
        } catch (RuntimeException e) {

            System.out.println("   ca #" + caId + " đã giao cho " + nguoiNhan
                    + " nhưng chưa bấm bắt đầu được: " + e.getMessage());
            return;
        }
        List<com.example.appchamsocbenhnhan.data.model.TaskRecord> viec =
                execution.tasksOf(caId);
        for (int i = 0; i < viec.size() && i < 2; i++) {
            execution.setTaskDone(caId, viec.get(i).taskRecordId, true,
                    "Đã làm xong lúc " + java.time.LocalTime.now().withSecond(0).withNano(0));
        }
        System.out.println("   ca #" + caId + " do " + nguoiNhan + " đang thực hiện, đã tích "
                + Math.min(2, viec.size()) + "/" + viec.size() + " việc");
    }

    private static void caQuaKhu(long carePlanId, long patientId,
                                 LocalDate ngay, int gio, int soGio, BigDecimal donGia) {
        caQuaKhu(carePlanId, patientId, ngay, gio, soGio, donGia, null);
    }

    private static void caQuaKhu(long carePlanId, long patientId,
                                 LocalDate ngay, int gio, int soGio, BigDecimal donGia,
                                 String uuTien) {
        LocalDateTime start = ngay.atTime(gio, 0);
        LocalDateTime end = start.plusHours(soGio);

        List<String> thuTu = new ArrayList<>();
        if (uuTien != null) {
            thuTu.add(uuTien);
        }
        for (String t : new String[]{"cg_an", "cg_binh", "cg_cuong"}) {
            if (!t.equals(uuTien)) {
                thuTu.add(t);
            }
        }
        Tx.writeVoid(c -> {
            long dpv = Sql.queryLong(c,
                    "SELECT user_id FROM users WHERE username = 'dieuphoi1'");

            Long caregiverId = null;
            for (String t : thuTu) {
                long id = Sql.queryLong(c,
                        "SELECT g.caregiver_id FROM caregivers g JOIN users u "
                      + "ON u.user_id = g.user_id WHERE u.username = ?", t);
                boolean ban = Sql.exists(c,
                        "SELECT 1 FROM shift_assignments WHERE caregiver_id = ? "
                      + "AND is_active = 1 AND start_datetime < ? AND ? < end_datetime",
                        id, end, start);
                if (!ban) {
                    caregiverId = id;
                    break;
                }
            }
            if (caregiverId == null) {
                return;
            }
            long caId = Sql.insert(c,
                    "INSERT INTO shifts (care_plan_id, patient_id, start_datetime, "
                  + "end_datetime, status, created_by) VALUES (?, ?, ?, ?, 'CREATED', ?)",
                    carePlanId, patientId, start, end, dpv);
            long pcId = Sql.insert(c,
                    "INSERT INTO shift_assignments (shift_id, caregiver_id, assigned_by, "
                  + "agreed_rate, status, responded_at, is_active, start_datetime, "
                  + "end_datetime) VALUES (?, ?, ?, ?, 'ACCEPTED', SYSDATETIME(), 1, ?, ?)",
                    caId, caregiverId, dpv, donGia, start, end);
            Sql.update(c,
                    "INSERT INTO shift_executions (shift_id, assignment_id, check_in_at, "
                  + "check_out_at) VALUES (?, ?, ?, ?)", caId, pcId, start, end);
            Sql.update(c,
                    "INSERT INTO care_records (shift_id, caregiver_id, patient_id, "
                  + "condition_code, systolic_bp, diastolic_bp, pulse, note, recorded_at) "
                  + "VALUES (?, ?, ?, 'STABLE', 128, 80, 76, "
                  + "N'Người bệnh ổn định, ăn uống bình thường.', ?)",
                    caId, caregiverId, patientId, end);
            Sql.update(c, "UPDATE shifts SET status = 'COMPLETED' WHERE shift_id = ?", caId);
        });
    }

    private static void voDongSuCo(long patientId) {

        long[] caVaNguoi = Tx.read(c -> {
            Long caId = Sql.queryOne(c,
                    "SELECT TOP (1) s.shift_id FROM shifts s "
                  + "WHERE s.patient_id = ? AND s.status = 'COMPLETED' "
                  + "ORDER BY s.start_datetime DESC", rs -> rs.getLong(1), patientId);
            if (caId == null) {
                return null;
            }
            long uid = Sql.queryLong(c,
                    "SELECT TOP (1) u.user_id FROM shift_assignments a "
                  + "JOIN caregivers g ON g.caregiver_id = a.caregiver_id "
                  + "JOIN users u ON u.user_id = g.user_id "
                  + "WHERE a.shift_id = ? AND a.is_active = 1", caId);
            return new long[]{caId, uid};
        });
        if (caVaNguoi == null) {
            System.out.println("   chưa có ca hoàn thành nào để gắn sự cố");
            return;
        }
        String tenDangNhap = Tx.read(c -> Sql.queryOne(c,
                "SELECT username FROM users WHERE user_id = ?",
                rs -> rs.getString(1), caVaNguoi[1]));

        TestFixture.loginAs(tenDangNhap);
        long sc = incidents.report(patientId, caVaNguoi[0], IncidentType.FALL,
                Severity.MEDIUM, LocalDateTime.now().minusHours(2),
                "Người bệnh trượt chân ở nhà tắm, không chấn thương rõ rệt. "
              + "Đã đỡ dậy và theo dõi hết ca.");

        TestFixture.loginCoordinator();
        incidents.takeOwnership(sc);
        incidents.changeStatus(sc, IncidentStatus.RESOLVED,
                "Đã liên hệ gia đình, thống nhất lắp thanh vịn trong nhà tắm.");

        TestFixture.loginAs(tenDangNhap);
        incidents.report(patientId, caVaNguoi[0], IncidentType.MISSED_MEDICATION,
                Severity.LOW, LocalDateTime.now().minusHours(5),
                "Người bệnh quên uống thuốc buổi sáng, đã nhắc và ghi nhận lại.");
        System.out.println("   hai sự cố gắn vào ca #" + caVaNguoi[0]
                + " do " + tenDangNhap + " phụ trách: một đã kết luận, một còn đang mở");
    }

    private static void keThuoc(long patientId, String ten, String lieu, String huongDan) {
        TestFixture.loginCoordinator();
        Medication m = new Medication();
        m.patientId = patientId;
        m.drugName = ten;
        m.dose = lieu;
        m.route = MedicationRoute.ORAL;
        m.frequency = huongDan;
        m.instruction = "Theo đơn của bác sĩ điều trị.";
        m.prescribedBy = "BS. Nguyễn Văn Khoa";
        m.startDate = LocalDate.now().minusDays(7);
        medications.create(m);
    }

    private static void donNghiPhep(String tenDangNhap) {
        TestFixture.loginAs(tenDangNhap);

        int lech = 20 + (int) (Long.parseLong(LAN) % 30);
        long don = leaves.request(LocalDate.now().plusDays(lech),
                LocalDate.now().plusDays(lech + 2L),
                LeaveType.ANNUAL, "Về quê giỗ họ, đã báo trước ba tuần.");
        TestFixture.loginCoordinator();
        leaves.decide(don, LeaveStatus.APPROVED, "Đã sắp người thay cho ba ngày này.");

        TestFixture.loginAs(tenDangNhap);
        leaves.request(LocalDate.now().plusDays(lech + 20L),
                LocalDate.now().plusDays(lech + 21L),
                LeaveType.PERSONAL, "Việc gia đình.");
        System.out.println("   một đơn đã duyệt, một đơn đang chờ");
    }

    private static void choCaTrong(long caregiverId) {
        TestFixture.loginCoordinator();
        List<Shift> trong = scheduling.scheduleForDay(LocalDate.now().plusDays(3), true);
        if (trong.isEmpty()) {
            System.out.println("   không còn ca trống để dựng tình huống này");
            return;
        }
        long caId = trong.get(0).shiftId;

        Long don = null;
        String nguoiXin = null;
        for (String t : new String[]{"cg_an", "cg_binh", "cg_cuong"}) {
            TestFixture.loginAs(t);
            try {
                don = market.claim(caId, "Hôm đó tôi rảnh cả ngày, xin nhận ca này.");
                nguoiXin = t;
                break;
            } catch (RuntimeException e) {

            }
        }
        if (don == null) {
            System.out.println("   không ai đủ điều kiện nhận ca trống #" + caId);
            return;
        }
        TestFixture.loginCoordinator();
        market.approve(don, "Đồng ý, đã kiểm tra lịch và kỹ năng.");
        System.out.println("   ca #" + caId + " đã giao cho " + nguoiXin
                + " qua chợ ca trống");
    }

    private static void taoMau(String tieuDe, String noiDung) {
        try {
            templates.create(null, tieuDe, noiDung);
        } catch (RuntimeException ignored) {

        }
    }

    private static void danhGia(long patientId) {
        Long caId = Tx.read(c -> Sql.queryOne(c,
                "SELECT TOP (1) s.shift_id FROM shifts s "
              + "WHERE s.patient_id = ? AND s.status = 'COMPLETED' "
              + "ORDER BY s.start_datetime DESC",
                rs -> rs.getLong(1), patientId));
        if (caId == null) {
            System.out.println("   chưa có ca hoàn thành nào để đánh giá");
            return;
        }
        TestFixture.ensureFamilyLink(patientId);
        TestFixture.loginAs("nn_hoa");
        try {
            feedback.submit(caId, 5,
                    "Người chăm sóc đến đúng giờ, làm việc cẩn thận, mẹ tôi quý lắm.");
            System.out.println("   đã gửi đánh giá cho ca #" + caId);
        } catch (RuntimeException e) {
            System.out.println("   không gửi được đánh giá: " + e.getMessage());
        }
    }

    private static void viecDangCho() {

        boolean coDonNghi = Tx.read(c -> Sql.exists(c,
                "SELECT 1 FROM leave_requests WHERE status = 'PENDING'"));
        if (!coDonNghi) {
            for (String t : new String[]{"cg_an", "cg_binh", "cg_cuong"}) {
                TestFixture.loginAs(t);
                try {
                    leaves.request(LocalDate.now().plusDays(60 + (long) buoc),
                            LocalDate.now().plusDays(61 + (long) buoc),
                            LeaveType.PERSONAL, "Có việc riêng, xin nghỉ một ngày.");
                    System.out.println("   " + t + " đã nộp đơn nghỉ phép, đang chờ duyệt");
                    break;
                } catch (RuntimeException e) {

                }
            }
        }

        boolean coDonCa = Tx.read(c -> Sql.exists(c,
                "SELECT 1 FROM shift_claims WHERE status = 'PENDING'"));
        if (!coDonCa) {
            for (String t : new String[]{"cg_an", "cg_binh", "cg_cuong"}) {
                TestFixture.loginAs(t);
                List<com.example.appchamsocbenhnhan.data.model.OpenShift> ds =
                        market.openShiftsForMe(10);
                if (ds.isEmpty()) {
                    continue;
                }
                try {
                    market.claim(ds.get(0).shiftId, "Tôi rảnh hôm đó, xin nhận ca này.");
                    System.out.println("   " + t + " đã xin nhận ca #" + ds.get(0).shiftId
                            + ", đang chờ duyệt");
                    break;
                } catch (RuntimeException e) {

                }
            }
        }
    }

    private static void loDauDanhSach(long anId, long binhId) {
        TestFixture.loginCoordinator();
        List<Patient> ds = patients.search(null, EntityStatus.ACTIVE);
        int lam = 0;
        for (Patient p : ds) {
            if (lam >= 5) {
                break;
            }
            long id = p.patientId;

            thu(() -> prefs.set(id, anId, PreferenceKind.PREFERRED,
                    "Người bệnh quen và hợp tác tốt với người này."));
            thu(() -> prefs.set(id, binhId, PreferenceKind.BLOCKED,
                    "Gia đình đề nghị đổi người sau lần trao đổi chưa hợp ý."));

            if (medications.activeFor(id).isEmpty()) {
                thu(() -> keThuoc(id, "Amlodipin", "5mg", "Mỗi sáng sau ăn"));
            }

            if (incidents.forPatient(id, 1).isEmpty()) {
                thu(() -> incidents.report(id, null, IncidentType.DIZZINESS,
                        Severity.LOW, LocalDateTime.now().minusDays(1),
                        "Gia đình báo người bệnh choáng nhẹ khi đứng dậy buổi sáng."));
            }

            if (invoices.forPatient(id, 1).isEmpty()) {
                thu(() -> {
                    long hd = invoices.create(id, LocalDate.now().minusDays(30),
                            LocalDate.now().minusDays(1), "Hoá đơn tháng");
                    invoices.addManualLine(hd, "Phụ phí đi lại ngoài giờ",
                            new BigDecimal("2"), new BigDecimal("50000"));
                    invoices.issue(hd);
                });
            }
            lam++;
        }
        System.out.println("   đã bổ sung cho " + lam + " hồ sơ đầu danh sách");
    }

    private static void caChoXacNhan(long carePlanId) {
        for (String t : new String[]{"cg_an", "cg_binh", "cg_cuong"}) {
            long id = TestFixture.caregiverIdOf(t);
            TestFixture.loginAs(t);
            boolean daCo = !execution.myShiftsByStatus(
                    java.util.Collections.singletonList(
                            com.example.appchamsocbenhnhan.domain.model
                                    .ShiftStatus.ASSIGNED), 1).isEmpty();
            if (daCo) {
                continue;
            }
            TestFixture.loginCoordinator();

            boolean xong = false;
            for (int ngay = 2; ngay <= 12 && !xong; ngay++) {
                for (int gio = 7; gio <= 18 && !xong; gio += 3) {
                    LocalDateTime batDau = LocalDate.now().plusDays(ngay).atTime(gio, 0);
                    try {
                        long caId = scheduling.createSingleShift(carePlanId, batDau,
                                batDau.plusHours(3), "Ca chờ điều dưỡng viên xác nhận");
                        scheduling.assign(caId, id);
                        System.out.println("   " + t + " có ca #" + caId + " chờ xác nhận");
                        xong = true;
                    } catch (RuntimeException e) {

                    }
                }
            }
        }
    }

    private static void lichRanh() {
        for (String t : new String[]{"cg_an", "cg_binh", "cg_cuong"}) {
            TestFixture.loginAs(t);
            long id = TestFixture.caregiverIdOf(t);
            if (!availability.windowsOf(id).isEmpty()) {
                continue;
            }
            for (DayOfWeek d : new DayOfWeek[]{DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY,
                                               DayOfWeek.FRIDAY}) {
                final DayOfWeek ngay = d;
                thu(() -> availability.addWindow(id, ngay,
                        java.time.LocalTime.of(7, 0), java.time.LocalTime.of(17, 0),
                        LocalDate.now(), "Khung giờ nhận ca thường ngày"));
            }
            System.out.println("   " + t + " đã khai ba khung giờ rảnh");
        }
    }

    private static void tomTat() {
        Session.clear();
        TestFixture.loginCoordinator();
        Tx.read(c -> {
            dem(c, "Người bệnh", "patients");
            dem(c, "Người liên hệ", "patient_contacts");
            dem(c, "Đánh giá nhu cầu", "care_assessments");
            dem(c, "Yêu cầu dịch vụ", "service_requests");
            dem(c, "Kế hoạch chăm sóc", "care_plans");
            dem(c, "Ca chăm sóc", "shifts");
            dem(c, "Lượt phân công", "shift_assignments");
            dem(c, "Lượt chấm công", "shift_executions");
            dem(c, "Bản ghi chăm sóc", "care_records");
            dem(c, "Sự cố", "incidents");
            dem(c, "Thuốc", "medications");
            dem(c, "Đơn nghỉ phép", "leave_requests");
            dem(c, "Đơn xin nhận ca", "shift_claims");
            dem(c, "Bảng công", "timesheets");
            dem(c, "Hoá đơn", "invoices");
            dem(c, "Đánh giá chất lượng", "shift_feedback");
            dem(c, "Mẫu ghi chú", "note_templates");
            dem(c, "Nhật ký thao tác", "audit_logs");
            return null;
        });
    }

    private static void dem(java.sql.Connection c, String nhan, String bang) {
        try {
            System.out.printf("   %-22s %5d%n", nhan,
                    Sql.queryLong(c, "SELECT COUNT(*) FROM " + bang));
        } catch (java.sql.SQLException e) {
            System.out.printf("   %-22s  (không đọc được)%n", nhan);
        }
    }
}
