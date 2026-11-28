package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GiaoDienTest {

    private static final int CAO_THANH_DIEU_HUONG = 80;

    private static final int CAO_NUT_NOI = 56;

    private static final Pattern THUOC_TINH =
            Pattern.compile("(android|app|tools):([\\w]+)=\"([^\"]*)\"");

    @BeforeClass
    public static void coMaNguon() {
        assumeTrue("Bỏ qua vì không tìm thấy mã nguồn dự án", DuAn.coMaNguon());
    }

    @Test
    public void khongCoThuocTinhNaoBiAndroidBoQua() {
        List<String> loi = new ArrayList<>();
        for (File f : DuAn.moiLayout()) {
            String s = DuAn.doc(f);
            for (String the : cacThe(s)) {
                if (!the.contains("android:layout_margin=")) {
                    continue;
                }
                for (String canh : new String[]{"Start", "End", "Top", "Bottom",
                                                "Left", "Right", "Horizontal", "Vertical"}) {
                    if (the.contains("android:layout_margin" + canh + "=")) {
                        loi.add(f.getName() + ": layout_margin làm mất tác dụng của "
                                + "layout_margin" + canh);
                    }
                }
            }
        }
        assertTrue("Thuộc tính bị bỏ qua:\n" + String.join("\n", loi), loi.isEmpty());
    }

    @Test
    public void nutNoiKhongDeLenThanhDieuHuongDuoi() {
        List<String> loi = new ArrayList<>();
        for (File f : DuAn.layoutManHinh()) {
            String s = DuAn.doc(f);
            if (!s.contains("BottomNavigationView")) {
                continue;
            }
            for (String the : cacThe(s)) {
                if (!the.contains("FloatingActionButton")) {
                    continue;
                }
                double le = dp(giaTri(the, "android:layout_marginBottom"));
                if (le == 0) {
                    le = dp(giaTri(the, "android:layout_margin"));
                }
                if (le < CAO_THANH_DIEU_HUONG) {
                    loi.add(f.getName() + ": nút nổi cách đáy " + (int) le
                            + "dp, nằm đè lên thanh điều hướng cao "
                            + CAO_THANH_DIEU_HUONG + "dp");
                }
            }
        }
        assertTrue("Chồng chéo ở đáy màn hình:\n" + String.join("\n", loi), loi.isEmpty());
    }

    @Test
    public void vungCuonChuaDuChoChoThanhVaNutNoiODay() {
        List<String> loi = new ArrayList<>();
        for (File f : DuAn.layoutManHinh()) {
            String s = DuAn.doc(f);
            double canChua = 0;
            if (s.contains("BottomNavigationView")) {
                canChua = CAO_THANH_DIEU_HUONG;
            }
            for (String the : cacThe(s)) {
                if (!the.contains("FloatingActionButton")) {
                    continue;
                }
                double le = dp(giaTri(the, "android:layout_marginBottom"));
                if (le == 0) {
                    le = dp(giaTri(the, "android:layout_margin"));
                }
                canChua = Math.max(canChua, le + CAO_NUT_NOI);
            }
            if (canChua == 0) {
                continue;
            }
            double dem = 0;
            for (String the : cacThe(s)) {
                if (the.contains("NestedScrollView") || the.contains("ScrollView")
                        || the.contains("RecyclerView")) {
                    dem = Math.max(dem, dp(giaTri(the, "android:paddingBottom")));
                }
            }
            if (dem < canChua) {
                loi.add(f.getName() + ": vùng cuộn chừa " + (int) dem
                        + "dp ở đáy, cần " + (int) canChua + "dp");
            }
        }
        assertTrue("Nội dung bị che ở đáy:\n" + String.join("\n", loi), loi.isEmpty());
    }

    @Test
    public void moiNutTrenGiaoDienDeuCoChoNhanLenh() {
        List<String> loi = new ArrayList<>();
        String tatCaMa = gopMaGiaoDien();
        for (File f : DuAn.layoutManHinh()) {
            String ten = f.getName().substring(0, f.getName().length() - 4);
            String ma = DuAn.maCuaLayout(ten);
            if (ma == null) {
                continue;
            }
            for (String the : cacThe(DuAn.doc(f))) {
                boolean bamDuoc = the.contains("MaterialButton")
                        || the.contains("FloatingActionButton")
                        || the.contains("ImageButton")
                        || the.contains("android:clickable=\"true\"");
                if (!bamDuoc) {
                    continue;
                }
                String id = giaTri(the, "android:id");
                if (id == null) {
                    continue;
                }
                String ten_id = id.substring(id.indexOf('/') + 1);
                if (ten_id.equals("toolbar") || ten_id.equals("bottom_nav")) {
                    continue;
                }
                if (!tatCaMa.contains("R.id." + ten_id)) {
                    loi.add(f.getName() + ": " + ten_id + " bấm được nhưng không "
                            + "chỗ nào gắn xử lý");
                }
            }
        }
        assertTrue("Nút không làm gì:\n" + String.join("\n", loi), loi.isEmpty());
    }

    @Test
    public void khongManNaoBatBamCaThanhTieuDeDeThoat() {
        List<String> loi = new ArrayList<>();
        for (File f : DuAn.maGiaoDien()) {
            if (DuAn.doc(f).contains("findViewById(R.id.toolbar).setOnClickListener")) {
                loi.add(f.getName());
            }
        }
        assertTrue("Gắn sai cử chỉ cho thanh tiêu đề:\n" + String.join("\n", loi),
                loi.isEmpty());
    }

    @Test
    public void manDanhSachThuanPhaiTaiSuDungKhoiGiaoDien() {
        List<String> loi = new ArrayList<>();
        for (File f : DuAn.layoutManHinh()) {
            String s = DuAn.doc(f);
            if (!s.contains("nestedScrollingEnabled=\"false\"")) {
                continue;
            }

            int soThe = demThe(s, "MaterialCardView") + demThe(s, "TextInputLayout")
                    + demThe(s, "include");
            if (soThe == 0 && demThe(s, "RecyclerView") == 1) {
                loi.add(f.getName());
            }
        }
        assertTrue("Danh sách không tái sử dụng được khối giao diện:\n"
                + String.join("\n", loi), loi.isEmpty());
    }

    @Test
    public void moiViewDeuPhaiCoKichThuoc() {
        java.util.Map<String, String[]> style = docStyle();
        List<String> loi = new ArrayList<>();
        for (File f : DuAn.moiLayout()) {
            for (String the : cacThe(DuAn.doc(f))) {
                String ten = tenThe(the);

                if (ten == null || ten.equals("merge") || ten.equals("include")
                        || ten.equals("requestFocus") || ten.startsWith("aapt:")) {
                    continue;
                }
                String st = giaTriTho(the, "style");
                st = st == null ? "" : st.replace("@style/", "");
                boolean thieuRong = giaTriTho(the, "android:layout_width") == null
                        && !styleCo(style, st, "android:layout_width");
                boolean thieuCao = giaTriTho(the, "android:layout_height") == null
                        && !styleCo(style, st, "android:layout_height");
                if (thieuRong || thieuCao) {
                    loi.add(f.getName() + " — <" + ten + "> thiếu "
                            + (thieuRong ? "layout_width " : "")
                            + (thieuCao ? "layout_height" : "")
                            + (st.isEmpty() ? "" : " (style " + st + ")"));
                }
            }
        }
        assertTrue("View thiếu kích thước sẽ làm màn hình tắt ngay khi mở:\n"
                + String.join("\n", loi), loi.isEmpty());
    }

    @Test
    public void moiVungTrenGiaoDienDeuPhaiCoDuLieu() {

        java.util.Set<String> theHien = new java.util.HashSet<>(Arrays.asList(
                "TextView", "MaterialTextView", "TextInputEditText",
                "AutoCompleteTextView", "MaterialAutoCompleteTextView", "EditText",
                "Chip", "MaterialButton", "Button", "ImageView", "ShapeableImageView"));

        java.util.Set<String> boQuaTep = new java.util.HashSet<>(Arrays.asList(
                "part_person_row.xml", "part_empty_state.xml"));

        StringBuilder ma = new StringBuilder();
        for (File f : DuAn.maGiaoDien()) {
            ma.append(DuAn.doc(f)).append('\n');
        }
        String maNguon = ma.toString();

        List<String> loi = new ArrayList<>();
        for (File f : DuAn.moiLayout()) {
            if (boQuaTep.contains(f.getName())) {
                continue;
            }
            for (String the : cacThe(DuAn.doc(f))) {
                String ten = tenThe(the);
                if (ten == null) {
                    continue;
                }
                String lop = ten.substring(ten.lastIndexOf('.') + 1);
                if (!theHien.contains(lop)) {
                    continue;
                }
                String rid = giaTriTho(the, "android:id");
                if (rid == null) {
                    continue;
                }
                rid = rid.replace("@+id/", "").replace("@id/", "");

                if (giaTriTho(the, "android:text") != null
                        || giaTriTho(the, "android:hint") != null
                        || giaTriTho(the, "android:src") != null
                        || giaTriTho(the, "android:contentDescription") != null) {
                    continue;
                }
                if (Pattern.compile("R\\.id\\." + Pattern.quote(rid) + "(?![A-Za-z0-9_])")
                        .matcher(maNguon).find()) {
                    continue;
                }
                loi.add(f.getName() + " — <" + lop + " android:id=\"" + rid
                        + "\"> không đoạn mã nào điền");
            }
        }
        assertTrue("Những vùng này sẽ hiện ra trắng trơn trên màn hình:\n"
                + String.join("\n", loi), loi.isEmpty());
    }

    @Test
    public void oChuKhongCoIdThiKhongAiDienDuoc() {
        java.util.Set<String> theChu = new java.util.HashSet<>(Arrays.asList(
                "TextView", "MaterialTextView", "TextInputEditText",
                "AutoCompleteTextView", "MaterialAutoCompleteTextView", "EditText"));

        List<String> loi = new ArrayList<>();
        for (File f : DuAn.moiLayout()) {
            for (String the : cacThe(DuAn.doc(f))) {
                String ten = tenThe(the);
                if (ten == null) {
                    continue;
                }
                String lop = ten.substring(ten.lastIndexOf('.') + 1);
                if (!theChu.contains(lop)) {
                    continue;
                }
                if (giaTriTho(the, "android:id") != null
                        || giaTriTho(the, "android:text") != null
                        || giaTriTho(the, "android:hint") != null) {
                    continue;
                }
                String xem = giaTriTho(the, "tools:text");
                loi.add(f.getName() + " — <" + lop + "> không có id và không có chữ"
                        + (xem == null ? "" : " (xem trước: " + xem + ")"));
            }
        }
        assertTrue("Những ô này không cách nào điền được nên sẽ trắng mãi:\n"
                + String.join("\n", loi), loi.isEmpty());
    }

    private static java.util.Map<String, String[]> docStyle() {
        java.util.Map<String, String[]> ra = new java.util.HashMap<>();
        File thuMuc = new File(DuAn.thuMucLayout().getParentFile(), "values");
        File[] ds = thuMuc.listFiles();
        if (ds == null) {
            return ra;
        }
        Pattern moStyle = Pattern.compile(
                "<style\\s+name=\"([^\"]+)\"(?:\\s+parent=\"([^\"]*)\")?[^>]*>(.*?)</style>",
                Pattern.DOTALL);
        for (File f : ds) {
            if (!f.getName().endsWith(".xml")) {
                continue;
            }
            Matcher m = moStyle.matcher(DuAn.doc(f));
            while (m.find()) {
                String ten = m.group(1);
                String cha = m.group(2);

                if ((cha == null || cha.isEmpty()) && ten.contains(".")) {
                    cha = ten.substring(0, ten.lastIndexOf('.'));
                }
                String than = m.group(3);
                ra.put(ten, new String[]{cha == null ? "" : cha,
                        than.contains("\"android:layout_width\"") ? "1" : "",
                        than.contains("\"android:layout_height\"") ? "1" : ""});
            }
        }
        return ra;
    }

    private static boolean styleCo(java.util.Map<String, String[]> style,
                                   String ten, String thuocTinh) {
        java.util.Set<String> da = new java.util.HashSet<>();
        int oDau = thuocTinh.endsWith("width") ? 1 : 2;
        while (ten != null && !ten.isEmpty() && style.containsKey(ten) && da.add(ten)) {
            String[] v = style.get(ten);
            if (!v[oDau].isEmpty()) {
                return true;
            }
            ten = v[0];
        }
        return false;
    }

    private static String tenThe(String the) {
        Matcher m = Pattern.compile("^<\\s*([\\w.:]+)").matcher(the);
        return m.find() ? m.group(1) : null;
    }

    private static String giaTriTho(String the, String thuocTinh) {
        Matcher m = Pattern.compile(Pattern.quote(thuocTinh) + "\\s*=\\s*\"([^\"]*)\"")
                .matcher(the);
        return m.find() ? m.group(1) : null;
    }

    private static String gopMaGiaoDien() {
        StringBuilder sb = new StringBuilder();
        for (File f : DuAn.maGiaoDien()) {
            sb.append(DuAn.doc(f)).append('\n');
        }
        return sb.toString();
    }

    private static List<String> cacThe(String xml) {
        List<String> ra = new ArrayList<>();
        int i = 0;
        while (i < xml.length()) {
            int mo = xml.indexOf('<', i);
            if (mo < 0) {
                break;
            }
            if (xml.startsWith("<!--", mo)) {
                int het = xml.indexOf("-->", mo);
                i = het < 0 ? xml.length() : het + 3;
                continue;
            }
            int dong = xml.indexOf('>', mo);
            if (dong < 0) {
                break;
            }
            ra.add(xml.substring(mo, dong + 1));
            i = dong + 1;
        }
        return ra;
    }

    private static int demThe(String xml, String ten) {
        int n = 0;
        for (String the : cacThe(xml)) {
            if (the.startsWith("<") && the.contains(ten) && !the.startsWith("</")) {
                n++;
            }
        }
        return n;
    }

    private static String giaTri(String the, String ten) {
        Matcher m = THUOC_TINH.matcher(the);
        while (m.find()) {
            if ((m.group(1) + ":" + m.group(2)).equals(ten)) {
                return m.group(3);
            }
        }
        return null;
    }

    private static double dp(String v) {
        if (v == null) {
            return 0;
        }
        if (v.startsWith("@dimen/")) {
            return dimen(v.substring(7));
        }
        Matcher m = Pattern.compile("([\\d.]+)dp").matcher(v);
        return m.find() ? Double.parseDouble(m.group(1)) : 0;
    }

    private static Double tatCaDimen;
    private static java.util.Map<String, Double> bangDimen;

    private static double dimen(String ten) {
        if (bangDimen == null) {
            bangDimen = new java.util.HashMap<>();
            File f = new File(DuAn.goc(), "src/main/res/values/dimens.xml");
            if (f.isFile()) {
                Matcher m = Pattern.compile(
                        "<dimen name=\"(\\w+)\">([\\d.]+)dp</dimen>").matcher(DuAn.doc(f));
                while (m.find()) {
                    bangDimen.put(m.group(1), Double.parseDouble(m.group(2)));
                }
            }
            tatCaDimen = 1.0;
        }
        Double v = bangDimen.get(ten);
        return v == null ? 0 : v;
    }
}
