package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.appchamsocbenhnhan.core.platform.BloodPressureParser;
import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;
import com.example.appchamsocbenhnhan.domain.model.VitalSource;

import org.junit.Test;

public class BloodPressureParserTest {

    private static void putSfloat(byte[] b, int at, int mantissa, int exponent) {
        int raw = ((exponent & 0x0F) << 12) | (mantissa & 0x0FFF);
        b[at] = (byte) (raw & 0xFF);
        b[at + 1] = (byte) ((raw >> 8) & 0xFF);
    }

    private static byte[] basic(int sys, int dia, int map) {
        byte[] b = new byte[7];
        b[0] = 0x00;
        putSfloat(b, 1, sys, 0);
        putSfloat(b, 3, dia, 0);
        putSfloat(b, 5, map, 0);
        return b;
    }

    @Test
    public void docDungBaTriHuyetApCoBan() {
        VitalMeasurement m = BloodPressureParser.parse(
                basic(120, 80, 93), "Omron HEM-7156T", "OM-001");
        assertNotNull(m);
        assertEquals(Integer.valueOf(120), m.systolic);
        assertEquals(Integer.valueOf(80), m.diastolic);
        assertNull("Gói tin không có nhịp tim thì phải để trống", m.pulse);
        assertEquals(VitalSource.DEVICE, m.source);
        assertEquals("Omron HEM-7156T", m.deviceModel);
        assertEquals("OM-001", m.deviceId);
    }

    @Test
    public void docDuocNhipTimKhiCoCoBaoKemTheo() {
        byte[] b = new byte[9];
        b[0] = 0x04;
        putSfloat(b, 1, 135, 0);
        putSfloat(b, 3, 88, 0);
        putSfloat(b, 5, 103, 0);
        putSfloat(b, 7, 72, 0);

        VitalMeasurement m = BloodPressureParser.parse(b, "Omron", null);
        assertEquals(Integer.valueOf(135), m.systolic);
        assertEquals(Integer.valueOf(72), m.pulse);
    }

    @Test
    public void docDuocThoiDiemDoDoMayGhi() {
        byte[] b = new byte[16];
        b[0] = 0x06;
        putSfloat(b, 1, 118, 0);
        putSfloat(b, 3, 76, 0);
        putSfloat(b, 5, 90, 0);

        b[7] = (byte) (2026 & 0xFF);
        b[8] = (byte) ((2026 >> 8) & 0xFF);
        b[9] = 9;
        b[10] = 2;
        b[11] = 14;
        b[12] = 35;
        b[13] = 0;
        putSfloat(b, 14, 68, 0);

        VitalMeasurement m = BloodPressureParser.parse(b, "Omron", null);
        assertNotNull(m.measuredAt);
        assertEquals(2026, m.measuredAt.getYear());
        assertEquals(9, m.measuredAt.getMonthValue());
        assertEquals(14, m.measuredAt.getHour());
        assertEquals("Nhịp tim phải đọc đúng vị trí SAU thời điểm đo",
                Integer.valueOf(68), m.pulse);
    }

    @Test
    public void soCoPhanThapPhanDuocDocDungRoiLamTron() {

        byte[] b = new byte[7];
        b[0] = 0x00;
        putSfloat(b, 1, 1205, -1);
        putSfloat(b, 3, 805, -1);
        putSfloat(b, 5, 930, -1);

        VitalMeasurement m = BloodPressureParser.parse(b, "Omron", null);
        assertEquals("120,5 làm tròn lên 121", Integer.valueOf(121), m.systolic);
        assertEquals("80,5 làm tròn lên 81", Integer.valueOf(81), m.diastolic);
    }

    @Test
    public void doiDonViKPaSangMmHg() {

        byte[] b = new byte[7];
        b[0] = 0x01;
        putSfloat(b, 1, 160, -1);
        putSfloat(b, 3, 107, -1);
        putSfloat(b, 5, 124, -1);

        VitalMeasurement m = BloodPressureParser.parse(b, "Omron", null);
        assertTrue("16 kPa phải ra khoảng 120 mmHg, đang là " + m.systolic,
                m.systolic >= 118 && m.systolic <= 122);
        assertTrue("10,7 kPa phải ra khoảng 80 mmHg, đang là " + m.diastolic,
                m.diastolic >= 78 && m.diastolic <= 82);
    }

