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
import com.example.appchamsocbenhnhan.data.dao.AuthDao;
import com.example.appchamsocbenhnhan.data.model.SessionUser;
import com.example.appchamsocbenhnhan.domain.model.RoleCode;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ConnectionAndAuthTest {

    private final AuthDao auth = new AuthDao();

    @BeforeClass
    public static void setUpClass() {
        TestDb.init();
    }

    @Before
    public void checkDb() {
        assumeTrue("Bỏ qua vì không kết nối được SQL Server", TestDb.isAvailable());
        TestDb.resetLoginState("cg_an");
    }

    @Test
    public void t01_ketNoiDuocVaTruyVanDuoc() {
        long soNguoiBenh = Tx.read(c -> Sql.queryLong(c, "SELECT COUNT(*) FROM patients"));
        assertTrue("Phải đọc được bảng patients", soNguoiBenh >= 0);
    }

    @Test
    public void t02_chuTiengVietKhongBiHongKhiDiQuaJdbc() {

        String ten = Tx.read(c -> Sql.queryOne(c,
                "SELECT role_name FROM roles WHERE role_code = ?",
                rs -> rs.getString(1), "COORDINATOR"));
        assertNotNull(ten);
        assertFalse("Chữ tiếng Việt bị hỏng bảng mã: " + ten, ten.contains("?"));
    }

    @Test
    public void t10_dangNhapDungThiTraVeDayDuThongTinPhien() {
        SessionUser u = auth.login("cg_an", TestDb.SEED_PASSWORD);

        assertNotNull(u);
        assertEquals("cg_an", u.username);
        assertTrue("Phải có vai trò CAREGIVER", u.hasRole(RoleCode.CAREGIVER));
        assertNotNull("Tài khoản caregiver phải kèm caregiver_id", u.caregiverId);
        assertEquals(RoleCode.CAREGIVER, u.primaryRole());
    }

    @Test
    public void t11_dangNhapBangEmailCungDuoc() {
        SessionUser u = auth.login("an.cg@homecare.vn", TestDb.SEED_PASSWORD);
        assertEquals("cg_an", u.username);
    }

    @Test
    public void t12_saiMatKhauThiBiTuChoi() {
        try {
            auth.login("cg_an", "mat-khau-sai-hoan-toan");
            fail("Không được cho đăng nhập với mật khẩu sai");
        } catch (AppException e) {
            assertEquals(ErrorCode.AUTH, e.code());
        }
    }

    @Test
    public void t13_khongLoTaiKhoanNaoCoThat() {

        String loiSaiMatKhau = null;
        String loiKhongCoTaiKhoan = null;

        try {
            auth.login("cg_an", "sai-mat-khau");
        } catch (AppException e) {
            loiSaiMatKhau = e.getMessage();
        }
        try {
            auth.login("tai_khoan_khong_ton_tai_12345", "gi-cung-duoc");
        } catch (AppException e) {
            loiKhongCoTaiKhoan = e.getMessage();
        }

        assertNotNull(loiSaiMatKhau);
        assertEquals("Hai trường hợp phải báo lỗi giống hệt nhau",
                loiSaiMatKhau, loiKhongCoTaiKhoan);
    }

    @Test
    public void t14_saiNamLanThiTaiKhoanBiKhoaTam() {
        TestDb.resetLoginState("cg_binh");

        for (int i = 1; i <= 5; i++) {
            try {
                auth.login("cg_binh", "sai-lan-" + i);
                fail("Lần thử " + i + " lẽ ra phải thất bại");
            } catch (AppException expected) {

            }
        }

        try {
            auth.login("cg_binh", TestDb.SEED_PASSWORD);
            fail("Tài khoản phải bị khoá tạm sau 5 lần sai");
        } catch (AppException e) {
            assertEquals(ErrorCode.AUTH, e.code());
            assertTrue("Thông báo phải nói rõ là bị khoá tạm: " + e.getMessage(),
                    e.getMessage().toLowerCase().contains("khoá"));
        } finally {
            TestDb.resetLoginState("cg_binh");
        }
    }

    @Test
    public void t15_dangNhapDungThiXoaBoDemSaiTruocDo() {
        TestDb.resetLoginState("cg_an");

        for (int i = 0; i < 3; i++) {
            try {
                auth.login("cg_an", "sai");
            } catch (AppException ignored) {
            }
        }

        auth.login("cg_an", TestDb.SEED_PASSWORD);

        long soLanSai = Tx.read(c -> Sql.queryLong(c,
                "SELECT failed_login_count FROM users WHERE username = ?", "cg_an"));
        assertEquals("Đăng nhập đúng phải đặt lại bộ đếm về 0", 0, soLanSai);
    }

    @Test
    public void t16_taiKhoanBiKhoaThiKhongVaoDuocDuMatKhauDung() {
        Tx.writeVoid(c -> Sql.update(c,
                "UPDATE users SET status = 'LOCKED' WHERE username = ?", "cg_binh"));
        try {
            auth.login("cg_binh", TestDb.SEED_PASSWORD);
            fail("Tài khoản LOCKED không được vào");
        } catch (AppException e) {
            assertEquals(ErrorCode.AUTH, e.code());
        } finally {
            TestDb.resetLoginState("cg_binh");
        }
    }

    @Test
    public void t20_khongDocDuocChuoiBamMatKhau() {

        try {
            Tx.read(c -> Sql.queryOne(c, "SELECT TOP 1 pwd_hash FROM users",
                    rs -> rs.getBytes(1)));
            fail("Lẽ ra phải bị chặn đọc cột pwd_hash");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void t21_khongXoaDuocDuLieuNghiepVu() {
        try {
            Tx.writeVoid(c -> Sql.update(c, "DELETE FROM shifts WHERE shift_id = ?", 1L));
            fail("Lẽ ra phải bị chặn xoá ca chăm sóc");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void t22_khongSuaDuocNhatKyThaoTac() {
        try {
            Tx.writeVoid(c -> Sql.update(c, "UPDATE audit_logs SET detail = ?", "bi sua"));
            fail("Lẽ ra phải bị chặn sửa nhật ký");
        } catch (AppException e) {
            assertEquals(ErrorCode.PERMISSION, e.code());
        }
    }

    @Test
    public void t23_chongTiemNhiemSql() {

        String doc = "'; DROP TABLE patients; --";

        long ketQua = Tx.read(c -> Sql.queryLong(c,
                "SELECT COUNT(*) FROM patients WHERE full_name = ?", doc));
        assertEquals("Không có người bệnh nào tên như vậy", 0, ketQua);

        long conNguyen = Tx.read(c -> Sql.queryLong(c, "SELECT COUNT(*) FROM patients"));
        assertTrue("Bảng patients phải còn nguyên", conNguyen > 0);
    }

    @Test
    public void t30_doiMatKhauSaiMatKhauCuThiBiTuChoi() {
        long uid = TestDb.userIdOf("cg_an");
        try {
            auth.changePassword(uid, "mat-khau-cu-sai", "MatKhauMoi123");
            fail("Phải chặn khi mật khẩu hiện tại không đúng");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }

    @Test
    public void t31_doiMatKhauThanhCongRoiDoiNguocLai() {
        long uid = TestDb.userIdOf("cg_an");
        String moi = "MatKhauTam456";

        auth.changePassword(uid, TestDb.SEED_PASSWORD, moi);

        assertNotNull(auth.login("cg_an", moi));

        auth.changePassword(uid, moi, TestDb.SEED_PASSWORD);
        assertNotNull(auth.login("cg_an", TestDb.SEED_PASSWORD));
    }

    @Test
    public void t32_khongChoDatLaiDungMatKhauCu() {
        long uid = TestDb.userIdOf("cg_an");
        try {
            auth.changePassword(uid, TestDb.SEED_PASSWORD, TestDb.SEED_PASSWORD);
            fail("Mật khẩu mới phải khác mật khẩu cũ");
        } catch (AppException e) {
            assertEquals(ErrorCode.VALIDATION, e.code());
        }
    }
}
