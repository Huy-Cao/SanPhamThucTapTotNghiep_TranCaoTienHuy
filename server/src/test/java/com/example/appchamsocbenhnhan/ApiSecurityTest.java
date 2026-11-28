package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import com.example.appchamsocbenhnhan.api.ApiServer;
import com.example.appchamsocbenhnhan.api.Json;
import com.example.appchamsocbenhnhan.api.TokenStore;
import com.example.appchamsocbenhnhan.core.net.ApiClient;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.model.SessionUser;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Map;

public class ApiSecurityTest {

    private static ApiServer server;
    private static String base;

    @BeforeClass
    public static void startServer() throws Exception {
        TestDb.init();
        if (!TestDb.isAvailable()) {
            return;
        }
        server = new ApiServer();
        server.start(0);
        base = "http://127.0.0.1:" + server.port();
    }

    @AfterClass
    public static void stopServer() {
        if (server != null) {
            server.stop();
            server = null;
        }
    }

    @Before
    public void setUp() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        server.resetRateLimit();
        Session.clear();
    }

    @After
    public void tearDown() {
        Session.clear();
    }

    private ApiClient client() {
        return new ApiClient(base);
    }

    private String loginToken(String username) {
        ApiClient c = client();
        ApiClient.Response r = c.post("/auth/login", Json.obj(
                "username", username, "password", TestDb.SEED_PASSWORD));
        assertTrue("Đăng nhập " + username + " phải thành công: " + r.body, r.ok());
        String token = Json.parse(r.body).get("token");
        assertNotNull("Phải trả về mã phiên", token);
        return token;
    }

    @Test
    public void dangNhapDungThiCapMaPhien() {
        ApiClient.Response r = client().post("/auth/login", Json.obj(
                "username", "dieuphoi1", "password", TestDb.SEED_PASSWORD));
        assertEquals(200, r.status);

        Map<String, String> body = Json.parse(r.body);
        assertNotNull(body.get("token"));
        assertEquals("dieuphoi1", body.get("username"));
        assertTrue("Phải trả về vai trò để máy khách hiển thị đúng màn hình",
                body.get("roles").contains("COORDINATOR"));
    }

    @Test
    public void phanHoiDangNhapKhongChuaBatKyThongTinXacThucNao() {

        ApiClient.Response r = client().post("/auth/login", Json.obj(
                "username", "admin", "password", TestDb.SEED_PASSWORD));

        String conLai = r.body.replaceAll("\"token\"\\s*:\\s*\"[^\"]*\"", "\"token\":\"\"");
        String low = conLai.toLowerCase();
        for (String cam : new String[]{"password", "pwd", "hash", "salt",
                                       "jdbc", "jtds", "homecare#app2026"}) {
            assertFalse("Phản hồi đăng nhập không được chứa “" + cam + "”: " + r.body,
                    low.contains(cam));
        }

        assertNotNull(Json.parse(r.body).get("token"));
    }

    @Test
    public void saiTenVaSaiMatKhauChoCungMotThongBao() {

        ApiClient.Response saiTen = client().post("/auth/login", Json.obj(
                "username", "khong_ton_tai_9x", "password", "BatKy@123"));
        ApiClient.Response saiMk = client().post("/auth/login", Json.obj(
                "username", "dieuphoi1", "password", "SaiMatKhau@123"));

        assertEquals(401, saiTen.status);
        assertEquals(401, saiMk.status);
        assertEquals("Hai trường hợp phải cho cùng thông báo",
                Json.parse(saiTen.body).get("error"), Json.parse(saiMk.body).get("error"));
    }

    @Test
    public void doMatKhauNhieuLanThiDiaChiBiTamChan() {

        ApiClient c = client();
        for (int i = 0; i < ApiServer.MAX_LOGIN_ATTEMPTS_PER_IP; i++) {
            c.post("/auth/login", Json.obj(
                    "username", "khong_ton_tai_" + i, "password", "Sai@12345"));
        }
        ApiClient.Response r = c.post("/auth/login", Json.obj(
                "username", "dieuphoi1", "password", TestDb.SEED_PASSWORD));
        assertEquals("Phải bị tạm chặn, kể cả khi lần này gõ đúng mật khẩu", 429, r.status);
        server.resetRateLimit();
    }

    @Test
    public void khongCoMaPhienThiKhongGoiDuocGiNgoaiDangNhap() {
        assertEquals(401, client().get("/auth/me").status);
        assertEquals(401, client().get("/patients").status);
        assertEquals(401, client().get("/admin/users").status);
    }

    @Test
    public void maPhienBiaRaThiBiTuChoi() {
        ApiClient c = client();
        c.setToken("ma-phien-toi-tu-bia-ra-1234567890");
        assertEquals(401, c.get("/auth/me").status);
    }

    @Test
    public void maPhienLaChuoiNgauNhienDuDaiVaKhongMangThongTin() {
        String t1 = loginToken("dieuphoi1");
        String t2 = loginToken("dieuphoi1");

        assertTrue("Mã phiên phải đủ dài để không dò được: " + t1.length(),
                t1.length() >= 40);
        assertNotEquals("Hai lần đăng nhập phải cho hai mã khác nhau", t1, t2);
        String low = t1.toLowerCase();
        assertFalse("Mã phiên không được lộ tên người dùng", low.contains("dieuphoi"));
        assertFalse("Mã phiên không được lộ vai trò", low.contains("coordinator"));
    }

    @Test
    public void dangXuatThuHoiMaPhienNGAY() {

        String token = loginToken("dieuphoi1");
        ApiClient c = client();
        c.setToken(token);

        assertEquals(200, c.get("/auth/me").status);
        assertEquals(200, c.post("/auth/logout", "{}").status);
        assertEquals("Đăng xuất rồi thì mã phải chết ngay", 401, c.get("/auth/me").status);
    }

    @Test
    public void thuHoiToanBoPhienCuaMotTaiKhoanCoHieuLucNgay() {

        String t1 = loginToken("cg_an");
        String t2 = loginToken("cg_an");

        ApiClient c1 = client();
        c1.setToken(t1);
        ApiClient c2 = client();
        c2.setToken(t2);
        assertEquals(200, c1.get("/auth/me").status);
        assertEquals(200, c2.get("/auth/me").status);

        long userId = Long.parseLong(Json.parse(c1.get("/auth/me").body).get("userId"));
        int daThuHoi = server.tokens().revokeAllOf(userId);
        assertTrue("Phải thu hồi được ít nhất hai phiên", daThuHoi >= 2);

        assertEquals(401, c1.get("/auth/me").status);
        assertEquals(401, c2.get("/auth/me").status);
    }

    @Test
    public void moiTaiKhoanChiGiuSoPhienTrongHanMuc() {

        TokenStore store = server.tokens();
        long userId = -999;
        SessionUser u = new SessionUser();
        u.userId = userId;
        u.username = "kiemthu";

        String dau = store.issue(u);
        for (int i = 0; i < TokenStore.MAX_SESSIONS_PER_USER + 2; i++) {
            store.issue(u);
        }
        assertTrue("Số phiên không được vượt hạn mức",
                store.activeCountOf(userId) <= TokenStore.MAX_SESSIONS_PER_USER);
        assertNotNull("Mã mới nhất phải còn sống",
                store.resolve(store.issue(u)));
        store.revokeAllOf(userId);
        assertEquals(0, store.activeCountOf(userId));
    }

    @Test
    public void nguoiChamSocKhongVaoDuocDuongDanCuaQuanTriVien() {
        ApiClient c = client();
        c.setToken(loginToken("cg_an"));
        assertEquals(403, c.get("/admin/users").status);
    }

    @Test
    public void nguoiChamSocKhongDocDuocDanhSachNguoiBenhCuaDieuPhoiVien() {
        ApiClient c = client();
        c.setToken(loginToken("cg_an"));
        assertEquals(403, c.get("/patients").status);
    }

    @Test
    public void nguoiNhaKhongVaoDuocDuongDanCuaNguoiChamSoc() {
        ApiClient c = client();
        c.setToken(loginToken("nn_hoa"));
        assertEquals(403, c.get("/my/shifts").status);
    }

    @Test
    public void tuKHAIvaiTroTrongNoiDungYeuCauKhongCoTacDungGi() {

        ApiClient c = client();
        c.setToken(loginToken("cg_an"));

        String gianDoi = Json.obj(
                "roles", "ADMIN,COORDINATOR",
                "isAdmin", true,
                "userId", 1,
                "role", "ADMIN");

        assertEquals("Tự khai vai trò không được đổi kết quả",
                403, c.call("POST", "/admin/users", gianDoi).status);
        assertEquals(403, c.call("POST", "/patients", gianDoi).status);
    }

    @Test
    public void maPhienCuaNguoiNayKhongDungDuocQuyenCuaNguoiKia() {
        ApiClient dieuPhoi = client();
        dieuPhoi.setToken(loginToken("dieuphoi1"));
        ApiClient chamSoc = client();
        chamSoc.setToken(loginToken("cg_an"));

        assertEquals("Điều phối viên đọc được danh sách người bệnh",
                200, dieuPhoi.get("/patients").status);
        assertEquals("Cùng đường dẫn đó, người chăm sóc bị từ chối",
                403, chamSoc.get("/patients").status);
    }

    @Test
    public void quanTriVienDuocLamViecCuaDieuPhoiVien() {
        ApiClient c = client();
        c.setToken(loginToken("admin"));
        assertEquals(200, c.get("/patients").status);
        assertEquals(200, c.get("/admin/users").status);
    }

    @Test
    public void danhTinhTraVeDungVoiMaPhienDangDung() {
        ApiClient c = client();
        c.setToken(loginToken("cg_an"));
        Map<String, String> me = Json.parse(c.get("/auth/me").body);
        assertEquals("cg_an", me.get("username"));
        assertTrue(me.get("roles").contains("CAREGIVER"));
        assertFalse("Không được tự nhiên có vai trò quản trị",
                me.get("roles").contains("ADMIN"));
    }

    @Test
    public void haiNguoiGoiCungLucKhongLanDanhTinhCuaNhau() throws Exception {

        final String tokenDieuPhoi = loginToken("dieuphoi1");
        final String tokenChamSoc = loginToken("cg_an");
        final int[] saiSot = {0};

        Runnable nguoiChamSoc = () -> {
            ApiClient c = client();
            c.setToken(tokenChamSoc);
            for (int i = 0; i < 12; i++) {
                if (c.get("/patients").status != 403) {
                    saiSot[0]++;
                }
            }
        };
        Runnable dieuPhoiVien = () -> {
            ApiClient c = client();
            c.setToken(tokenDieuPhoi);
            for (int i = 0; i < 12; i++) {
                if (c.get("/patients").status != 200) {
                    saiSot[0]++;
                }
            }
        };

        Thread t1 = new Thread(nguoiChamSoc);
        Thread t2 = new Thread(dieuPhoiVien);
        Thread t3 = new Thread(nguoiChamSoc);
        t1.start();
        t2.start();
        t3.start();
        t1.join();
        t2.join();
        t3.join();

        assertEquals("Chạy song song không được làm lẫn quyền của hai người",
                0, saiSot[0]);
    }

    @Test
    public void maychuXoaDanhTinhSauMoiYeuCau() {

        ApiClient c = client();
        c.setToken(loginToken("cg_an"));
        c.get("/auth/me");

        assertFalse("Danh tính không được rò ra ngoài luồng xử lý yêu cầu",
                Session.isLoggedIn());
    }

    @Test
    public void mayKhachKHONGgiuBatKyThongTinKetNoiCoSoDuLieuNao() throws Exception {

        ApiClient c = new ApiClient("http://127.0.0.1:1");
        for (Field f : ApiClient.class.getDeclaredFields()) {
            String ten = f.getName().toLowerCase();
            for (String cam : new String[]{"password", "pwd", "secret", "jdbc",
                                           "dbuser", "connectionstring"}) {
                assertFalse("Máy khách không được có trường “" + f.getName() + "”",
                        ten.contains(cam));
            }
        }

        assertEquals("Máy khách chỉ nên giữ địa chỉ và mã phiên",
                2, ApiClient.class.getDeclaredFields().length
                   - soTruongHang(ApiClient.class));
        assertFalse(c.hasToken());
    }

    @Test
    public void tokenStoreKhongLuuMatKhau() throws Exception {
        for (Field f : TokenStore.Entry.class.getDeclaredFields()) {
            String ten = f.getName().toLowerCase();
            assertFalse("Kho mã phiên không được giữ thông tin xác thực: " + f.getName(),
                    ten.contains("password") || ten.contains("pwd") || ten.contains("hash"));
        }
    }

    @Test
    public void noiDungYeuCauHongThiBaoLoiChuKhongLamSapMayChu() {

        for (String rac : new String[]{"", "khong-phai-json", "{", "{\"a\":",
                                       "{\"username\":}", "[]"}) {
            ApiClient.Response r = client().post("/auth/login", rac);
            assertTrue("Nội dung hỏng phải cho lỗi 4xx, đang là " + r.status
                    + " với: " + rac, r.status >= 400 && r.status < 500);
        }
    }

    @Test
    public void phuongThucSaiThiBiTuChoi() {
        assertEquals(405, client().get("/auth/login").status);
    }

    @Test
    public void docGhiJsonGiuNguyenNoiDungCoKyTuDacBiet() {

        String hiem = "Nguyễn \"Văn\" A\nGhi chú\tcó tab \\ và dấu chéo";
        Map<String, String> lai = Json.parse(Json.obj("ten", hiem, "so", 42));
        assertEquals(hiem, lai.get("ten"));
        assertEquals("42", lai.get("so"));
    }

    private static int soTruongHang(Class<?> c) {
        int n = 0;
        for (Field f : c.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                n++;
            }
        }
        return n;
    }
}