    @Test
    public void giaTriBAOKHONGDODUOCkhongBiGhiThanhSoCuThe() {

        int[] maDanhRieng = {0x07FF, 0x0800, 0x07FE, 0x0801, 0x0802};
        for (int ma : maDanhRieng) {
            byte[] b = new byte[9];
            b[0] = 0x04;
            putSfloat(b, 1, 120, 0);
            putSfloat(b, 3, 80, 0);
            putSfloat(b, 5, 93, 0);
            putSfloat(b, 7, ma, 0);

            VitalMeasurement m = BloodPressureParser.parse(b, "Omron", null);
            assertNotNull("Vẫn phải đọc được huyết áp", m);
            assertNull("Mã dành riêng 0x" + Integer.toHexString(ma)
                    + " phải cho ra THIẾU chứ không phải một con số", m.pulse);
            assertEquals("Huyết áp đo được vẫn phải giữ nguyên",
                    Integer.valueOf(120), m.systolic);
            assertEquals(Integer.valueOf(80), m.diastolic);
        }
    }

    @Test
    public void thieuTamThuThiKHONGtaoBanGhiDuVanCoTamTruong() {

        byte[] b = new byte[7];
        b[0] = 0x00;
        putSfloat(b, 1, 0x07FF, 0);
        putSfloat(b, 3, 80, 0);
        putSfloat(b, 5, 93, 0);
        assertNull(BloodPressureParser.parse(b, "Omron", null));
    }

    @Test
    public void goiTinKhongDocDuocTriNaoThiBoHan() {
        byte[] b = new byte[7];
        b[0] = 0x00;
        putSfloat(b, 1, 0x07FF, 0);
        putSfloat(b, 3, 0x07FF, 0);
        putSfloat(b, 5, 0x07FF, 0);
        assertNull("Không có chỉ số nào thì đừng tạo bản ghi rỗng",
                BloodPressureParser.parse(b, "Omron", null));
    }

    @Test
    public void goiTinNganHonPhanBatBuocThiBoQua() {
        assertNull(BloodPressureParser.parse(null, "Omron", null));
        assertNull(BloodPressureParser.parse(new byte[0], "Omron", null));
        assertNull(BloodPressureParser.parse(new byte[6], "Omron", null));
    }

    @Test
    public void coBaoCoNhipTimNhungGoiTinCUTthiBoQuaChuKhongDoanBua() {
        byte[] b = new byte[7];
        b[0] = 0x04;
        putSfloat(b, 1, 120, 0);
        putSfloat(b, 3, 80, 0);
        putSfloat(b, 5, 93, 0);

        assertNull("Gói tin không khớp với cờ báo thì không đoán bừa",
                BloodPressureParser.parse(b, "Omron", null));
    }

    @Test
    public void dongHoMayDoSaiThiBoThoiDiemChuKhongGhiMocSai() {

        byte[] b = new byte[14];
        b[0] = 0x02;
        putSfloat(b, 1, 120, 0);
        putSfloat(b, 3, 80, 0);
        putSfloat(b, 5, 93, 0);
        b[7] = 0;
        b[8] = 0;
        b[9] = 0;
        b[10] = 0;
        b[11] = 0;
        b[12] = 0;
        b[13] = 0;

        VitalMeasurement m = BloodPressureParser.parse(b, "Omron", null);
        assertNotNull("Số đo vẫn phải đọc được", m);
        assertEquals(Integer.valueOf(120), m.systolic);
        assertNull("Mốc thời gian vô lý thì để trống, tầng trên dùng giờ hiện tại",
                m.measuredAt);
    }

    @Test
    public void ngayThangKhongTonTaiThiBoThoiDiem() {
        byte[] b = new byte[14];
        b[0] = 0x02;
        putSfloat(b, 1, 120, 0);
        putSfloat(b, 3, 80, 0);
        putSfloat(b, 5, 93, 0);
        b[7] = (byte) (2026 & 0xFF);
        b[8] = (byte) ((2026 >> 8) & 0xFF);
        b[9] = 2;
        b[10] = 31;
        b[11] = 10;
        b[12] = 0;
        b[13] = 0;
        assertNull(BloodPressureParser.parse(b, "Omron", null).measuredAt);
    }

    @Test
    public void luonDanhDauLaSoDoTuTHIETBI() {
        VitalMeasurement m = BloodPressureParser.parse(basic(120, 80, 93), "Omron", "X1");
        assertEquals("Số của máy phải được ghi rõ nguồn để về sau đối chiếu",
                VitalSource.DEVICE, m.source);
    }

    @Test
    public void maDinhDanhTheoChuanDungNhuBluetoothQuyDinh() {
        assertTrue("Dịch vụ đo huyết áp mang mã 0x1810",
                BloodPressureParser.SERVICE_UUID.startsWith("00001810-"));
        assertTrue("Đặc tính chứa số đo mang mã 0x2A35",
                BloodPressureParser.MEASUREMENT_UUID.startsWith("00002a35-"));
    }
}
