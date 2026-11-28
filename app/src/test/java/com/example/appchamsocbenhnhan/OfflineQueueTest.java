package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.offline.ActionStore;
import com.example.appchamsocbenhnhan.core.offline.FileActionStore;
import com.example.appchamsocbenhnhan.core.offline.OfflineQueue;
import com.example.appchamsocbenhnhan.core.offline.PendingAction;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class OfflineQueueTest {

    private File file;
    private OfflineQueue queue;

    @Before
    public void setUp() throws IOException {
        file = File.createTempFile("hangdoi", ".txt");
        file.delete();
        queue = new OfflineQueue(new FileActionStore(file));
    }

    @After
    public void tearDown() {
        if (file != null) {
            file.delete();
            new File(file.getParentFile(), file.getName() + ".tmp").delete();
        }
    }

    private PendingAction action(String type, long shiftId) {
        return new PendingAction(UUID.randomUUID().toString(), type, shiftId,
                LocalDateTime.now(), "Nhà người bệnh không có sóng điện thoại", null);
    }

    private static class FakeSender implements OfflineQueue.Sender {
        final List<String> sent = new ArrayList<>();
        AppException failWith;
        int failFirstN;
        int calls;

        @Override
        public void send(PendingAction a) throws AppException {
            calls++;
            if (failWith != null && (failFirstN == 0 || calls <= failFirstN)) {
                throw failWith;
            }
            sent.add(a.type + ":" + a.shiftId);
        }
    }

    @Test
    public void hangDoiRongThiDongBoKhongLamGi() {
        FakeSender s = new FakeSender();
        OfflineQueue.SyncResult r = queue.sync(s);
        assertEquals(0, r.sent);
        assertEquals(0, s.calls);
        assertTrue("Phải nói rõ là không có gì chờ: " + r.describe(),
                r.describe().contains("Không có thao tác nào"));
    }

    @Test
    public void thaoTacXepVaoRoiDocLaiVanNguyenVen() {
        PendingAction a = action("CHECK_IN", 7);
        a.payload = "{\"ghiChu\":\"Người bệnh ăn hết suất\\nĐi lại được\"}";
        queue.enqueue(a);

        List<PendingAction> back = queue.pending();
        assertEquals(1, back.size());
        PendingAction b = back.get(0);
        assertEquals(a.actionId, b.actionId);
        assertEquals("CHECK_IN", b.type);
        assertEquals(7, b.shiftId);
        assertEquals(a.reason, b.reason);
        assertEquals("Nội dung có xuống dòng phải giữ nguyên", a.payload, b.payload);
        assertNotNull("Giờ đồng hồ máy phải được giữ", b.deviceAt);
    }

    @Test
    public void thuTuXepVaoDuocGIUNGUYENkhiGui() {

        queue.enqueue(action("CHECK_IN", 1));
        queue.enqueue(action("TASK_DONE", 1));
        queue.enqueue(action("VITAL_RECORD", 1));
        queue.enqueue(action("CHECK_OUT", 1));

        FakeSender s = new FakeSender();
        OfflineQueue.SyncResult r = queue.sync(s);

        assertEquals(4, r.sent);
        assertEquals("[CHECK_IN:1, TASK_DONE:1, VITAL_RECORD:1, CHECK_OUT:1]",
                s.sent.toString());
        assertEquals("Gửi xong thì hàng đợi phải rỗng", 0, queue.pendingCount());
    }

    @Test
    public void bamHaiLanCungMotThaoTacChiXepVaoMotLan() {
        PendingAction a = action("CHECK_IN", 3);
        queue.enqueue(a);
        queue.enqueue(a);
        assertEquals(1, queue.pendingCount());
    }

    @Test
    public void thieuMaThaoTacThiBiChan() {
        PendingAction a = action("CHECK_IN", 3);
        a.actionId = "  ";
        try {
            queue.enqueue(a);
            fail("Không có mã thì không chống được gửi trùng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void thieuLyDoThiBiChan() {
        PendingAction a = action("CHECK_IN", 3);
        a.reason = null;
        try {
            queue.enqueue(a);
            fail("Thao tác ngoại tuyến bắt buộc nêu lý do");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void thaoTacKhongDuocPhepNgoaiTuyenThiBiChan() {

        for (String cam : new String[]{"TIMESHEET_LOCK", "ASSIGN_SHIFT",
                                       "INVOICE_ISSUE", "APPROVE_LEAVE", "XOA_HET"}) {
            try {
                queue.enqueue(action(cam, 1));
                fail("Phải chặn thao tác " + cam);
            } catch (AppException e) {
                assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            }
        }
        assertEquals(0, queue.pendingCount());
    }

    @Test
    public void bayLoaiViecTaiNhaNguoiBenhThiDuocPhep() {
        for (String ok : new String[]{"CHECK_IN", "CHECK_OUT", "TASK_DONE", "VITAL_RECORD",
                                      "CARE_NOTE", "MEDICATION_RECORD", "INCIDENT_REPORT"}) {
            assertTrue(ok + " phải được phép", OfflineQueue.allowedOffline(ok));
        }
        assertFalse(OfflineQueue.allowedOffline(null));
    }

    @Test
    public void hangDoiDayThiBaoRoChuKhongAmThamBoThaoTacMoi() {
        for (int i = 0; i < OfflineQueue.MAX_QUEUE; i++) {
            queue.enqueue(action("TASK_DONE", i));
        }
        try {
            queue.enqueue(action("TASK_DONE", 9999));
            fail("Hàng đợi đầy thì phải báo");
        } catch (AppException e) {
            assertEquals(ErrorCode.BUSINESS_RULE, e.code());
            assertTrue("Phải chỉ đường phải làm gì: " + e.getMessage(),
                    e.getMessage().contains("sóng") || e.getMessage().contains("điều phối"));
        }
        assertEquals(OfflineQueue.MAX_QUEUE, queue.pendingCount());
    }

    @Test
    public void loiMatMangThiGIUlaiVaThuLaiSau() {
        queue.enqueue(action("CHECK_IN", 5));
        FakeSender s = new FakeSender();
        s.failWith = new AppException(ErrorCode.CONNECTION, "Không kết nối được máy chủ.");

        OfflineQueue.SyncResult r = queue.sync(s);
        assertEquals(0, r.sent);
        assertEquals(1, r.failed);
        assertEquals("Mất mạng là lý do chức năng này tồn tại, không được bỏ dữ liệu",
                1, queue.pendingCount());
        assertEquals(0, queue.deadCount());

        s.failWith = null;
        assertEquals(1, queue.sync(s).sent);
        assertEquals(0, queue.pendingCount());
    }

    @Test
    public void caDaHuyTrongLucMatMangThiDanhDauHONGVINHVIENvaDiTiep() {

        queue.enqueue(action("CHECK_IN", 5));
        queue.enqueue(action("TASK_DONE", 9));

        FakeSender s = new FakeSender() {
            @Override
            public void send(PendingAction a) throws AppException {
                if (a.shiftId == 5) {
                    throw new AppException(ErrorCode.CONFLICT, "Ca này đã bị huỷ.");
                }
                super.send(a);
            }
        };
        OfflineQueue.SyncResult r = queue.sync(s);

        assertEquals("Thao tác của ca khác vẫn phải được gửi", 1, r.sent);
        assertEquals(1, r.dead);
        assertEquals("[TASK_DONE:9]", s.sent.toString());
        assertEquals("Thao tác hỏng vẫn được GIỮ LẠI để người dùng thấy",
                1, queue.deadCount());
        assertEquals(0, queue.pendingCount());
    }

    @Test
    public void loiTamThoiLapLaiQuaSoLanThiCungThanhHongVinhVien() {
        queue.enqueue(action("CHECK_IN", 5));
        FakeSender s = new FakeSender();
        s.failWith = new AppException(ErrorCode.CONNECTION, "Mất mạng.");

        for (int i = 0; i < OfflineQueue.MAX_ATTEMPTS; i++) {
            queue.sync(s);
        }
        assertEquals("Thử mãi không được thì phải dừng lại và báo người dùng",
                1, queue.deadCount());
        assertEquals(0, queue.pendingCount());
    }

    @Test
    public void loiTamThoiThiDUNGluotDoLaiChuKhongNhayQuaThaoTacSau() {

        queue.enqueue(action("CHECK_IN", 1));
        queue.enqueue(action("TASK_DONE", 1));
        queue.enqueue(action("CHECK_OUT", 1));

        FakeSender s = new FakeSender();
        s.failWith = new AppException(ErrorCode.CONNECTION, "Mất mạng.");
        s.failFirstN = 1;

        OfflineQueue.SyncResult r = queue.sync(s);
        assertEquals(0, r.sent);
        assertEquals(1, r.failed);
        assertEquals("Hai thao tác sau phải được để dành, không gửi vượt", 2, r.skipped);
        assertEquals(1, s.calls);
        assertEquals(3, queue.pendingCount());
    }

    @Test
    public void phanLoaiLoiTamThoiVaLoiVinhVienDungBanChat() {
        assertFalse("Mất mạng luôn phải thử lại",
                OfflineQueue.isPermanent(new AppException(ErrorCode.CONNECTION, "x")));
        assertFalse("Phiên hết hạn: đăng nhập lại là gửi được",
                OfflineQueue.isPermanent(new AppException(ErrorCode.AUTH, "x")));
        assertFalse("Không rõ lý do thì cho thử lại vài lần",
                OfflineQueue.isPermanent(new AppException(ErrorCode.UNEXPECTED, "x")));

        assertTrue("Ca đã chuyển người thì gửi lại cũng vậy",
                OfflineQueue.isPermanent(new AppException(ErrorCode.CONFLICT, "x")));
        assertTrue(OfflineQueue.isPermanent(new AppException(ErrorCode.PERMISSION, "x")));
        assertTrue(OfflineQueue.isPermanent(new AppException(ErrorCode.BUSINESS_RULE, "x")));
        assertTrue(OfflineQueue.isPermanent(new AppException(ErrorCode.VALIDATION, "x")));
    }

    @Test
    public void thaoTacHongVinhVienCHIbiBoKhiNguoiDungXacNhan() {

        queue.enqueue(action("CHECK_IN", 5));
        FakeSender s = new FakeSender();
        s.failWith = new AppException(ErrorCode.CONFLICT, "Ca đã huỷ.");
        queue.sync(s);
        assertEquals(1, queue.deadCount());

        queue.sync(s);
        queue.sync(s);
        assertEquals("Không được tự dọn: đó là bằng chứng của một ca đã diễn ra",
                1, queue.deadCount());

        assertEquals(1, queue.discardDead());
        assertEquals(0, queue.deadCount());
    }

    @Test
    public void tomTatLuotGuiLuonNoiRoPhanCHUAxong() {
        queue.enqueue(action("CHECK_IN", 1));
        queue.enqueue(action("TASK_DONE", 2));
        FakeSender s = new FakeSender() {
            @Override
            public void send(PendingAction a) throws AppException {
                if (a.shiftId == 1) {
                    throw new AppException(ErrorCode.CONFLICT, "Ca đã huỷ.");
                }
                super.send(a);
            }
        };
        String tomTat = queue.sync(s).describe();
        assertTrue("Phải nói số đã gửi: " + tomTat, tomTat.contains("Đã gửi 1"));
        assertTrue("Phải nói phần không gửi được nữa: " + tomTat,
                tomTat.contains("không gửi được nữa"));
        assertTrue("Phải chỉ đường phải làm gì: " + tomTat,
                tomTat.contains("điều phối viên"));
    }

    @Test
    public void tepHongGiuaChungThiMatMotDongChuKhongMatCaHangDoi() throws IOException {

        queue.enqueue(action("CHECK_IN", 1));
        queue.enqueue(action("TASK_DONE", 2));
        queue.enqueue(action("CHECK_OUT", 3));

        List<String> lines = new ArrayList<>(
                Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
        assertEquals(3, lines.size());
        lines.set(1, "dong-nay-bi-hong-khong-du-truong");
        Files.write(file.toPath(), lines, StandardCharsets.UTF_8);

        FileActionStore store = new FileActionStore(file);
        List<PendingAction> back = store.readAll();
        assertEquals("Hai dòng lành phải đọc được", 2, back.size());
        assertEquals("Phải đếm được số dòng đã mất", 1, store.skippedLines());
        assertEquals("CHECK_IN", back.get(0).type);
        assertEquals("CHECK_OUT", back.get(1).type);
    }

    @Test
    public void chuaCoTepThiCoiNhuHangDoiRong() {
        assertEquals(0, queue.pendingCount());
        assertTrue(queue.pending().isEmpty());
    }

    @Test
    public void banGhiThieuMaThaoTacTrongTepBiBoQua() throws IOException {
        queue.enqueue(action("CHECK_IN", 1));
        String line = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8).get(0);

        String sep = "";
        String broken = line.substring(line.indexOf(sep));
        Files.write(file.toPath(), broken.getBytes(StandardCharsets.UTF_8));

        assertEquals("Bản ghi không có mã thì phải bị bỏ qua",
                0, new FileActionStore(file).readAll().size());
    }

    @Test
    public void ghiDeBangTepTamNenKhongMatDuLieuKhiDut() {
        queue.enqueue(action("CHECK_IN", 1));
        File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
        assertFalse("Tệp tạm phải được dọn sau khi ghi xong", tmp.exists());
        assertTrue("Tệp thật phải tồn tại", file.exists());
    }

    @Test
    public void demRIENGthaoTacChoGuiVaThaoTacHongVinhVien() {
        queue.enqueue(action("CHECK_IN", 1));
        queue.enqueue(action("TASK_DONE", 2));
        FakeSender s = new FakeSender() {
            @Override
            public void send(PendingAction a) throws AppException {
                throw new AppException(ErrorCode.CONFLICT, "Ca đã huỷ.");
            }
        };
        queue.sync(s);
        assertEquals("Cả hai đều hỏng vĩnh viễn", 2, queue.deadCount());
        assertEquals(0, queue.pendingCount());
        assertEquals("Nhưng vẫn còn trong hàng đợi để người dùng thấy",
                2, queue.pending().size());
    }

    @Test
    public void moTaThaoTacDocDuocBangTiengViet() {
        PendingAction a = action("CHECK_IN", 12);
        assertTrue("Phải là câu người dùng hiểu: " + a.describe(),
                a.describe().contains("Bắt đầu ca") && a.describe().contains("12"));
        assertNotNull(new PendingAction().describe());
    }

    @Test
    public void xoaSachHangDoiKhiDangXuat() {
        queue.enqueue(action("CHECK_IN", 1));
        queue.clear();
        assertEquals(0, queue.pending().size());
    }

    @Test
    public void khoLuuCoTheThayTheDeKiemThuPhanQuyetDinh() {

        final List<PendingAction> mem = new ArrayList<>();
        ActionStore inMemory = new ActionStore() {
            @Override public List<PendingAction> readAll() { return new ArrayList<>(mem); }
            @Override public void writeAll(List<PendingAction> a) { mem.clear(); mem.addAll(a); }
            @Override public void clear() { mem.clear(); }
        };
        OfflineQueue q = new OfflineQueue(inMemory);
        q.enqueue(action("CHECK_IN", 1));
        assertEquals(1, q.pendingCount());
        assertEquals(1, q.sync(new FakeSender()).sent);
        assertEquals(0, q.pendingCount());
    }
}
